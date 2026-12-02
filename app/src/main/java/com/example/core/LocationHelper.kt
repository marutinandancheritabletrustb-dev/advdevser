package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val city: String,
    val district: String,
    val state: String,
    val pinCode: String,
    val fromGps: Boolean
)

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentGpsLocation(context: Context): Result<ResolvedLocation> =
        withContext(Dispatchers.IO) {
            try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val location: Location = suspendCancellableCoroutine<Location?> { cont ->
                    val tokenSource = CancellationTokenSource()
                    cont.invokeOnCancellation { tokenSource.cancel() }
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token)
                        .addOnSuccessListener { loc ->
                            if (loc != null) {
                                if (cont.isActive) cont.resume(loc)
                            } else {
                                client.lastLocation
                                    .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                            }
                        }
                        .addOnFailureListener {
                            client.lastLocation
                                .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                        }
                } ?: return@withContext Result.failure(
                    IllegalStateException("GPS coordinates unavailable right now. You can pick your city manually.")
                )

                val resolved = reverseGeocode(context, location.latitude, location.longitude)
                Result.success(resolved)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): ResolvedLocation {
        val fallbackNearest = IndiaLegalDirectoryData.majorCities.minByOrNull { city ->
            IndiaLegalDirectoryData.calculateDistanceKm(latitude, longitude, city.latitude, city.longitude)
        }
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<Address?> { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1) { list ->
                        if (cont.isActive) cont.resume(list.firstOrNull())
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }
            ResolvedLocation(
                latitude = latitude,
                longitude = longitude,
                city = address?.locality ?: address?.subAdminArea ?: fallbackNearest?.city ?: "Current Location",
                district = address?.subAdminArea ?: address?.locality ?: fallbackNearest?.district ?: "",
                state = address?.adminArea ?: fallbackNearest?.state ?: "India",
                pinCode = address?.postalCode ?: fallbackNearest?.pinCode ?: "",
                fromGps = true
            )
        } catch (_: Exception) {
            ResolvedLocation(
                latitude = latitude,
                longitude = longitude,
                city = fallbackNearest?.city ?: "GPS Location",
                district = fallbackNearest?.district ?: "",
                state = fallbackNearest?.state ?: "India",
                pinCode = fallbackNearest?.pinCode ?: "",
                fromGps = true
            )
        }
    }
}
