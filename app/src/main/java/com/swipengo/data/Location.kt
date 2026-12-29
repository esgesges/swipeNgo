package com.swipengo.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

fun Context.has(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
fun Context.hasLocation() = LOCATION_PERMISSIONS.any { has(it) }

@SuppressLint("MissingPermission")
suspend fun Context.currentPosition(): LatLng? {
    if (!hasLocation()) return null
    val client = LocationServices.getFusedLocationProviderClient(this)
    return try {
        val last = client.lastLocation.await()
        val recent = last?.takeIf { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 5 * 60_000_000_000L }
        (recent ?: withTimeoutOrNull(5000) { client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await() } ?: last)
            ?.let { LatLng(it.latitude, it.longitude) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** Address typed by hand → coordinates. */
suspend fun Context.geocode(address: String): Pair<String, LatLng>? = withContext(Dispatchers.IO) {
    try {
        @Suppress("DEPRECATION")
        Geocoder(this@geocode, Locale.getDefault()).getFromLocationName(address, 1)?.firstOrNull()
            ?.let { (it.getAddressLine(0) ?: address) to LatLng(it.latitude, it.longitude) }
    } catch (_: Exception) {
        null
    }
}
