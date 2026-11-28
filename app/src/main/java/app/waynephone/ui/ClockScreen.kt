package app.waynephone.ui

import android.app.AlarmManager
import android.content.Intent
import android.provider.AlarmClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(TimeText.clock(now, zone), color = Palette.Text, fontSize = 60.sp, fontWeight = FontWeight.Bold, lineHeight = 62.sp)
            Text(TimeText.amPm(now, zone), color = Palette.Soft, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
        }

        // Next alarm; the whole card opens the full list in the clock app.
        val orange = Palette.tile(TileColor.ORANGE)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .bigTap(RoundedCornerShape(22.dp), orange.fill, pressed = orange.border, border = orange.border) { open(AlarmClock.ACTION_SHOW_ALARMS) }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Outlined.Alarm, contentDescription = null, tint = orange.ink, modifier = Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text("NEXT ALARM", color = orange.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (next != null) TimeText.event(next, false, now, zone) else "None set",
                    color = Palette.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                )
            }
            Text(
                "All alarms", color = Palette.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(orange.border, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        // A timer started from here that hasn't gone off yet.
        if (timerEnd > now) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .bigTap(RoundedCornerShape(18.dp), Palette.AccentBg, border = Palette.Accent) { open(AlarmClock.ACTION_SHOW_TIMERS) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Outlined.Timer, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(30.dp))
                Text("Timer going off at ${TimeText.time(timerEnd, zone)}", color = Palette.Text, fontSize = 21.sp, modifier = Modifier.weight(1f))
                Text("See it", color = Palette.Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(start = 6.dp, top = 4.dp)) {
            Icon(Icons.Outlined.Timer, contentDescription = null, tint = Palette.tile(TileColor.TEAL).ink, modifier = Modifier.size(28.dp))
            Text("Start a timer", color = Palette.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        val teal = Palette.tile(TileColor.TEAL)
        QUICK.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { m ->
                    Text(
                        label(m), color = Palette.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp)
                            .bigTap(RoundedCornerShape(18.dp), teal.fill, pressed = teal.border, border = teal.border) { startTimer(m) }
                            .padding(vertical = 22.dp),
                    )
                }
            }
        }
        Text(
            "Other time…", color = teal.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .border(3.dp, teal.border, RoundedCornerShape(18.dp))
                .bigTap(RoundedCornerShape(18.dp), Palette.Bg) { open(AlarmClock.ACTION_SHOW_TIMERS) }
                .padding(vertical = 18.dp),
        )
    }
}

private fun label(minutes: Int) = if (minutes % 60 == 0) "${minutes / 60} hour" + (if (minutes > 60) "s" else "") else "$minutes min"
