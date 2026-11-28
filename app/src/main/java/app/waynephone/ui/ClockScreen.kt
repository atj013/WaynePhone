package app.waynephone.ui

import android.app.AlarmManager
import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.waynephone.AppLauncher
import app.waynephone.TileColor
import app.waynephone.TimeText
import java.time.ZoneId

private const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"

/** Opened by tapping the time on home: the next alarm, and big Alarms and Timer buttons. */
@Composable
fun ClockScreen(now: Long, onHome: () -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val next = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime

    fun open(action: String) {
        val ok = AppLauncher.start(context, Intent(action))
        if (!ok) AppLauncher.launch(context, SAMSUNG_CLOCK)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(Modifier.padding(horizontal = 6.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(TimeText.clock(now, zone), color = Palette.Text, fontSize = 68.sp, fontWeight = FontWeight.Bold, lineHeight = 70.sp)
                Text(TimeText.amPm(now, zone), color = Palette.Soft, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Alarm, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(24.dp))
                Text(
                    if (next != null) "Next alarm: " + TimeText.event(next, false, now, zone).replaceFirstChar { it.lowercase() }
                    else "No alarms set",
                    color = Palette.Soft, fontSize = 22.sp, modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BigChoice(Icons.Outlined.Alarm, "Alarms", "Set, change or turn off", TileColor.ORANGE, Modifier.weight(1f)) { open(AlarmClock.ACTION_SHOW_ALARMS) }
            BigChoice(Icons.Outlined.Timer, "Timer", "Count down minutes", TileColor.TEAL, Modifier.weight(1f)) { open(AlarmClock.ACTION_SHOW_TIMERS) }
        }
        BackHomeButton(onHome)
    }
}

@Composable
private fun BigChoice(icon: ImageVector, label: String, sub: String, color: TileColor, modifier: Modifier, onTap: () -> Unit) {
    val c = Palette.tile(color)
    Row(
        modifier
            .fillMaxWidth()
            .bigTap(RoundedCornerShape(24.dp), c.fill, pressed = c.border, border = c.border) { onTap() }
            .padding(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Icon(icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(56.dp))
        Column {
            Text(label, color = Palette.Text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Palette.Soft, fontSize = 20.sp)
        }
    }
}
