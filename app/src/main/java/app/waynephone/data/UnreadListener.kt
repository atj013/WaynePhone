package app.waynephone.data

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import app.waynephone.Defaults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A message or missed call waiting for Wayne, taken from a notification. */
data class Unread(
    val key: String,
    val pkg: String,
    /** Who it's from (or the group chat's name). */
    val from: String,
    val text: String,
    val time: Long,
    val missedCall: Boolean,
    /** Opens the chat / call log, as tapping the notification would. */
    val open: PendingIntent?,
    /** A missed call's own "Call back" button, when the phone app offers one. */
    val callBack: PendingIntent? = null,
    /** A missed call's number, when the notification says it (for dialling without [callBack]). */
    val number: String? = null,
)

/**
 * What the listener currently sees, plus items swiped out of the shade without being opened
 * ("kept"), so an accidental swipe doesn't lose a message. Kept items go once the chat is
 * opened from home or its app is opened from a tile. The home screen filters by the apps
 * chosen in Setup.
 */
object UnreadStore {
    private val _items = MutableStateFlow<List<Unread>>(emptyList())
    val items: StateFlow<List<Unread>> = _items

    private var live: List<Unread> = emptyList()
    private var kept: List<Unread> = emptyList()
    private var loaded = false
    private var prefs: android.content.SharedPreferences? = null

    private fun load(c: Context) {
        if (loaded) return
        loaded = true
        prefs = c.applicationContext.getSharedPreferences("wayne_kept", Context.MODE_PRIVATE)
        kept = KeptCodec.decode(prefs?.getString("kept", null))
    }

    private fun publish() {
        val liveKeys = live.map { it.key }.toSet()
        _items.value = (live + kept.filter { it.key !in liveKeys }).sortedByDescending { it.time }
        prefs?.edit()?.putString("kept", KeptCodec.encode(kept))?.apply()
    }

    internal fun set(c: Context, list: List<Unread>) {
        load(c)
        live = list
        publish()
    }

    /** Swiped away (not opened): keep showing it on home. */
    internal fun keep(c: Context, u: Unread) {
        load(c)
        kept = kept.filter { it.key != u.key } + u
        publish()
    }

    /** Opened from the shade, or cleared by its app (read there): nothing to keep. */
    internal fun drop(c: Context, key: String) {
        load(c)
        if (kept.none { it.key == key }) return
        kept = kept.filter { it.key != key }
        publish()
    }

    /** Wayne opened this chat from home: forget kept items for it. */
    fun opened(c: Context, u: Unread) {
        load(c)
        kept = kept.filter { !(it.pkg == u.pkg && it.from.equals(u.from, true) && it.missedCall == u.missedCall) }
        publish()
    }

    /** Wayne opened this app from a tile or folder: he's seen what was waiting there. */
    fun openedApp(c: Context, pkg: String) {
        load(c)
        if (kept.none { it.pkg == pkg }) return
        kept = kept.filter { it.pkg != pkg }
        publish()
    }

    fun hasAccess(c: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)

    /** The system screen where notification access is turned on for this app. */
    fun accessSettings(c: Context): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(c, UnreadListener::class.java).flattenToString(),
            )
}

/**
 * Keeps [UnreadStore] in step with the notification shade, so new texts and missed calls
 * show on the home screen instead of getting lost in the drawer. They disappear when the
 * app clears its notification (usually once the chat is opened).
 */
class UnreadListener : NotificationListenerService() {

    override fun onListenerConnected() = refresh()

