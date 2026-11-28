package app.waynephone.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.waynephone.AppLauncher
import app.waynephone.TileColor
import app.waynephone.data.PhoneHelp
import kotlinx.coroutines.delay

/**
 * "Quick Settings": the usual reasons a phone seems broken, each in plain words. Yellow rows are
 * problems; tapping one fixes it, or opens Android's own switch where an app isn't allowed to.
 */
@Composable
fun HelpScreen() {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    // Re-read every couple of seconds so a fix shows up straight away.
    LaunchedEffect(Unit) { while (true) { delay(2_000); tick++ } }
    val s = remember(tick) { PhoneHelp.read(context) }
    var torchOn by remember { mutableStateOf(false) }
    var restartSteps by remember { mutableStateOf(false) }

    fun open(intent: android.content.Intent) {
        if (!AppLauncher.start(context, intent)) Toast.makeText(context, "Couldn't open that", Toast.LENGTH_SHORT).show()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.padding(horizontal = 6.dp)) {
            Text("Quick Settings", color = Palette.Text, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text("Yellow means something to fix. Tap it.", color = Palette.Soft, fontSize = 20.sp)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Square tiles, two across; Restart spans the last row.
            TileRow(
                tile(Icons.Outlined.Wifi, "Wi-Fi",
                    when {
                        !s.wifiOn -> "Off"
                        s.wifiConnected -> "Connected"
                        else -> "Not connected"
                    },
                    ok = s.wifiOn && s.wifiConnected, action = if (!s.wifiOn) "Turn on" else null,
                ) { open(PhoneHelp.wifiPanel()) },
                tile(Icons.Outlined.Public, "Internet",
                    s.internetVia?.let { "Working on $it" } ?: "Not working",
                    ok = s.internetVia != null, action = if (s.internetVia == null) "Fix" else null,
                ) { open(PhoneHelp.internetPanel()) },
            )
            TileRow(
                tile(Icons.Outlined.NotificationsActive, "Ringer",
                    if (s.ringerOn) "On" else "Off. Calls won't ring",
                    ok = s.ringerOn, action = if (!s.ringerOn) "Turn on" else null,
                ) {
                    if (!PhoneHelp.ringerOn(context)) open(PhoneHelp.volumePanel())
                    tick++
                },
                tile(Icons.Outlined.DarkMode, "Do not disturb",
                    if (s.dndOn) "On. Calls may be silent" else "Off",
                    ok = !s.dndOn, action = if (s.dndOn) "Turn off" else null,
                ) {
                    if (s.dndOn && !PhoneHelp.dndOff(context)) {
                        Toast.makeText(context, "This needs to be allowed in Home Screen Configuration first", Toast.LENGTH_LONG).show()
                    }
                    tick++
                },
            )
            TileRow(
                tile(Icons.Outlined.AirplanemodeActive, "Airplane mode",
                    if (s.airplaneOn) "On. No calls or texts" else "Off",
                    ok = !s.airplaneOn, action = if (s.airplaneOn) "Turn off" else null,
                ) { open(PhoneHelp.airplaneSettings()) },
                tile(Icons.Outlined.FlashlightOn, "Flashlight",
                    if (torchOn) "On" else "Off",
                    ok = true, action = if (torchOn) "Turn off" else "Turn on", calmAction = true,
                ) {
                    if (PhoneHelp.torch(context, !torchOn)) torchOn = !torchOn
                },
            )
            HelpTile(
                tile(Icons.Outlined.RestartAlt, "Restart phone", "Fixes most odd problems", ok = true, action = "Restart", calmAction = true) {
                    if (!PhoneHelp.showPowerMenu()) restartSteps = !restartSteps
                },
                Modifier.fillMaxWidth(),
                square = false,
            )
            if (restartSteps) {
                // No restart helper turned on: say how to do it by hand (A54: side key + volume down).
                Column(
                    Modifier.fillMaxWidth().background(Palette.Card, RoundedCornerShape(20.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("To restart:", color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("1. Press and hold the side button and the volume-down button together for 2 seconds.", color = Palette.Soft, fontSize = 21.sp, lineHeight = 27.sp)
                    Text("2. Tap Restart, then tap Restart again.", color = Palette.Soft, fontSize = 21.sp, lineHeight = 27.sp)
                    Text("The phone comes back to this home screen in about a minute.", color = Palette.Muted, fontSize = 19.sp, lineHeight = 25.sp)
                }
            }
        }
    }
}

/** What one Quick Settings tile shows and does. */
private class HelpItem(
    val icon: ImageVector, val title: String, val state: String, val ok: Boolean,
    val action: String?, val calmAction: Boolean, val onTap: () -> Unit,
)

/** [calmAction]: a grey button rather than a yellow "fix this" one (flashlight, restart). */
private fun tile(
    icon: ImageVector, title: String, state: String, ok: Boolean, action: String?,
    calmAction: Boolean = false, onTap: () -> Unit,
) = HelpItem(icon, title, state, ok, action, calmAction, onTap)

@Composable
private fun TileRow(left: HelpItem, right: HelpItem) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HelpTile(left, Modifier.weight(1f))
        HelpTile(right, Modifier.weight(1f))
    }
}

/** Yellow when something needs fixing. Square in the grid; [square] false for the wide Restart row. */
@Composable
private fun HelpTile(item: HelpItem, modifier: Modifier, square: Boolean = true) {
    val shape = RoundedCornerShape(22.dp)
    val ok = item.ok
    val base = modifier
        .then(if (square) Modifier.aspectRatio(0.85f) else Modifier.heightIn(min = 88.dp))
        .bigTap(shape, if (ok) Palette.Card else Palette.AccentBg, border = if (ok) Palette.CardBorder else Palette.Accent) { item.onTap() }
        .padding(14.dp)
    val chip: @Composable () -> Unit = {
        if (item.action != null) {
            Text(
                item.action,
                color = if (item.calmAction) Palette.Text else Palette.OnAccent,
                fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier
                    .background(if (item.calmAction) Palette.CardBorder else Palette.Accent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
    val icon: @Composable () -> Unit = {
        Icon(item.icon, contentDescription = null, tint = if (ok) Palette.Blue else Palette.Accent, modifier = Modifier.size(34.dp))
    }
    val words: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.title, color = Palette.Text, fontSize = 23.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(if (ok) Palette.tile(TileColor.GREEN).ink else Palette.Accent, CircleShape))
                Text(
                    item.state, color = if (ok) Palette.Soft else Palette.Accent, fontSize = 18.sp, lineHeight = 21.sp,
                    modifier = Modifier.padding(start = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    if (square) {
        Column(base, verticalArrangement = Arrangement.SpaceBetween) {
            icon()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { words(); chip() }
        }
    } else {
        Row(base, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            icon()
            Box(Modifier.weight(1f)) { words() }
            chip()
        }
    }
}
