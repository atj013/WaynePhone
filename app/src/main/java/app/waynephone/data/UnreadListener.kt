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
)

/** What the listener currently sees. The home screen filters it by the apps chosen in Setup. */
object UnreadStore {
    private val _items = MutableStateFlow<List<Unread>>(emptyList())
    val items: StateFlow<List<Unread>> = _items

    internal fun set(list: List<Unread>) {
        _items.value = list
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
        UnreadStore.set(emptyList())
        ClockTimerStore.clear()
        requestRebind(ComponentName(this, UnreadListener::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val all = runCatching { activeNotifications }.getOrNull().orEmpty()
        UnreadStore.set(all.mapNotNull { parse(it) }.sortedByDescending { it.time })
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
