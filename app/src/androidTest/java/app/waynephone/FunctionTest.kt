package app.waynephone

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import app.waynephone.data.UnreadStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Each feature does its job, not just shows up: taps open the right app or chat, changes in Home
 * Screen Configuration stick after a restart, Quick Settings really changes the phone, and new
 * messages stay or go by the rules.
 */
@RunWith(AndroidJUnit4::class)
class FunctionTest : WayneTest() {

    private val audio get() = ctx.getSystemService(AudioManager::class.java)

    /** Waits for [pkg] to be the app in front. */
    private fun assertInFront(pkg: String, what: String) {
        val ok = device.wait(Until.hasObject(By.pkg(pkg)), 10_000) == true
        assertTrue("$what should open ($pkg), but in front is ${device.currentPackageName}", ok)
    }

    /** A notification's own "open this chat" (or "call back") action, which the test can see being pressed. */
    private inner class Pressable(action: String) : AutoCloseable {
        private val latch = CountDownLatch(1)
        private val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = latch.countDown()
        }
        val intent: PendingIntent

        init {
            ContextCompat.registerReceiver(ctx, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
            intent = PendingIntent.getBroadcast(ctx, action.hashCode(), Intent(action).setPackage(ctx.packageName), PendingIntent.FLAG_IMMUTABLE)
        }

        fun assertPressed(what: String) = assertTrue("$what wasn't pressed", latch.await(10, TimeUnit.SECONDS))
        override fun close() = ctx.unregisterReceiver(receiver)
    }

    // ---- Tiles and folders open the right app ----

    @Test
    fun phoneTileOpensThePhoneApp() {
        tap("Phone")
        assertInFront(Defaults.dialer(ctx), "The Phone tile")
    }

    @Test
    fun folderOpensTheAppTapped() {
        tap("Messaging")
        tap("Text messages")
        assertInFront(Defaults.sms(ctx), "Text messages in the folder")
    }

    @Test
    fun allAppsOpensTheAppTapped() {
        tap("Messaging")
        tap("All Apps")
        see("All Apps")
        // Settings is late in the alphabet: page forward until it shows.
        var pages = 0
        while (!exists(hasText("Settings") and hasClickAction()) && pages++ < 10) tap("More  ›")
        tap("Settings")
        assertInFront("com.android.settings", "Settings in All Apps")
    }

    // ---- New messages: tapping opens the chat; they stay until seen ----

    @Test
    fun tappingAMessageOpensThatChat() {
        Pressable("app.waynephone.test.OPEN_CHAT").use { chat ->
            arrive(message("Linda", "Dinner at 6?").copy(open = chat.intent))
            tap("Linda")
            chat.assertPressed("Linda's chat")
        }
    }

    @Test
    fun seeAllOpensTheChatTapped() {
        Pressable("app.waynephone.test.OPEN_CAROL").use { carol ->
            arrive(
                message("Linda", "Dinner at 6?", minutesAgo = 1),
                message("Bob", "Happy birthday!", minutesAgo = 2),
                message("Carol", "Photos from Sunday", minutesAgo = 3).copy(open = carol.intent),
            )
            tap("See all recent messages")
            tap("Carol")
            carol.assertPressed("Carol's chat")
        }
    }

    @Test
    fun missedCallPressesTheNotificationsOwnCallBack() {
        Pressable("app.waynephone.test.CALL_LINDA").use { callBack ->
            arrive(missedCall("Linda", number = "5551234567").copy(callBack = callBack.intent))
            tap("Call back")
            callBack.assertPressed("The missed call's Call back")
        }
    }

    @Test
    fun aSwipedAwayMessageStaysUntilTheChatIsOpened() {
        val linda = message("Linda", "Dinner at 6?")
        arrive(linda)
        // Swiped out of the notification shade by accident: it stays on home.
        instrumentation.runOnMainSync { UnreadStore.keep(ctx, linda) }
        arrive()
        see("Dinner at 6?")
        // Opening the chat from home clears it.
        tap("Linda")
        see("No new messages or calls")
        gone("Dinner at 6?")
    }

