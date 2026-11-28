package app.waynephone.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** The phone's rough location for the weather (network-level, no GPS needed). */
object HereLocation {
    const val NAME = "Current location"

    fun hasPermission(c: Context) =
        c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** A [Place] for where the phone is now, or null without permission or a fix. */
    suspend fun place(c: Context): Place? {
        if (!hasPermission(c)) return null
        val lm = c.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        val recent = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.takeIf { System.currentTimeMillis() - it.time < 3 * 60 * 60 * 1000L }
        val loc = recent ?: providers.firstOrNull()?.let { p ->
            withTimeoutOrNull(15_000) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        lm.getCurrentLocation(p, null, c.mainExecutor) { cont.resume(it) }
                    }.onFailure { cont.resume(null) }
                }
            }
        } ?: return null
        return Place(NAME, loc.latitude, loc.longitude)
    }
}
