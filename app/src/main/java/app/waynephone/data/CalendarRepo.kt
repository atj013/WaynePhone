package app.waynephone.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class Event(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

/** Upcoming events from the phone's calendars. Trimmed down from HomeLauncher's CalendarRepo. */
object CalendarRepo {

    fun hasPermission(c: Context): Boolean =
        c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Events that haven't ended yet in the next [days] days, soonest first. */
    fun load(c: Context, days: Int = 7): List<Event> {
        if (!hasPermission(c)) return emptyList()
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val from = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(days.toLong() + 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.STATUS,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS,
        )
        val out = mutableListOf<Event>()
        runCatching {
            c.contentResolver.query(
                uri, projection, "${CalendarContract.Instances.VISIBLE} = 1", null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cur ->
                while (cur.moveToNext()) {
                    if (cur.getInt(5) == CalendarContract.Events.STATUS_CANCELED) continue
                    if (cur.getInt(6) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    out += Event(
                        id = cur.getLong(0),
                        title = cur.getString(1)?.takeIf { it.isNotBlank() } ?: "(No title)",
                        begin = cur.getLong(2),
                        end = cur.getLong(3),
                        allDay = cur.getInt(4) == 1,
                    )
                }
            }
        }
        val lastDay = today.plusDays(days.toLong() - 1)
        return out.filter { e ->
            val start = Instant.ofEpochMilli(e.begin).atZone(if (e.allDay) ZoneOffset.UTC else zone).toLocalDate()
            if (e.allDay) {
                val last = Instant.ofEpochMilli(e.end).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)
                !last.isBefore(today) && !start.isAfter(lastDay)
            } else e.end > now && !start.isAfter(lastDay)
        }.sortedBy { if (it.allDay) maxOf(it.begin, today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()) else it.begin }
    }

    fun open(e: Event): Intent =
        Intent(Intent.ACTION_VIEW)
            .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end)
}
