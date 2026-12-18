package com.sintelis.timemark.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class DeviceFixResult(
    val location: LocationState,
    val resolveAddress: Boolean
)

object CameraLocationPolicy {
    const val MAX_FIX_AGE_MS = 10_000L
    const val SHUTTER_WAIT_MS = 5_000L
    const val ADDRESS_LOOKUP_DISTANCE_M = 25.0

    private const val NANOS_PER_MS = 1_000_000L
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun isFresh(fixElapsedNanos: Long?, cameraOpenedAtNanos: Long?, nowNanos: Long): Boolean {
        if (fixElapsedNanos == null || cameraOpenedAtNanos == null) return false
        if (fixElapsedNanos < cameraOpenedAtNanos) return false
        if (nowNanos < fixElapsedNanos) return false
        return nowNanos - fixElapsedNanos <= MAX_FIX_AGE_MS * NANOS_PER_MS
    }

    fun readySnapshot(
        location: LocationState,
        fixElapsedNanos: Long?,
        cameraOpenedAtNanos: Long?,
        nowNanos: Long
    ): LocationState? =
        if (location.hasGpsFix && location.hasCoordinates &&
            isFresh(fixElapsedNanos, cameraOpenedAtNanos, nowNanos)
        ) {
            location
        } else {
            null
        }

    fun snapshotWithoutGps(location: LocationState): LocationState {
        val manualAddress = location.isAddressManual
        return LocationState(
            addressLine1 = if (manualAddress) location.addressLine1 else "",
            addressLine2 = if (manualAddress) location.addressLine2 else "",
            isAddressManual = manualAddress
        )
    }

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun applyFix(
        current: LocationState,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        addressPoint: Pair<Double, Double>?,
        canRetryAddress: Boolean,
        force: Boolean = false
    ): DeviceFixResult {
        val valid = latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
        if (!valid) return DeviceFixResult(current, false)

        val nearPreviousFix = current.hasCoordinates &&
            current.latitude != null && current.longitude != null &&
            distanceMeters(current.latitude, current.longitude, latitude, longitude) <
            ADDRESS_LOOKUP_DISTANCE_M
        val hasAddress = current.addressLine1.isNotBlank() || current.addressLine2.isNotBlank()
        val nearResolvedAddress = addressPoint != null &&
            distanceMeters(addressPoint.first, addressPoint.second, latitude, longitude) <
            ADDRESS_LOOKUP_DISTANCE_M
        val keepAddress = current.isAddressManual || (hasAddress && nearResolvedAddress)
        val updated = current.copy(
            latitude = latitude,
            longitude = longitude,
            addressLine1 = if (keepAddress) current.addressLine1 else "",
            addressLine2 = if (keepAddress) current.addressLine2 else "",
            isManualLocked = false,
            hasGpsFix = true,
            accuracyMeters = accuracyMeters
        )
        val resolveAddress = !current.isAddressManual &&
            (force || !nearPreviousFix || (hasAddress && !keepAddress) || (!hasAddress && canRetryAddress))
        return DeviceFixResult(updated, resolveAddress)
    }
}
