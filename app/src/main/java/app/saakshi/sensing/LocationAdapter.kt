package app.saakshi.sensing

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

data class LocationSample(
    val timestampMs: Long,
    val lat: Double,
    val lon: Double,
    val speedMps: Double,
)

/**
 * Provides 1 Hz location and speed updates using FusedLocationProviderClient when Play Services
 * is available, falling back cleanly to platform LocationManager.
 */
class LocationAdapter(
    private val context: Context,
    private val onLocation: (LocationSample) -> Unit,
) {
    private var fusedClient: FusedLocationProviderClient? = null
    private var fusedCallback: LocationCallback? = null
    private var locationManager: LocationManager? = null
    private var platformListener: LocationListener? = null
    private var started = false

    @SuppressLint("MissingPermission")
    fun start() {
        if (started) return
        started = true

        val playAvailable = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) ==
                ConnectionResult.SUCCESS
        }.getOrDefault(false)

        if (playAvailable) {
            val ok = runCatching { startFused() }.isSuccess
            if (ok) return
        }
        runCatching { startPlatformLocationManager() }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching {
            fusedCallback?.let { cb -> fusedClient?.removeLocationUpdates(cb) }
        }
        runCatching {
            platformListener?.let { listener -> locationManager?.removeUpdates(listener) }
        }
        fusedCallback = null
        platformListener = null
    }

    @SuppressLint("MissingPermission")
    private fun startFused() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(500L)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                emitLocation(loc)
            }
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        fusedClient = client
        fusedCallback = callback
    }

    @SuppressLint("MissingPermission")
    private fun startPlatformLocationManager() {
        val manager = context.getSystemService(LocationManager::class.java) ?: return
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                emitLocation(location)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                1_000L,
                0f,
                listener,
                Looper.getMainLooper(),
            )
        } else if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            manager.requestLocationUpdates(
                LocationManager.NETWORK_PROVIDER,
                1_000L,
                0f,
                listener,
                Looper.getMainLooper(),
            )
        }
        locationManager = manager
        platformListener = listener
    }

    private fun emitLocation(location: Location) {
        onLocation(
            LocationSample(
                timestampMs = if (location.time > 0L) location.time else System.currentTimeMillis(),
                lat = location.latitude,
                lon = location.longitude,
                speedMps = if (location.hasSpeed()) location.speed.toDouble() else 0.0,
            ),
        )
    }
}
