package com.rbit.apps.salesbridgehub.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.round

/** GPS position for visit check-in and check-out, from the platform LocationManager (no Play Services). */
object GeoLocation {
    val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun granted(context: Context) = PERMISSIONS.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    /** Current position rounded to 6 decimals, or nulls when location is off or not allowed: the server decides whether it's required. */
    @SuppressLint("MissingPermission")
    suspend fun current(context: Context): Pair<Double?, Double?> {
        if (!granted(context)) return null to null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null to null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) return null to null

        var loc: Location? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            loc = withTimeoutOrNull(12_000) {
                suspendCancellableCoroutine { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(providers.first(), signal, ContextCompat.getMainExecutor(context)) { l -> if (cont.isActive) cont.resume(l) }
                }
            }
        }
        if (loc == null) {
            loc = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        }
        return loc?.let { round(it.latitude * 1e6) / 1e6 to round(it.longitude * 1e6) / 1e6 } ?: (null to null)
    }
}
