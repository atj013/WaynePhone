package app.waynephone

import android.media.AudioManager
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Taps through every Wayne screen and checks each one opens, works, and leads back home. */
@RunWith(AndroidJUnit4::class)
class NavigationTest : WayneTest() {

    @Test
    fun homeShowsTheBasics() {
        assertHome()
        see("No new messages or calls")
        see(hasText("Phone") and hasClickAction(), what = "the Phone tile")
    }

    @Test
    fun backOnHomeStaysOnHome() {
        assertHome()
        repeat(5) { pressBack() }
        assertHome()
        assertTrue("WayneUI should still be in front", device.currentPackageName == ctx.packageName)
    }

    @Test
    fun quickSettingsEveryTile() {
        tap("Settings")
        see("Quick Settings")
        // Wi-Fi, data and airplane mode open Android's own switch (stubbed here); nothing should crash.
        tap("Wi-Fi")
        intended(hasAction(Settings.Panel.ACTION_WIFI))
        tap("Mobile data")
        intended(hasAction(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        tap("Airplane mode")
        intended(hasAction(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
        // Ringer: Ring -> Vibrate -> Ring.
        tap("Ringer")
        see("Vibrate")
        tap("Ringer")
        see("Ring")
        // Restart without the helper turned on: the side-button steps show.
        tap("Restart")
        see("To restart:")
        // Settings opens the phone's own Settings app.
        tap("All phone settings")
        intended(hasAction(Settings.ACTION_SETTINGS))
        see("Quick Settings")
        pressBack()
        assertHome()
    }

    @Test
    fun messagingFolder() {
        tap("Messaging")
        see("Text messages")
        see("Nothing new")
        // WhatsApp isn't installed on the test phone: tapping it must not crash or leave the folder.
        tap("whatsapp")
        see("Text messages")
        pressBack()
        assertHome()
    }

    @Test
    fun allAppsFromTheFolder() {
        tap("Messaging")
        tap("All Apps")
        // The folder's "Nothing new" lines are gone: this is the All Apps page.
        gone("Nothing new")
        see("All Apps")
        pressBack()
        assertHome()
    }

    @Test
    fun clockPageTimerAndAlarms() {
        tapClock()
        see("Alarms")
        see("No timer running")
        see("10 min")
        tap("+")
        see("15 min")
        tap("−")
        tap("−")
        see("5 min")
        tap("Add or change alarms")
        intended(hasAction(AlarmClock.ACTION_SHOW_ALARMS))
        tap("Start 5 min timer")
        intended(allOf(hasAction(AlarmClock.ACTION_SET_TIMER), hasExtra(AlarmClock.EXTRA_LENGTH, 300)))
        see("Timer started")
        // The confirmation goes back home by itself.
        assertHome(timeoutMs = 10_000)
    }

    @Test
    fun timerStepsStopAtTheEnds() {
        tapClock()
        repeat(20) { tap("−") }
        see("1 min")
        repeat(20) { tap("+") }
        see("2 hours")
        pressBack()
        assertHome()
    }

    @Test
    fun everyScreenGoesHomeWithBack() {
        for (open in screens) {
            open()
            repeat(3) { pressBack() }
            assertHome()
        }
    }

    @Test
    fun everyScreenGoesHomeWithHome() {
        for (open in screens) {
            open()
            pressHome()
            assertHome()
        }
    }

    @Test
    fun phoneTileOpensThePhonePageWithTabs() {
        tap("Phone")
        for (t in listOf("Favorites", "Recent", "Keypad", "Contacts")) see(hasText(t) and hasClickAction(), what = "the $t tab")
        // Keypad: type a number, Call asks first, Cancel comes back to the keypad.
        tap("Keypad")
        see("Type a number")
        tap("5"); tap("5"); tap("5")
        tap("Call")
        see("Cancel")
        tap("Cancel")
        see(hasContentDescription("Delete"), what = "the keypad with a number typed")
        tap("Contacts")
        see(hasText("Tap the first letter of a name") or hasText("Allow contacts") or hasText("No contacts with phone numbers yet."), what = "the Contacts tab")
        pressHome()
        assertHome()
    }

    @Test
    fun sixDateTapsDoNothing() {
        tapDate(6)
        assertHome()
        assertTrue(!exists("Home Screen Configuration"))
    }

    @Test
    fun homeScreenConfiguration() {
        tapDate(7)
        see("Home Screen Configuration")
        // Tile editor opens and cancels.
        tap("Add folder")
        tap("Cancel")
        see("Home Screen Configuration")
        tap("Edit", index = 1)
        tap("Cancel")
        // Done and Back both leave it.
        tap("Done")
        assertHome()
        tapDate(7)
        see("Home Screen Configuration")
        pressBack()
        assertHome()
    }

    @Test
    fun settingsReminderOpensQuickSettings() {
        Prefs.setWatch(ctx, setOf(app.waynephone.data.Watch.RINGER))
        compose.activityRule.scenario.recreate()
        ctx.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_VIBRATE
        see("Ringer is on vibrate", timeoutMs = 10_000)
        tap("Ringer is on vibrate")
        see("Quick Settings")
        pressBack()
        assertHome()
    }

    /** Ways into each Wayne screen from home. */
    private val screens: List<() -> Unit> = listOf(
        { tap("Settings"); see("Quick Settings") },
        { tap("Messaging"); see("Text messages") },
        { tapClock(); see("Alarms") },
    )
}
