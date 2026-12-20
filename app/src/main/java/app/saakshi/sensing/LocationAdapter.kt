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

import app.saakshi.core.RideFix

/**
 * Provides 1 Hz location and speed updates using FusedLocationProviderClient when Play Services
 * is available, falling back cleanly to platform LocationManager.
 */
class LocationAdapter(
    private val context: Context,
    private val onLocation: (RideFix) -> Unit,
) {
    private var fusedClient: FusedLocationProviderClient? = null
    private var fusedCallback: LocationCallback? = null
    private var locationManager: LocationManager? = null
    private var platformListener: LocationListener? = null
    private var started = false

    @SuppressLint("MissingPermission")
    fun start(onUnavailable: () -> Unit = {}) {
        if (started) return
        started = true

        fun tryPlatform() {
            if (!started || platformListener != null) return
            if (!runCatching { startPlatformLocationManager() }.getOrDefault(false)) {
                stop()
                onUnavailable()
            }
        }

        val playAvailable = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) ==
                ConnectionResult.SUCCESS
        }.getOrDefault(false)

        if (playAvailable) {
            val ok = runCatching { startFused(::tryPlatform) }.isSuccess
            if (ok) return
        }
        tryPlatform()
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
    private fun startFused(onFailure: () -> Unit) {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(500L)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                if (fusedCallback !== this) return
                val loc = result.lastLocation ?: return
                emitLocation(loc)
            }
        }
        fusedClient = client
        fusedCallback = callback
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            .addOnCompleteListener { task ->
                if (!task.isSuccessful && fusedCallback === callback) onFailure()
            }
    }

    @SuppressLint("MissingPermission")
    private fun startPlatformLocationManager(): Boolean {
        val manager = context.getSystemService(LocationManager::class.java) ?: return false
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (platformListener === this) emitLocation(location)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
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
        } else return false
        locationManager = manager
        platformListener = listener
        return true
    }

    private fun emitLocation(location: Location) {
        if (!started) return
        onLocation(
            RideFix(
                elapsedMs = location.elapsedRealtimeNanos / 1_000_000L,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                speedAccuracyMps = if (location.hasSpeedAccuracy()) location.speedAccuracyMetersPerSecond else null,
                lat = location.latitude,
                lon = location.longitude,
                speedMps = if (location.hasSpeed()) location.speed.toDouble() else null,
            ),
        )
    }
}
