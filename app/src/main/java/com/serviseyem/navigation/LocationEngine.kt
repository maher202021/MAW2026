package com.serviseyem.navigation

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.location.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 🛰️ LocationEngine
 * محرك تحديد موقع مزدوج للملاحة:
 * - يعمل بالتوازي عبر FusedLocationProvider و LocationManager (GPS_PROVIDER + NETWORK_PROVIDER)
 * - فلتر كالمان لتنعيم المسار وحساب السرعة واتجاه البوصلة
 * - تغذية مبدئية (seedInitialLocation) لتجنب الانتظار البارد عند بدء الملاحة
 */
class LocationEngine(private val context: Context) : SensorEventListener {

    data class LocationFix(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float,
        val speedKmh: Float,
        val bearingDegrees: Float,
        val timestamp: Long,
        val isDeadReckoning: Boolean = false,
        val isGpsWeak: Boolean = false
    )

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context.applicationContext)
    private val locationManager: LocationManager? =
        context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val engineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _locationFlow = MutableStateFlow(
        LocationFix(
            latitude = 0.0,
            longitude = 0.0,
            accuracyMeters = Float.MAX_VALUE,
            speedKmh = 0f,
            bearingDegrees = 0f,
            timestamp = 0L,
            isDeadReckoning = false,
            isGpsWeak = true
        )
    )
    val locationFlow: StateFlow<LocationFix> = _locationFlow.asStateFlow()

    private val _compassHeadingFlow = MutableStateFlow(0f)
    val compassHeadingFlow: StateFlow<Float> = _compassHeadingFlow.asStateFlow()

    private val _isGpsLostFlow = MutableStateFlow(false)
    val isGpsLostFlow: StateFlow<Boolean> = _isGpsLostFlow.asStateFlow()

    private val maxAcceptableAccuracy = 2500f
    private val weakAccuracyThreshold = 100f
    private val maxSpeedMetersPerSec = 70f
    private val speedDeadbandKmh = 1.5f

    private var kalmanLat = 0.0
    private var kalmanLon = 0.0
    private var kalmanVarianceLat = -1.0
    private var kalmanVarianceLon = -1.0
    private val kalmanQ = 3.0

    private var lastRawLocation: Location? = null
    private var lastFixElapsedTimeNanos: Long = 0L
    private var trackingStartElapsedNanos: Long = 0L
    private var isTracking = false

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var declination = 0f

    private var deadReckoningJob: Job? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            processNewLocation(location)
        }
    }

    private val nativeLocationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            processNewLocation(location)
        }

        @Deprecated("Deprecated in API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun seedInitialLocation(lat: Double, lon: Double, accuracyMeters: Float = 28f) {
        if (lat == 0.0 && lon == 0.0) return
        if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return
        if (lastRawLocation != null) return
        val seed = Location("seed").apply {
            latitude = lat
            longitude = lon
            accuracy = if (accuracyMeters.isFinite() && accuracyMeters > 0f) accuracyMeters else 28f
            time = System.currentTimeMillis()
        }
        processNewLocation(seed)
    }

    @SuppressLint("MissingPermission")
    fun startNavigationTracking() {
        if (isTracking) return
        if (!com.serviseyem.utils.LocationCapture.hasLocationPermission(context)) {
            _isGpsLostFlow.value = true
            return
        }
        isTracking = true
        trackingStartElapsedNanos = SystemClock.elapsedRealtimeNanos()
        _isGpsLostFlow.value = false

        registerSensors()

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(800L)
            .setMaxUpdateDelayMillis(1500L)
            .setMinUpdateDistanceMeters(0f)
            .build()

        try {
            fusedClient.lastLocation.addOnSuccessListener { cached ->
                if (cached != null && lastRawLocation == null) {
                    processNewLocation(cached)
                }
            }
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            registerNativeProviders(minTimeMs = 1000L)

            if (lastRawLocation == null) {
                val gpsCached = runCatching { locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
                val netCached = runCatching { locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
                val passiveCached = runCatching { locationManager?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) }.getOrNull()
                listOfNotNull(gpsCached, netCached, passiveCached).maxByOrNull { it.time }?.let { processNewLocation(it) }
            }

            if (lastRawLocation == null) {
                engineScope.launch {
                    val fresh = com.serviseyem.utils.LocationCapture.fresh(context, 8_000L, maxAcceptableAccuracy)
                    if (fresh != null && lastRawLocation == null) {
                        processNewLocation(fresh)
                    }
                }
            }
            startGpsWatchdog()
        } catch (_: SecurityException) {
            isTracking = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startIdleTracking() {
        stopTracking()
        if (!com.serviseyem.utils.LocationCapture.hasLocationPermission(context)) return
        isTracking = true
        trackingStartElapsedNanos = SystemClock.elapsedRealtimeNanos()

        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 10000L)
            .setMinUpdateIntervalMillis(5000L)
            .build()

        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            registerNativeProviders(minTimeMs = 8000L)
            if (lastRawLocation == null) {
                engineScope.launch {
                    val fresh = com.serviseyem.utils.LocationCapture.fresh(context, 8_000L, maxAcceptableAccuracy)
                    if (fresh != null && lastRawLocation == null) {
                        processNewLocation(fresh)
                    }
                }
            }
        } catch (_: SecurityException) {
            isTracking = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerNativeProviders(minTimeMs: Long) {
        val lm = locationManager ?: return
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, minTimeMs, 0f, nativeLocationListener, Looper.getMainLooper())
            }
        } catch (_: Exception) {}
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, minTimeMs, 0f, nativeLocationListener, Looper.getMainLooper())
            }
        } catch (_: Exception) {}
    }

    fun stopTracking() {
        if (!isTracking) return
        isTracking = false
        deadReckoningJob?.cancel()
        try {
            fusedClient.removeLocationUpdates(locationCallback)
        } catch (_: Exception) {}
        try {
            locationManager?.removeUpdates(nativeLocationListener)
        } catch (_: Exception) {}
        unregisterSensors()
    }

    fun destroy() {
        stopTracking()
        engineScope.cancel()
    }

    private fun processNewLocation(raw: Location) {
        if (raw.latitude == 0.0 && raw.longitude == 0.0) return
        if (raw.latitude.isNaN() || raw.longitude.isNaN()) return
        if (raw.latitude !in -90.0..90.0 || raw.longitude !in -180.0..180.0) return

        val effectiveAccuracy = if (!raw.hasAccuracy() || raw.accuracy <= 0f) 24f else raw.accuracy
        if (effectiveAccuracy > maxAcceptableAccuracy) return

        val nowElapsed = SystemClock.elapsedRealtimeNanos()
        val prev = lastRawLocation
        if (prev != null && prev.provider != "seed" && lastFixElapsedTimeNanos > 0) {
            val dtSeconds = (nowElapsed - lastFixElapsedTimeNanos) / 1_000_000_000.0
            if (dtSeconds > 0.05) {
                val distanceM = HaversinePrecisionNavigator.distanceMeters(
                    prev.latitude, prev.longitude,
                    raw.latitude, raw.longitude
                )
                val calculatedSpeed = distanceM / dtSeconds
                if (calculatedSpeed > maxSpeedMetersPerSec && distanceM > 250.0) {
                    return
                }
            }
        }

        lastRawLocation = raw
        lastFixElapsedTimeNanos = nowElapsed
        _isGpsLostFlow.value = false

        val geoField = GeomagneticField(
            raw.latitude.toFloat(),
            raw.longitude.toFloat(),
            raw.altitude.toFloat(),
            if (raw.time > 0L) raw.time else System.currentTimeMillis()
        )
        declination = geoField.declination

        smoothCoordinates(raw.latitude, raw.longitude, effectiveAccuracy)

        val rawSpeedKmh = if (raw.hasSpeed()) raw.speed * 3.6f else 0f
        val filteredSpeedKmh = if (rawSpeedKmh < speedDeadbandKmh) 0f else rawSpeedKmh

        val heading = if (raw.hasSpeed() && raw.speed > 2.0f && raw.hasBearing()) {
            raw.bearing
        } else {
            _compassHeadingFlow.value
        }

        _locationFlow.value = LocationFix(
            latitude = kalmanLat,
            longitude = kalmanLon,
            accuracyMeters = effectiveAccuracy,
            speedKmh = filteredSpeedKmh,
            bearingDegrees = heading,
            timestamp = if (raw.time > 0L) raw.time else System.currentTimeMillis(),
            isDeadReckoning = false,
            isGpsWeak = effectiveAccuracy > weakAccuracyThreshold
        )
    }

    private fun smoothCoordinates(lat: Double, lon: Double, accuracy: Float) {
        val variance = (accuracy * accuracy).toDouble().coerceAtLeast(9.0)
        if (kalmanVarianceLat < 0.0 || kalmanVarianceLon < 0.0) {
            kalmanLat = lat
            kalmanLon = lon
            kalmanVarianceLat = variance
            kalmanVarianceLon = variance
        } else {
            kalmanVarianceLat += kalmanQ * kalmanQ
            val kLat = kalmanVarianceLat / (kalmanVarianceLat + variance)
            kalmanLat += kLat * (lat - kalmanLat)
            kalmanVarianceLat = (1.0 - kLat) * kalmanVarianceLat

            kalmanVarianceLon += kalmanQ * kalmanQ
            val kLon = kalmanVarianceLon / (kalmanVarianceLon + variance)
            kalmanLon += kLon * (lon - kalmanLon)
            kalmanVarianceLon = (1.0 - kLon) * kalmanVarianceLon
        }
    }

    private fun startGpsWatchdog() {
        deadReckoningJob?.cancel()
        deadReckoningJob = engineScope.launch {
            var deadReckoningSeconds = 0
            while (isActive && isTracking) {
                delay(1000L)
                val now = SystemClock.elapsedRealtimeNanos()
                if (lastFixElapsedTimeNanos == 0L) {
                    val waitingMs = (now - trackingStartElapsedNanos) / 1_000_000L
                    _isGpsLostFlow.value = waitingMs > 8000L
                    continue
                }
                val elapsedSinceFixMs = (now - lastFixElapsedTimeNanos) / 1_000_000L
                if (elapsedSinceFixMs > 6000L) {
                    _isGpsLostFlow.value = true
                    if (deadReckoningSeconds < 10) {
                        deadReckoningSeconds++
                        advanceDeadReckoning()
                    }
                } else {
                    deadReckoningSeconds = 0
                    _isGpsLostFlow.value = false
                }
            }
        }
    }

    private fun advanceDeadReckoning() {
        val current = _locationFlow.value
        if (current.speedKmh <= 0.5f) return

        val distanceMetersInOneSec = (current.speedKmh * 1000.0) / 3600.0
        val nextPoint = HaversinePrecisionNavigator.destinationPoint(
            current.latitude, current.longitude,
            current.bearingDegrees.toDouble(),
            distanceMetersInOneSec
        )

        kalmanLat = nextPoint.first
        kalmanLon = nextPoint.second

        _locationFlow.value = current.copy(
            latitude = nextPoint.first,
            longitude = nextPoint.second,
            isDeadReckoning = true,
            isGpsWeak = true,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun registerSensors() {
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        sensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    private fun unregisterSensors() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            var azimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
            azimuth = (azimuth + declination + 360f) % 360f
            _compassHeadingFlow.value = azimuth
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