    @Test
    fun aSwipedAwayMessageGoesWhenItsAppIsOpened() {
        val linda = message("Linda", "Dinner at 6?")
        instrumentation.runOnMainSync { UnreadStore.keep(ctx, linda) }
        see("Dinner at 6?")
        // Opening WhatsApp from the folder counts as seeing it.
        tap("Messaging")
        see("1 new from Linda")
        tap("whatsapp")
        pressBack()
        see("No new messages or calls")
    }

    @Test
    fun aSwipedAwayMessageIsSavedForAfterARestart() {
        val linda = message("Linda", "Dinner at 6?")
        instrumentation.runOnMainSync { UnreadStore.keep(ctx, linda) }
        see("Dinner at 6?")
        // Saved on the phone, so it's still there after a restart or an app update.
        compose.waitUntil(5_000) {
            app.waynephone.data.KeptCodec.decode(ctx.getSharedPreferences("wayne_kept", Context.MODE_PRIVATE).getString("kept", null))
                .any { it.from == "Linda" && it.text == "Dinner at 6?" }
        }
    }

    @After
    fun forgetKeptMessages() {
        instrumentation.runOnMainSync { UnreadStore.openedApp(ctx, Defaults.WHATSAPP) }
    }

    // ---- Home Screen Configuration changes stick ----

    @Test
    fun renamingATileSticksAfterARestart() {
        tapDate(7)
        see("Home Screen Configuration")
        tap("Edit", index = 2) // Settings, Phone, Messaging
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("Chats")
        tap("Save")
        tap("Done")
        see(hasText("Chats") and hasClickAction(), what = "the renamed tile")
        assertTrue(!exists(hasText("Messaging") and hasClickAction()))
        compose.activityRule.scenario.recreate()
        see(hasText("Chats") and hasClickAction(), what = "the renamed tile after a restart")
        assertEquals("Chats", Prefs.tiles(ctx).first { it.id == "messaging" }.label)
    }

    @Test
    fun removingATileSticksAfterARestart() {
        tapDate(7)
        tap("Edit", index = 1) // Phone
        tap("Remove this tile")
        tap("Done")
        assertHome()
        assertTrue(!exists(hasText("Phone") and hasClickAction()))
        compose.activityRule.scenario.recreate()
        assertHome()
        assertTrue(!exists(hasText("Phone") and hasClickAction()))
    }

    @Test
    fun aStartedTimerShowsWhenTheClockPageIsOpenedAgain() {
        tapClock()
        tap("Start 10 min timer")
        assertHome(timeoutMs = 10_000)
        tapClock()
        see("Timer")
        assertTrue("the running timer should show, not the start buttons", !exists("No timer running"))
        see(hasText("Goes off at", substring = true), what = "Goes off at ...")
    }

    // ---- Quick Settings really changes the phone ----

    @Test
    fun ringerTileChangesTheRinger() {
        tap("Settings")
        tap("Ringer")
        compose.waitUntil(5_000) { audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE }
        see("Vibrate")
        tap("Ringer")
        compose.waitUntil(5_000) { audio.ringerMode == AudioManager.RINGER_MODE_NORMAL }
        see("Ring")
    }

    @Test
    fun ringerReminderIsFixedFromQuickSettings() {
        Prefs.setWatch(ctx, setOf(app.waynephone.data.Watch.RINGER))
        compose.activityRule.scenario.recreate()
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        tap("Ringer is on vibrate")
        tap("Ringer")
        compose.waitUntil(5_000) { audio.ringerMode == AudioManager.RINGER_MODE_NORMAL }
        pressBack()
        assertHome()
        // The reminder goes once the ringer is back on.
        gone("Ringer is on vibrate", timeoutMs = 10_000)
    }

    @Test
    fun unwatchedSettingsRaiseNoReminder() {
        // Nothing watched (as set up for these tests): vibrate shows no reminder.
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        assertHome()
        Thread.sleep(4_000)
        assertTrue(!exists("Ringer is on vibrate"))
    }
}
