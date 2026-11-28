package app.waynephone.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Public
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
 * "Phone help": the usual reasons a phone seems broken, each in plain words. Yellow rows are
 * problems; tapping one fixes it, or opens Android's own switch where an app isn't allowed to.
 */
@Composable
fun HelpScreen(helperName: String?, helperNumber: String?, onHome: () -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    // Re-read every couple of seconds so a fix shows up straight away.
    LaunchedEffect(Unit) { while (true) { delay(2_000); tick++ } }
    val s = remember(tick) { PhoneHelp.read(context) }
    var torchOn by remember { mutableStateOf(false) }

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
            Text("Phone help", color = Palette.Text, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text("Yellow means something to fix. Tap it.", color = Palette.Soft, fontSize = 20.sp)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HelpRow(
                Icons.Outlined.Wifi, "Wi-Fi",
                when {
                    !s.wifiOn -> "Off"
                    s.wifiConnected -> "On and connected"
                    else -> "On, but not connected"
                },
                ok = s.wifiOn && s.wifiConnected, action = if (!s.wifiOn) "Turn on" else null,
            ) { open(PhoneHelp.wifiPanel()) }

            HelpRow(
                Icons.Outlined.Public, "Internet",
                s.internetVia?.let { "Working on $it" } ?: "Not working",
                ok = s.internetVia != null, action = if (s.internetVia == null) "Fix" else null,
            ) { open(PhoneHelp.internetPanel()) }

            HelpRow(
                Icons.Outlined.NotificationsActive, "Ringer",
                if (s.ringerOn) "On" else "Off. Calls won't ring",
                ok = s.ringerOn, action = if (!s.ringerOn) "Turn on" else null,
            ) {
                if (!PhoneHelp.ringerOn(context)) open(PhoneHelp.volumePanel())
                tick++
            }

            HelpRow(
                Icons.Outlined.DarkMode, "Do not disturb",
                if (s.dndOn) "On. Calls may be silent" else "Off",
                ok = !s.dndOn, action = if (s.dndOn) "Turn off" else null,
            ) {
                if (s.dndOn && !PhoneHelp.dndOff(context)) {
                    Toast.makeText(context, "Ask family to allow this in Setup", Toast.LENGTH_LONG).show()
                }
                tick++
            }

            HelpRow(
                Icons.Outlined.AirplanemodeActive, "Airplane mode",
                if (s.airplaneOn) "On. No calls or texts" else "Off",
                ok = !s.airplaneOn, action = if (s.airplaneOn) "Turn off" else null,
            ) { open(PhoneHelp.airplaneSettings()) }

            HelpRow(
                Icons.Outlined.BatteryStd, "Battery",
                when {
                    s.battery < 0 -> "Unknown"
                    s.charging -> "${s.battery}%. Charging"
                    s.battery <= 20 -> "${s.battery}%. Please charge it"
                    else -> "${s.battery}%"
                },
                ok = s.charging || s.battery > 20 || s.battery < 0, action = null,
            ) { }

            HelpRow(
                Icons.Outlined.FlashlightOn, "Flashlight",
                if (torchOn) "On" else "Off",
                ok = true, action = if (torchOn) "Turn off" else "Turn on", calmAction = true,
            ) {
                if (PhoneHelp.torch(context, !torchOn)) torchOn = !torchOn
            }

            if (helperName != null && helperNumber != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp)
                        .bigTap(RoundedCornerShape(22.dp), Palette.tile(TileColor.GREEN).fill, border = Palette.tile(TileColor.GREEN).border) {
                            open(PhoneHelp.callHelper(helperNumber))
                        }
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Call, contentDescription = null, tint = Palette.tile(TileColor.GREEN).ink, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Call $helperName for help", color = Palette.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        BackHomeButton(onHome)
    }
}

@Composable
private fun HelpRow(
    icon: ImageVector,
    title: String,
    state: String,
    ok: Boolean,
    action: String?,
    /** A grey button rather than a yellow "fix this" one (the flashlight). */
    calmAction: Boolean = false,
    onTap: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .bigTap(shape, if (ok) Palette.Card else Palette.AccentBg, border = if (ok) Palette.CardBorder else Palette.Accent) { onTap() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (ok) Palette.Blue else Palette.Accent, modifier = Modifier.size(32.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Text, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(if (ok) Palette.tile(TileColor.GREEN).ink else Palette.Accent, CircleShape))
                Text(
                    state, color = if (ok) Palette.Soft else Palette.Accent, fontSize = 18.sp,
                    modifier = Modifier.padding(start = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (action != null) {
            Text(
                action,
                color = if (calmAction) Palette.Text else Palette.OnAccent,
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(if (calmAction) Palette.CardBorder else Palette.Accent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
