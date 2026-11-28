package app.waynephone.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("Quick Settings", color = Palette.Text, fontSize = 40.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Square tiles, two across; Restart spans the last row.
            TileRow(
                tile(Icons.Outlined.Wifi, "Wi-Fi",
                    when {
                        !s.wifiOn -> "Off"
                        s.wifiConnected -> "Connected"
                        else -> "No network"
                    },
                    ok = s.wifiOn && s.wifiConnected, action = if (!s.wifiOn) "Turn on" else null,
                ) { open(PhoneHelp.wifiPanel()) },
                tile(Icons.Outlined.Public, "Internet",
                    if (s.internetVia != null) "Working" else "Not working",
                    ok = s.internetVia != null, action = if (s.internetVia == null) "Fix" else null,
                ) { open(PhoneHelp.internetPanel()) },
            )
            TileRow(
                tile(Icons.Outlined.NotificationsActive, "Ringer",
                    if (s.ringerOn) "On" else "Off",
                    ok = s.ringerOn, action = if (!s.ringerOn) "Turn on" else null,
                ) {
                    if (!PhoneHelp.ringerOn(context)) open(PhoneHelp.volumePanel())
                    tick++
                },
                tile(Icons.Outlined.DarkMode, "Do not disturb",
                    if (s.dndOn) "On" else "Off",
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
                    if (s.airplaneOn) "On" else "Off",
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
                tile(Icons.Outlined.RestartAlt, "Restart phone", "Fixes most problems", ok = true, action = "Restart", calmAction = true) {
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
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HelpTile(left, Modifier.weight(1f))
        HelpTile(right, Modifier.weight(1f))
    }
}

/**
 * Same dark card for every tile; a problem shows as a yellow icon with a "!" badge and a bold
 * yellow state. Square in the grid; [square] false for the wide Restart row.
 */
@Composable
private fun HelpTile(item: HelpItem, modifier: Modifier, square: Boolean = true) {
    val ok = item.ok
    val base = modifier
        .then(if (square) Modifier.aspectRatio(1f) else Modifier.heightIn(min = 84.dp))
        .bigTap(RoundedCornerShape(22.dp), Palette.Card, border = Palette.CardBorder) { item.onTap() }
    val icon: @Composable (Dp) -> Unit = { size ->
        Box {
            Icon(item.icon, contentDescription = null, tint = if (ok) Palette.Blue else Palette.Accent, modifier = Modifier.size(size))
            if (!ok) {
                Text(
                    "!", color = Palette.OnAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-6).dp).size(22.dp).background(Palette.Accent, CircleShape),
                )
            }
        }
    }
    val state: @Composable () -> Unit = {
        Text(
            item.state, color = if (ok) Palette.Muted else Palette.Accent, fontSize = 19.sp,
            fontWeight = if (ok) FontWeight.Normal else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
    if (square) {
        Column(
            base.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            icon(46.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, color = Palette.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                state()
            }
        }
    } else {
        Row(
            base.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            icon(34.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, color = Palette.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                state()
            }
        }
    }
}
