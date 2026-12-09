package com.travelmate.arnav.geo

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs

data class DeviceGeoFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?
)

/**
 * Lấy vị trí GPS thực tế trên thiết bị qua FusedLocationProviderClient.
 * Tuyệt đối không trả về tọa độ giả lập khi mất tín hiệu hoặc thiếu quyền.
 */
object DeviceLocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun fetchRealLocation(context: Context): DeviceGeoFix? {
        val appContext = context.applicationContext
        val hasFine = appContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasFine) return null

        val client = LocationServices.getFusedLocationProviderClient(appContext)
        val freshFix = suspendCancellableCoroutine<DeviceGeoFix?> { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }

            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { loc ->
                    if (loc != null && isUsableLatLng(loc.latitude, loc.longitude)) {
                        cont.resume(
                            DeviceGeoFix(
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null
                            )
                        )
                    } else {
                        cont.resume(null)
                    }
                }
                .addOnFailureListener {
                    cont.resume(null)
                }
        }
        if (freshFix != null) return freshFix

        return suspendCancellableCoroutine { cont ->
            client.lastLocation
                .addOnSuccessListener { loc ->
                    if (loc != null &&
                        (System.currentTimeMillis() - loc.time) <= 60_000L &&
                        isUsableLatLng(loc.latitude, loc.longitude)
                    ) {
                        cont.resume(
                            DeviceGeoFix(
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null
                            )
                        )
                    } else {
                        cont.resume(null)
                    }
                }
                .addOnFailureListener {
                    cont.resume(null)
                }
        }
    }

    private fun isUsableLatLng(lat: Double, lng: Double): Boolean {
        if (!lat.isFinite() || !lng.isFinite()) return false
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return false
        return !(abs(lat) < 1e-7 && abs(lng) < 1e-7)
    }

    /**
     * Luồng cập nhật vị trí GPS liên tục theo bước đi bộ, tự giải phóng khi thoát AR Overlay.
     */
    @SuppressLint("MissingPermission")
    fun locationFlow(context: Context): Flow<DeviceGeoFix> = callbackFlow {
        val appContext = context.applicationContext
        val hasFine = appContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasFine) {
            close()
            return@callbackFlow
        }

        val client = LocationServices.getFusedLocationProviderClient(appContext)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_500L)
            .setMinUpdateIntervalMillis(1_000L)
            .setMinUpdateDistanceMeters(1.0f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                if (isUsableLatLng(loc.latitude, loc.longitude)) {
                    trySend(
                        DeviceGeoFix(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null
                        )
                    )
                }
            }
        }

        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose {
            client.removeLocationUpdates(callback)
        }
    }
}
