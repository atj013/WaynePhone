package app.waynephone.data

import android.app.AlarmManager
import android.content.Context
import android.net.Uri

/**
 * Upcoming alarms for the clock page.
 *
 * Android only tells other apps about the *next* alarm. Samsung's Clock has its own alarm
 * provider, which some One UI versions let other apps read; we try that first and fall back
 * to the next alarm. [complete] says whether the list is the real full list.
 */
object Alarms {
    data class Upcoming(val times: List<Long>, val complete: Boolean)

    private val SAMSUNG = Uri.parse("content://com.samsung.sec.android.clockpackage/alarm")

    fun upcoming(c: Context, now: Long, max: Int = 3): Upcoming {
        samsung(c, now)?.let { return Upcoming(it.take(max), true) }
        val next = c.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime
        return Upcoming(listOfNotNull(next), false)
    }

    /** Active Samsung alarms' next ring times, soonest first, or null if we can't read them. */
    private fun samsung(c: Context, now: Long): List<Long>? = try {
        c.contentResolver.query(SAMSUNG, null, null, null, null)?.use { cur ->
            val active = cur.getColumnIndex("active")
            val alert = cur.getColumnIndex("alerttime")
            if (active < 0 || alert < 0) return null
            val out = mutableListOf<Long>()
            while (cur.moveToNext()) {
                val t = cur.getLong(alert)
                if (cur.getInt(active) != 0 && t > now) out += t
            }
            out.sorted()
        }
    } catch (_: Exception) {
        null
    }
}
