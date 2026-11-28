package app.waynephone.data

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The clock app's running timer, read from its ongoing notification (Android has no API for
 * another app's timers). Pause / resume / stop press the notification's own buttons.
 */
data class ClockTimer(
    /** When it goes off (ms), or null while paused or when the notification doesn't say. */
    val endsAt: Long?,
    val paused: Boolean,
    /** What's left as the clock app shows it ("4:32"), used while paused. */
    val shown: String?,
    val pause: PendingIntent?,
    val resume: PendingIntent?,
    val stop: PendingIntent?,
    val open: PendingIntent?,
)

object ClockTimerStore {
    private val _timer = MutableStateFlow<ClockTimer?>(null)
    val timer: StateFlow<ClockTimer?> = _timer

    private val CLOCKS = setOf("com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.deskclock")
    private val TIME = Regex("""\b\d{1,2}(:\d{2}){1,2}\b""")

    internal fun update(all: List<StatusBarNotification>) {
        _timer.value = all.firstNotNullOfOrNull { parse(it) }
    }

    internal fun clear() {
        _timer.value = null
    }

    private fun parse(sbn: StatusBarNotification): ClockTimer? {
        if (sbn.packageName !in CLOCKS) return null
        val n = sbn.notification ?: return null
        if (n.flags and Notification.FLAG_ONGOING_EVENT == 0) return null
        val x = n.extras ?: return null
        val words = listOfNotNull(
            x.getCharSequence(Notification.EXTRA_TITLE), x.getCharSequence(Notification.EXTRA_TEXT),
            n.channelId, n.category,
        ).joinToString(" ")
        val countDown = x.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        // Alarms and the stopwatch also post ongoing notifications; keep only timers.
        if (!countDown && !words.contains("timer", ignoreCase = true)) return null

        fun action(vararg names: String) = n.actions?.firstOrNull { a ->
            val t = a.title?.toString().orEmpty()
            names.any { t.contains(it, ignoreCase = true) }
        }?.actionIntent

        val pause = action("pause")
        val resume = action("resume", "continue", "start")
        val running = countDown && x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && n.`when` > System.currentTimeMillis()
        return ClockTimer(
            endsAt = if (running) n.`when` else null,
            paused = !running && resume != null,
            shown = TIME.find(words)?.value,
            pause = pause,
            resume = resume,
            stop = action("cancel", "stop", "dismiss", "delete", "reset"),
            open = n.contentIntent,
        )
    }
}
