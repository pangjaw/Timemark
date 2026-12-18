package com.sintelis.timemark.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos

class LocationController(private val context: Context) {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private var activeListener: LocationListener? = null
    private var activeCallback: ((Location) -> Unit)? = null
    private var onLocationUnavailable: (() -> Unit)? = null
    private var receiverRegistered = false
    private var cameraMode = false
    private var cameraOpenedAtNanos: Long? = null

    private val providerChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val listener = activeListener ?: return
            if (!hasLocationPermission()) {
                onLocationUnavailable?.invoke()
                stopUpdates()
                return
            }
            runCatching { locationManager.removeUpdates(listener) }
            if (isLocationEnabled()) registerActiveProviders(listener) else onLocationUnavailable?.invoke()
        }
    }

    fun hasFineLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(): Boolean {
        val fine = hasFineLocationPermission()
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isApproximateLocation(): Boolean = hasLocationPermission() && !hasFineLocationPermission()

    fun isLocationEnabled(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            runCatching {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }

    @SuppressLint("MissingPermission")
    fun startUpdates(onUnavailable: () -> Unit, onLocationFix: (Location) -> Unit) {
        activeCallback = onLocationFix
        onLocationUnavailable = onUnavailable
        if (!hasLocationPermission()) {
            stopUpdates()
            return
        }
        if (activeListener != null) return

        val listener = LocationListener { location ->
            if (hasLocationPermission() && isLocationEnabled()) activeCallback?.invoke(location)
        }
        activeListener = listener
        cameraMode = false
        cameraOpenedAtNanos = null
        registerProviders(listener)
        registerProviderReceiver()

        // Emit only reasonably fresh cached fix for responsive UI.
        bestLastKnownLocation()?.let { location ->
            activeCallback?.invoke(location)
        }
    }

    /**
     * Satu listener lokasi selama kamera terbuka; pindah slot tidak memanggil ulang
     * metode ini. Mengembalikan waktu monotonik kamera dibuka untuk syarat fix baru.
     */
    @SuppressLint("MissingPermission")
    fun startCameraUpdates(onUnavailable: () -> Unit, onLocationFix: (Location) -> Unit): Long {
        val now = SystemClock.elapsedRealtimeNanos()
        activeCallback = onLocationFix
        onLocationUnavailable = onUnavailable
        if (!hasLocationPermission()) {
            stopUpdates()
            return now
        }
        if (cameraMode && activeListener != null) {
            return cameraOpenedAtNanos ?: now
        }
        cameraMode = true
        cameraOpenedAtNanos = now
        val listener = activeListener ?: LocationListener { location ->
            if (hasLocationPermission() && isLocationEnabled()) activeCallback?.invoke(location)
        }.also { activeListener = it }
        runCatching { locationManager.removeUpdates(listener) }
        registerActiveProviders(listener)
        registerProviderReceiver()
        return now
    }

    fun stopCameraUpdates() {
        if (!cameraMode) return
        cameraMode = false
        cameraOpenedAtNanos = null
        val listener = activeListener ?: return
        runCatching { locationManager.removeUpdates(listener) }
        if (hasLocationPermission() && isLocationEnabled()) {
            registerActiveProviders(listener)
        }
    }

    fun stopUpdates() {
        activeListener?.let { listener ->
            runCatching { locationManager.removeUpdates(listener) }
        }
        activeListener = null
        activeCallback = null
        onLocationUnavailable = null
        cameraMode = false
        cameraOpenedAtNanos = null
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(providerChangeReceiver) }
            receiverRegistered = false
        }
    }

    private fun registerActiveProviders(listener: LocationListener) {
        if (cameraMode) {
            registerProviders(listener, CAMERA_UPDATE_INTERVAL_MS, CAMERA_UPDATE_MIN_DISTANCE_M)
        } else {
            registerProviders(listener)
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerProviders(
        listener: LocationListener,
        intervalMs: Long = UPDATE_INTERVAL_MS,
        minDistanceM: Float = UPDATE_MIN_DISTANCE_M
    ) {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )
        providers.forEach { provider ->
            runCatching {
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.requestLocationUpdates(
                        provider,
                        intervalMs,
                        minDistanceM,
                        listener,
                        Looper.getMainLooper()
                    )
                }
            }
        }
    }

    private fun registerProviderReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(LocationManager.MODE_CHANGED_ACTION)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                providerChangeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    @SuppressLint("MissingPermission")
    private fun bestLastKnownLocation(): Location? {
        if (!hasLocationPermission()) return null
        val nowNanos = SystemClock.elapsedRealtimeNanos()
        return listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        ).mapNotNull { provider ->
            runCatching {
                if (!locationManager.isProviderEnabled(provider)) return@runCatching null
                locationManager.getLastKnownLocation(provider)
            }.getOrNull()
        }.filter { location ->
            val ageNanos = nowNanos - location.elapsedRealtimeNanos
            location.elapsedRealtimeNanos > 0L &&
                ageNanos in 0..(MAX_CACHED_AGE_MS * 1_000_000L)
        }.maxByOrNull { it.elapsedRealtimeNanos }
    }

    /**
     * Force a real fresh fix: ignores cached last-known locations and accepts only
     * a location newer than the moment the request started. Returns null on timeout,
     * missing permission, or disabled location.
     */
    @SuppressLint("MissingPermission")
    suspend fun requestFreshLocation(): Location? {
        if (!hasLocationPermission() || !isLocationEnabled()) return null
        var listener: LocationListener? = null
        var receiver: BroadcastReceiver? = null
        try {
            return withTimeoutOrNull(FRESH_FIX_TIMEOUT_MS) {
                withContext(Dispatchers.Main.immediate) {
                    suspendCancellableCoroutine { cont ->
                        val startNanos = SystemClock.elapsedRealtimeNanos()
                        var finished = false

                        fun finish(result: Location?) {
                            if (finished) return
                            finished = true
                            if (cont.isActive) cont.resume(result)
                        }

                        val locationListener = LocationListener { location ->
                            if (!finished && location.elapsedRealtimeNanos > startNanos) {
                                finish(location)
                            }
                        }
                        val providerReceiver = object : BroadcastReceiver() {
                            override fun onReceive(ctx: Context?, intent: Intent?) {
                                if (finished) return
                                if (!hasLocationPermission() || !isLocationEnabled()) {
                                    finish(null)
                                    return
                                }
                                runCatching { locationManager.removeUpdates(locationListener) }
                                registerProviders(
                                    locationListener,
                                    FAST_UPDATE_INTERVAL_MS,
                                    FAST_UPDATE_MIN_DISTANCE_M
                                )
                            }
                        }
                        listener = locationListener
                        receiver = providerReceiver
                        val filter = IntentFilter().apply {
                            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
                            addAction(LocationManager.MODE_CHANGED_ACTION)
                        }
                        val registered = runCatching {
                            ContextCompat.registerReceiver(
                                context,
                                providerReceiver,
                                filter,
                                ContextCompat.RECEIVER_NOT_EXPORTED
                            )
                            true
                        }.getOrDefault(false)
                        if (!registered) {
                            finish(null)
                        } else {
                            registerProviders(
                                locationListener,
                                FAST_UPDATE_INTERVAL_MS,
                                FAST_UPDATE_MIN_DISTANCE_M
                            )
                        }
                    }
                }
            }
        } finally {
            val registeredListener = listener
            val registeredReceiver = receiver
            if (registeredListener != null || registeredReceiver != null) {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    registeredListener?.let { runCatching { locationManager.removeUpdates(it) } }
                    registeredReceiver?.let { runCatching { context.unregisterReceiver(it) } }
                }
            }
        }
    }

    private fun createGeocoder(): Geocoder = Geocoder(
        context,
        Locale.Builder().setLanguage("id").setRegion("ID").build()
    )

    suspend fun reverseGeocode(lat: Double, lng: Double): Pair<String, String>? =
        reverseGeocodeCandidates(lat, lng, 1).firstOrNull()?.let(::formatTwoLineAddress)
            ?.takeIf { it.first.isNotBlank() || it.second.isNotBlank() }

    suspend fun nearbyAddresses(location: Location): List<Address> =
        reverseGeocodeCandidates(location.latitude, location.longitude, MAX_GEOCODE_RESULTS)

    private suspend fun reverseGeocodeCandidates(lat: Double, lng: Double, limit: Int): List<Address> =
        withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            if (!Geocoder.isPresent()) return@withTimeoutOrNull emptyList()
            runCatching {
                val geocoder = createGeocoder()
                val addresses: List<Address>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<List<Address>?> { cont ->
                        val listener = object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses)
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                        geocoder.getFromLocation(lat, lng, limit, listener)
                    }
                } else {
                    runInterruptible(Dispatchers.IO) {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(lat, lng, limit)
                    }
                }
                addresses.orEmpty()
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                emptyList()
            }
        }.orEmpty()

    suspend fun searchAddresses(query: String, near: Location?): List<Address> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || !Geocoder.isPresent()) return emptyList()
        val bounds = boundsAround(near)
        return withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            runCatching {
                val geocoder = createGeocoder()
                val addresses: List<Address>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<List<Address>?> { cont ->
                        val listener = object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) {
                                    cont.resume(addresses.take(MAX_GEOCODE_RESULTS))
                                }
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        }
                        if (bounds != null) {
                            geocoder.getFromLocationName(
                                trimmed,
                                MAX_GEOCODE_RESULTS,
                                bounds.lowerLat,
                                bounds.lowerLng,
                                bounds.upperLat,
                                bounds.upperLng,
                                listener
                            )
                        } else {
                            geocoder.getFromLocationName(
                                trimmed,
                                MAX_GEOCODE_RESULTS,
                                listener
                            )
                        }
                    }
                } else {
                    runInterruptible(Dispatchers.IO) {
                        @Suppress("DEPRECATION")
                        if (bounds != null) {
                            geocoder.getFromLocationName(
                                trimmed,
                                MAX_GEOCODE_RESULTS,
                                bounds.lowerLat,
                                bounds.lowerLng,
                                bounds.upperLat,
                                bounds.upperLng
                            )
                        } else {
                            geocoder.getFromLocationName(trimmed, MAX_GEOCODE_RESULTS)
                        }
                    }
                }
                addresses?.take(MAX_GEOCODE_RESULTS).orEmpty()
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                emptyList()
            }
        }.orEmpty()
    }

    private data class SearchBounds(
        val lowerLat: Double,
        val lowerLng: Double,
        val upperLat: Double,
        val upperLng: Double
    )

    private fun boundsAround(near: Location?): SearchBounds? {
        if (near == null) return null
        val lat = near.latitude
        val lng = near.longitude
        if (!lat.isFinite() || !lng.isFinite() || abs(lat) > 90.0 || abs(lng) > 180.0) {
            return null
        }
        val latDelta = SEARCH_RADIUS_METERS / 111_320.0
        val lngDelta = latDelta / cos(Math.toRadians(lat)).coerceAtLeast(1e-6)
        val lowerLat = (lat - latDelta).coerceAtLeast(-90.0)
        val upperLat = (lat + latDelta).coerceAtMost(90.0)
        val lowerLng = (lng - lngDelta).coerceAtLeast(-180.0)
        val upperLng = (lng + lngDelta).coerceAtMost(180.0)
        if (lowerLat >= upperLat || lowerLng >= upperLng) return null
        return SearchBounds(lowerLat, lowerLng, upperLat, upperLng)
    }

    fun formatTwoLineAddress(address: Address): Pair<String, String> {
        val full = address.getAddressLine(0)?.trim().orEmpty()
        if (full.isNotBlank()) {
            val parts = full.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 4) {
                val splitIdx = (parts.size + 1) / 2
                val line1 = parts.take(splitIdx).joinToString(", ") + ","
                val line2 = parts.drop(splitIdx).joinToString(", ")
                return line1 to line2
            }
        }
        val line1Parts = listOfNotNull(
            address.thoroughfare,
            address.subLocality,
            address.locality
        ).filter { it.isNotBlank() }
        val line2Parts = listOfNotNull(
            address.subAdminArea,
            address.adminArea,
            address.postalCode
        ).filter { it.isNotBlank() }

        return line1Parts.joinToString(", ").ifBlank { full } to line2Parts.joinToString(", ")
    }

    private companion object {
        const val MAX_CACHED_AGE_MS = 2 * 60 * 1000L
        const val UPDATE_INTERVAL_MS = 10_000L
        const val UPDATE_MIN_DISTANCE_M = 15f
        const val CAMERA_UPDATE_INTERVAL_MS = 1_000L
        const val CAMERA_UPDATE_MIN_DISTANCE_M = 0f
        const val FAST_UPDATE_INTERVAL_MS = 0L
        const val FAST_UPDATE_MIN_DISTANCE_M = 0f
        const val FRESH_FIX_TIMEOUT_MS = 20_000L
        const val GEOCODE_TIMEOUT_MS = 3_000L
        const val MAX_GEOCODE_RESULTS = 8
        const val SEARCH_RADIUS_METERS = 10_000.0
    }
}
