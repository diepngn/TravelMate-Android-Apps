package com.travelmate.arnav.geo

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.os.Build
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.travelmate.arnav.domain.model.ArCapabilityReport
import com.travelmate.arnav.domain.model.DepthSupport
import com.travelmate.arnav.domain.model.SensorDiagnostics

sealed interface ArCoreInstallOutcome {
    data object Installed : ArCoreInstallOutcome
    data object InstallRequested : ArCoreInstallOutcome
    data class Failed(val reason: String) : ArCoreInstallOutcome
}

/**
 * Cầu nối Android Runtime kiểm tra ARCore, Depth API, quyền Camera/Location và cảm biến thực tế.
 * Đặt trong package com.travelmate.arnav để dùng chung cho Customer App và Partner App sau này.
 */
object AndroidArCapabilityChecker {

    val REQUIRED_RUNTIME_PERMISSIONS: Array<String> = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    /**
     * Kiểm tra bất đồng bộ theo khuyến nghị chính thức của ARCore để tránh trạng thái UNKNOWN_CHECKING kéo dài.
     */
    fun checkAvailabilityAsync(
        context: Context,
        depthSupport: DepthSupport? = null,
        onResult: (ArCapabilityReport) -> Unit
    ) {
        val appContext = context.applicationContext
        runCatching {
            ArCoreApk.getInstance().checkAvailabilityAsync(appContext) { availability ->
                onResult(buildReport(appContext, availability.name, depthSupport))
            }
        }.onFailure {
            onResult(buildReport(appContext, ArCoreApk.Availability.UNKNOWN_ERROR.name, depthSupport))
        }
    }

    /**
     * Kiểm tra nhanh đồng bộ (có thể trả CHECKING ở lần gọi đầu tiên trước khi hoàn tất tra cứu từ xa).
     */
    fun checkSnapshot(
        context: Context,
        depthSupport: DepthSupport? = null
    ): ArCapabilityReport {
        val appContext = context.applicationContext
        val availabilityName = runCatching {
            ArCoreApk.getInstance().checkAvailability(appContext).name
        }.getOrDefault(ArCoreApk.Availability.UNKNOWN_ERROR.name)
        return buildReport(appContext, availabilityName, depthSupport)
    }

    /**
     * Đọc mức hỗ trợ Depth trên Session đã khởi tạo thành công; không suy đoán trước khi có Session.
     */
    fun inspectDepthSupport(session: Session): DepthSupport {
        val automatic = runCatching {
            session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
        }.getOrDefault(false)
        val raw = runCatching {
            session.isDepthModeSupported(Config.DepthMode.RAW_DEPTH_ONLY)
        }.getOrDefault(false)
        return DepthSupport(
            automaticDepthSupported = automatic,
            rawDepthSupported = raw
        )
    }

    fun requestInstallIfNeeded(
        activity: Activity,
        userRequestedInstall: Boolean
    ): ArCoreInstallOutcome {
        return runCatching {
            when (ArCoreApk.getInstance().requestInstall(activity, userRequestedInstall)) {
                ArCoreApk.InstallStatus.INSTALLED -> ArCoreInstallOutcome.Installed
                ArCoreApk.InstallStatus.INSTALL_REQUESTED -> ArCoreInstallOutcome.InstallRequested
            }
        }.getOrElse { error ->
            ArCoreInstallOutcome.Failed(
                error.message ?: "Không thể cài đặt hoặc kích hoạt Google Play Services for AR."
            )
        }
    }

    fun inspectSensors(context: Context): SensorDiagnostics {
        val packageManager = context.packageManager
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        val hasRearCamera = hasRearCamera(context, packageManager)
        val hasAccelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasGyroscope = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
        val hasMagnetometer = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null
        val hasGpsHardware = packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)
        val isLocationEnabled = checkLocationServicesEnabled(context)

        return SensorDiagnostics(
            hasRearCamera = hasRearCamera,
            hasAccelerometer = hasAccelerometer,
            hasGyroscope = hasGyroscope,
            hasMagnetometer = hasMagnetometer,
            hasGpsHardware = hasGpsHardware,
            isLocationEnabled = isLocationEnabled
        )
    }

    private fun buildReport(
        context: Context,
        availabilityName: String,
        depthSupport: DepthSupport?
    ): ArCapabilityReport {
        val hasCamera = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val hasFine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        return ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCapabilityEvaluator.mapAvailabilityName(availabilityName),
            hasCameraPermission = hasCamera,
            hasFineLocationPermission = hasFine,
            hasCoarseLocationPermission = hasCoarse,
            sensors = inspectSensors(context),
            depthSupport = depthSupport
        )
    }

    private fun hasRearCamera(context: Context, packageManager: PackageManager): Boolean {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val hasBackFacing = runCatching {
            cameraManager?.cameraIdList?.any { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: false
        }.getOrDefault(false)

        return hasBackFacing || packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    @Suppress("DEPRECATION")
    private fun checkLocationServicesEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            runCatching {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }
}
