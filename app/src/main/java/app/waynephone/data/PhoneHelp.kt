package app.waynephone.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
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
    val battery: Int,
    val charging: Boolean,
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
        val batt = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batt?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batt?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (batt?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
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
            battery = if (level >= 0 && scale > 0) level * 100 / scale else -1,
            charging = plugged,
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

    /** Opens the phone app with the helper's number ready; he presses the green button. */
    fun callHelper(number: String) = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
}
