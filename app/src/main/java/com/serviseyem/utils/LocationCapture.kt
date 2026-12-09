package com.serviseyem.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * LocationCapture
 * يلتقط موقعاً حياً ودقيقاً من FusedLocationProvider و GPS_PROVIDER / NETWORK_PROVIDER
 * بشكل متوازي وموثوق (حتى في وضع الطيران مع تشغيل GPS أو عند بطء خدمات جوجل).
 */
object LocationCapture {

    fun hasLocationPermission(context: Context): Boolean {
        val appCtx = context.applicationContext
        val fine = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun isValidFix(loc: Location?, maxAccuracyM: Float): Boolean {
        if (loc == null) return false
        if (!LandmarkAddress.isValid(loc.latitude, loc.longitude)) return false
        if (loc.hasAccuracy() && loc.accuracy > maxAccuracyM) return false
        return true
    }

    @SuppressLint("MissingPermission")
    suspend fun fresh(
        context: Context,
        timeoutMs: Long = 8_000L,
        maxAccuracyM: Float = 2500f
    ): Location? {
        val appCtx = context.applicationContext
        if (!hasLocationPermission(appCtx)) return null

        // 1. محاولة FusedLocationProvider بأعلى دقة
        val fusedLoc = try {
            val client = LocationServices.getFusedLocationProviderClient(appCtx)
            val cts = CancellationTokenSource()
            val loc = withTimeoutOrNull(timeoutMs.coerceAtMost(4_500L)) {
                suspendCancellableCoroutine<Location?> { cont ->
                    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                        .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                    cont.invokeOnCancellation { cts.cancel() }
                }
            }
            cts.cancel()
            if (isValidFix(loc, maxAccuracyM)) loc else null
        } catch (_: Throwable) {
            null
        }
        if (fusedLoc != null) return fusedLoc

        // 2. طلب إشارة حية مباشرة من شريحة GPS أو الشبكة عبر LocationManager
        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm != null) {
            val liveNative = try {
                withTimeoutOrNull((timeoutMs - 2_000L).coerceAtLeast(3_500L)) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val listener = object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                if (isValidFix(location, maxAccuracyM)) {
                                    runCatching { lm.removeUpdates(this) }
                                    if (cont.isActive) cont.resume(location)
                                }
                            }
                            @Deprecated("Deprecated in API 29")
                            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                            override fun onProviderEnabled(provider: String) {}
                            override fun onProviderDisabled(provider: String) {}
                        }
                        try {
                            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, listener, Looper.getMainLooper())
                            }
                            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 500L, 0f, listener, Looper.getMainLooper())
                            }
                        } catch (_: Throwable) {
                            runCatching { lm.removeUpdates(listener) }
                            if (cont.isActive) cont.resume(null)
                        }
                        cont.invokeOnCancellation {
                            runCatching { lm.removeUpdates(listener) }
                        }
                    }
                }
            } catch (_: Throwable) {
                null
            }
            if (isValidFix(liveNative, maxAccuracyM)) return liveNative
        }

        // 3. آخر موقع محفوظ صالح من أي مزوّد متاح
        val lastKnown = try {
            val client = LocationServices.getFusedLocationProviderClient(appCtx)
            val fusedLast = withTimeoutOrNull(1_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    client.lastLocation
                        .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
            }
            val gpsLast = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val netLast = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val passiveLast = lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            listOfNotNull(fusedLast, gpsLast, netLast, passiveLast)
                .filter { isValidFix(it, maxAccuracyM) }
                .maxByOrNull { it.time }
        } catch (_: Throwable) {
            null
        }

        return lastKnown
    }
}
