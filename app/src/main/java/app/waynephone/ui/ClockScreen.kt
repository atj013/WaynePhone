package app.waynephone.ui

import android.app.AlarmManager
import android.content.Intent
import android.provider.AlarmClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.waynephone.AppLauncher
import app.waynephone.Prefs
import app.waynephone.TileColor
import app.waynephone.TimeText
import java.time.ZoneId

private const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"

/** Quick timer lengths, in minutes. */
private val QUICK = listOf(5, 10, 15, 20, 30, 60)

/**
 * Opened by tapping the time on home. Shows the next alarm (Android only shares the next one,
 * not the whole list) and starts timers in the clock app with one tap.
 */
@Composable
fun ClockScreen(now: Long) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val next = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime
    var timerEnd by remember { mutableLongStateOf(Prefs.timerEnd(context)) }

    fun open(action: String) {
        if (!AppLauncher.start(context, Intent(action))) AppLauncher.launch(context, SAMSUNG_CLOCK)
    }

    fun startTimer(minutes: Int) {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Timer")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        if (AppLauncher.start(context, intent)) {
            val end = System.currentTimeMillis() + minutes * 60_000L
            Prefs.setTimerEnd(context, end)
            timerEnd = end
            Toast.makeText(context, "Timer set for ${label(minutes)}", Toast.LENGTH_LONG).show()
        } else {
            open(AlarmClock.ACTION_SHOW_TIMERS)
        }
    }

    val orange = Palette.tile(TileColor.ORANGE)
    val teal = Palette.tile(TileColor.TEAL)

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(TimeText.clock(now, zone), color = Palette.Text, fontSize = 60.sp, fontWeight = FontWeight.Bold, lineHeight = 62.sp)
            Text(TimeText.amPm(now, zone), color = Palette.Soft, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
        }

        Panel("Alarms", Icons.Outlined.Alarm, orange.ink, Palette.AlarmPanel, Palette.AlarmPanelLine) {
            Column(Modifier.padding(horizontal = 2.dp)) {
                Text("Next alarm", color = Palette.Muted, fontSize = 20.sp)
                Text(
                    if (next != null) TimeText.event(next, false, now, zone) else "None set",
                    color = Palette.Text, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("Add alarm", orange.fill, orange.border, Palette.Text, Modifier.weight(1f)) { open(AlarmClock.ACTION_SET_ALARM) }
                BigButton("Change alarms", orange.fill, orange.border, Palette.Text, Modifier.weight(1f)) { open(AlarmClock.ACTION_SHOW_ALARMS) }
            }
        }

        Panel("Timer", Icons.Outlined.Timer, teal.ink, Palette.TimerPanel, Palette.TimerPanelLine) {
            // A timer started from here that hasn't gone off yet.
            if (timerEnd > now) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .bigTap(RoundedCornerShape(18.dp), Palette.AccentBg, border = Palette.Accent) { open(AlarmClock.ACTION_SHOW_TIMERS) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Going off at ${TimeText.time(timerEnd, zone)}", color = Palette.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("See it", color = Palette.Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text("Start a new timer", color = Palette.Muted, fontSize = 20.sp, modifier = Modifier.padding(start = 2.dp, top = 4.dp))
            QUICK.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { m ->
                        Text(
                            label(m), color = Palette.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 80.dp)
                                .bigTap(RoundedCornerShape(18.dp), teal.fill, pressed = teal.border, border = teal.border) { startTimer(m) }
                                .padding(vertical = 24.dp),
                        )
                    }
                }
            }
            BigButton("Other time…", Palette.TimerPanel, teal.border, teal.ink) { open(AlarmClock.ACTION_SHOW_TIMERS) }
        }
    }
}

/** A titled, outlined section so alarms and timers read as two separate things. */
@Composable
private fun Panel(title: String, icon: ImageVector, ink: Color, fill: Color, line: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(fill, RoundedCornerShape(24.dp))
            .border(2.dp, line, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(30.dp))
            Text(title, color = ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
private fun BigButton(text: String, fill: Color, line: Color, ink: Color, modifier: Modifier = Modifier.fillMaxWidth(), onTap: () -> Unit) {
    Text(
        text, color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = modifier
            .heightIn(min = 72.dp)
            .bigTap(RoundedCornerShape(18.dp), fill, pressed = line, border = line) { onTap() }
            .padding(vertical = 21.dp),
    )
}

private fun label(minutes: Int) = if (minutes % 60 == 0) "${minutes / 60} hour" + (if (minutes > 60) "s" else "") else "$minutes min"
