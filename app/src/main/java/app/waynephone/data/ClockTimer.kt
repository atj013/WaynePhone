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
    /** "4:32" or "1:04:32" left, but not a clock time like "3:45 PM". */
    private val TIME = Regex("""\b\d{1,2}(:\d{2}){1,2}\b(?!\s*[AaPp]\.?[Mm])""")

    /** "4:32" → 272 000 ms; "1:04:32" → 3 872 000 ms. */
    internal fun remainingMs(text: String): Long? {
        val parts = text.split(':').map { it.toLongOrNull() ?: return null }
        val secs = parts.fold(0L) { acc, v -> acc * 60 + v }
        return (secs * 1000).takeIf { secs in 1..(24 * 3600) }
    }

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
            val t = a.title?.toString().orEmpty().trim()
            names.any { t.equals(it, ignoreCase = true) || t.startsWith("$it ", ignoreCase = true) }
        }?.actionIntent

        // Exact words: Samsung's running timer has a "Restart" button, which isn't "Start".
        val pause = action("pause")
        val resume = action("resume", "continue", "start")
        val shown = TIME.find(words)?.value
        val chrono = countDown && x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && n.`when` > System.currentTimeMillis()
        // A Pause button means it's running, even when the notification has no countdown clock.
        val paused = pause == null && resume != null
        val endsAt = when {
            chrono -> n.`when`
            paused -> null
            else -> shown?.let { remainingMs(it) }?.let { sbn.postTime + it }?.takeIf { it > System.currentTimeMillis() }
        }
        return ClockTimer(
            endsAt = endsAt,
            paused = paused,
            shown = shown,
            pause = pause,
            resume = resume,
            stop = action("cancel", "stop", "dismiss", "delete", "reset"),
            open = n.contentIntent,
        )
    }
}
