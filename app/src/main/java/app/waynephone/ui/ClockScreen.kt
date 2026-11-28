package app.waynephone.ui

import android.content.Intent
import android.provider.AlarmClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableIntStateOf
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
import app.waynephone.data.Alarms
import java.time.ZoneId

private const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"

/** Timer lengths the minus / plus buttons step through, in minutes. */
private val STEPS = listOf(1, 2, 3, 5, 10, 15, 20, 25, 30, 45, 60, 90, 120)

/**
 * Opened by tapping the time on home. Lists the coming alarms (all of them where Samsung's Clock
 * shares them, otherwise the next one) and starts timers in the clock app.
 */
@Composable
fun ClockScreen(now: Long) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val alarms = remember(now / 60_000) { Alarms.upcoming(context, now) }
    var step by remember { mutableIntStateOf(STEPS.indexOf(10)) }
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
            // One list; each alarm, and the button, opens the Clock app's alarms.
            if (alarms.times.isEmpty()) {
                Text("No alarms set", color = Palette.Soft, fontSize = 24.sp, modifier = Modifier.padding(start = 2.dp))
            } else {
                if (!alarms.complete) Text("Next alarm", color = Palette.Muted, fontSize = 20.sp, modifier = Modifier.padding(start = 2.dp))
                Column(Modifier.fillMaxWidth().background(Palette.AlarmList, RoundedCornerShape(18.dp))) {
                    alarms.times.forEachIndexed { i, t ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.AlarmPanelLine))
                        AlarmRow(t, now, zone, orange.ink) { open(AlarmClock.ACTION_SHOW_ALARMS) }
                    }
                }
            }
            BigButton("Add or change alarms", Palette.AlarmPanel, orange.border, orange.ink) { open(AlarmClock.ACTION_SHOW_ALARMS) }
        }

        Panel("Timer", Icons.Outlined.Timer, teal.ink, Palette.TimerPanel, Palette.TimerPanelLine) {
            // A timer started from here that hasn't gone off yet.
            if (timerEnd > now) {
                val left = ((timerEnd - now + 59_999) / 60_000).toInt()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .bigTap(RoundedCornerShape(18.dp), Palette.AccentBg, border = Palette.Accent) { open(AlarmClock.ACTION_SHOW_TIMERS) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${label(left)} left", color = Palette.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Goes off at ${TimeText.time(timerEnd, zone)}", color = Palette.Soft, fontSize = 19.sp)
                    }
                    Text("See it", color = Palette.Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            // Minus / length / plus, then start.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StepButton("−", teal, enabled = step > 0) { step-- }
                Text(
                    label(STEPS[step]), color = Palette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                StepButton("+", teal, enabled = step < STEPS.lastIndex) { step++ }
            }
            BigButton("Start ${label(STEPS[step])} timer", teal.fill, teal.border, Palette.Text) { startTimer(STEPS[step]) }
        }
    }
}

@Composable
private fun AlarmRow(t: Long, now: Long, zone: ZoneId, dayInk: Color, onTap: () -> Unit) {
    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val day = TimeText.day(java.time.Instant.ofEpochMilli(t).atZone(zone).toLocalDate(), today)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .bigTap(RoundedCornerShape(18.dp), Palette.AlarmList) { onTap() }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(TimeText.clock(t, zone), color = Palette.Text, fontSize = 34.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
        Text(TimeText.amPm(t, zone), color = Palette.Soft, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, bottom = 3.dp))
        Spacer(Modifier.weight(1f))
        Text(day, color = dayInk, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 3.dp))
    }
}

@Composable
private fun StepButton(sign: String, c: Palette.TileColors, enabled: Boolean, onTap: () -> Unit) {
    Text(
        sign, color = if (enabled) Palette.Text else Palette.Muted, fontSize = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = Modifier
            .size(76.dp)
            .bigTap(RoundedCornerShape(18.dp), c.fill, pressed = c.border, border = c.border) { if (enabled) onTap() }
            .padding(top = 10.dp),
    )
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