    override fun onListenerDisconnected() {
        UnreadStore.set(this, emptyList())
        ClockTimerStore.clear()
        requestRebind(ComponentName(this, UnreadListener::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn != null) {
            when (reason) {
                // Swiped away or "Clear": easy to do by accident, so keep it on home.
                REASON_CANCEL, REASON_CANCEL_ALL, REASON_GROUP_SUMMARY_CANCELED ->
                    parse(sbn)?.let { UnreadStore.keep(this, it) }
                else -> UnreadStore.drop(this, sbn.key)
            }
        }
        refresh()
    }

    private fun refresh() {
        val all = runCatching { activeNotifications }.getOrNull().orEmpty()
        UnreadStore.set(this, all.mapNotNull { parse(it) })
        ClockTimerStore.update(all.toList())
    }

    private fun parse(sbn: StatusBarNotification): Unread? {
        val n = sbn.notification ?: return null
        // Group summaries ("3 messages from 2 chats") and ongoing ones (a call in progress) aren't messages.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return null
        if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return null

        val extras = n.extras ?: return null
        // Replied from the notification: the chat's newest line is ours, so nothing is waiting.
        if (lastIsMine(extras)) return null
        val title = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: return null
        val text = lastMessage(extras)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: ""

        val isDialer = Defaults.isDialer(this, sbn.packageName)
        val missed = n.category == Notification.CATEGORY_MISSED_CALL ||
            (isDialer && (n.channelId?.contains("missed", true) == true || title.contains("missed", true)))
        // From the phone app, only missed calls count (not voicemail setup, call reminders, etc.).
        if (isDialer && !missed) return null

        return Unread(
            key = sbn.key,
            pkg = sbn.packageName,
            // A missed call's title is "Missed call"; the caller is in the text.
            from = if (missed) text.ifBlank { title } else cleanTitle(title),
            text = if (missed) "" else text,
            time = n.`when`.takeIf { it > 0 } ?: sbn.postTime,
            missedCall = missed,
            open = n.contentIntent,
            callBack = if (missed) n.actions?.firstOrNull { a ->
                val t = a.title?.toString().orEmpty()
                t.contains("call", true) && !t.contains("message", true) && !t.contains("text", true)
            }?.actionIntent else null,
            number = if (missed) callerNumber(extras, text, title) else null,
        )
    }

    /** The newest message in a chat-style notification. */
    private fun lastMessage(extras: Bundle): String? {
        @Suppress("DEPRECATION")
        val msgs = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return null
        return (msgs.lastOrNull() as? Bundle)?.getCharSequence("text")?.toString()
    }

    /**
     * Whether the newest message in a chat-style notification was sent by the phone's owner
     * (Android shows it as "You"). Own messages have no sender, or the same person as the
     * notification's "self".
     */
    @Suppress("DEPRECATION")
    private fun lastIsMine(extras: Bundle): Boolean {
        val last = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle ?: return false
        val person = last.getParcelable<android.app.Person>("sender_person")
        val sender = last.getCharSequence("sender")?.toString()
        if (person == null && sender.isNullOrBlank()) return true
        val self = extras.getParcelable<android.app.Person>(Notification.EXTRA_MESSAGING_PERSON)
        val selfName = self?.name?.toString() ?: extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)?.toString()
        if (person != null && self != null) {
            if (person.key != null && person.key == self.key) return true
            if (person.uri != null && person.uri == self.uri) return true
        }
        val name = person?.name?.toString() ?: sender
        return selfName != null && name == selfName
    }

    /** The caller's number: from the notification's person ("tel:…"), or text that is a number. */
    @Suppress("DEPRECATION")
    private fun callerNumber(extras: Bundle, vararg texts: String): String? {
        val people = extras.getParcelableArrayList<android.app.Person>(Notification.EXTRA_PEOPLE_LIST)
        people?.firstNotNullOfOrNull { it.uri?.takeIf { u -> u.startsWith("tel:") }?.removePrefix("tel:") }?.let { return it }
        return texts.firstOrNull { it.matches(Regex("""[+()\d\s.-]{7,}""")) }?.trim()
    }

    /** "Linda (3 messages)" → "Linda". */
    private fun cleanTitle(t: String) = t.replace(Regex("""\s*\(\d+ (new )?messages?\)$"""), "").trim()
}

/** New items from one person in one app, shown as a single row ("Linda · 2"). */
data class UnreadGroup(val latest: Unread, val count: Int) {
    val pkg get() = latest.pkg
    val from get() = latest.from
    val missedCall get() = latest.missedCall
}

/** Groups by person, app and kind (message vs missed call); newest group first. */
fun groupUnread(items: List<Unread>): List<UnreadGroup> =
    items.groupBy { Triple(it.pkg, it.from.lowercase(), it.missedCall) }
        .values
        .map { list -> UnreadGroup(list.maxBy { it.time }, list.size) }
        .sortedByDescending { it.latest.time }

/** Kept items on disk (the open action can't be saved; the app opens instead). */
internal object KeptCodec {
    fun encode(list: List<Unread>): String = org.json.JSONArray().apply {
        list.forEach { u ->
            put(
                org.json.JSONObject().put("key", u.key).put("pkg", u.pkg).put("from", u.from)
                    .put("text", u.text).put("time", u.time).put("missed", u.missedCall),
            )
        }
    }.toString()

    fun decode(json: String?): List<Unread> = runCatching {
        val a = org.json.JSONArray(json ?: return emptyList())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Unread(o.getString("key"), o.getString("pkg"), o.getString("from"), o.optString("text"), o.getLong("time"), o.optBoolean("missed"), null)
        }
    }.getOrDefault(emptyList())
}
