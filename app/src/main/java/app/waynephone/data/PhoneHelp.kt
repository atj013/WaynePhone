package app.waynephone.data

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.provider.Settings

/** The things that most often make a phone "stop working", in one snapshot. */
data class PhoneStatus(
    val wifiOn: Boolean,
    val wifiConnected: Boolean,
    /** Some working internet, and over which: "Wi-Fi", "mobile data", or null for none. */
    val internetVia: String?,
    val ringerOn: Boolean,
    val dndOn: Boolean,
    val airplaneOn: Boolean,
)

/**
 * Reads phone state and fixes what an app is allowed to fix. Android doesn't let apps flip
 * Wi-Fi, mobile data or airplane mode, so those open the system's own pop-up switch instead.
 */
object PhoneHelp {

    fun read(c: Context): PhoneStatus {
        val wifi = c.getSystemService(WifiManager::class.java)
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val onCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val audio = c.getSystemService(AudioManager::class.java)
        val nm = c.getSystemService(NotificationManager::class.java)
        return PhoneStatus(
            wifiOn = wifi?.isWifiEnabled == true,
            wifiConnected = onWifi,
            internetVia = when {
                !online -> null
                onWifi -> "Wi-Fi"
                onCell -> "mobile data"
                else -> "the internet"
            },
            ringerOn = audio != null && audio.ringerMode == AudioManager.RINGER_MODE_NORMAL &&
                audio.getStreamVolume(AudioManager.STREAM_RING) > 0,
            dndOn = nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
            airplaneOn = Settings.Global.getInt(c.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
        )
    }

    fun wifiPanel() = Intent(Settings.Panel.ACTION_WIFI)
    fun internetPanel() = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
    fun airplaneSettings() = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
    fun volumePanel() = Intent(Settings.Panel.ACTION_VOLUME)

    /** Ringer to normal and, if it was turned all the way down, to about 3/4 volume. False if not allowed. */
    fun ringerOn(c: Context): Boolean = runCatching {
        val audio = c.getSystemService(AudioManager::class.java) ?: return false
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_RING)
        if (audio.getStreamVolume(AudioManager.STREAM_RING) < max / 2) {
            audio.setStreamVolume(AudioManager.STREAM_RING, (max * 3 + 3) / 4, AudioManager.FLAG_SHOW_UI)
        }
        audio.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }.getOrDefault(false)

    /** Whether family has allowed this app to turn Do Not Disturb off (granted in Setup). */
    fun canControlDnd(c: Context): Boolean =
        c.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true

    fun dndAccessSettings() = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    /** Turns Do Not Disturb off. False if not allowed. */
    fun dndOff(c: Context): Boolean = runCatching {
        val nm = c.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        true
    }.getOrDefault(false)

    /** Turns the flashlight on or off. False if the phone has none or the camera is busy. */
    fun torch(c: Context, on: Boolean): Boolean = runCatching {
        val cam = c.getSystemService(CameraManager::class.java) ?: return false
        val id = cam.cameraIdList.firstOrNull {
            cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        cam.setTorchMode(id, on)
        true
    }.getOrDefault(false)

    /** Whether the restart helper (an accessibility service) is turned on in Android settings. */
    fun canRestart(c: Context): Boolean {
        val on = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return on.split(':').any { ComponentName.unflattenFromString(it)?.let { cn -> cn.packageName == c.packageName && cn.className == RestartHelper::class.java.name } == true }
    }

    fun accessibilitySettings() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    /** Opens Android's power menu (Restart / Power off). False if the helper isn't on. */
    fun showPowerMenu(): Boolean = RestartHelper.powerMenu()
}

/**
 * Only job: open Android's power menu so Quick Settings can offer "Restart". Apps can't restart a
 * phone themselves; an accessibility service may show the menu, and Wayne taps Restart there.
 * It reads nothing from the screen.
 */
class RestartHelper : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        private var instance: RestartHelper? = null
        fun powerMenu(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG) == true
    }
}
