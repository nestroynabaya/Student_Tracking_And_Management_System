package com.nestroy.student_transport_tracking.services

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import android.os.Build

class LocationService : Service() {

    companion object {
        const val EXTRA_VAN_ID = "van_id"
        private const val CHANNEL_ID = "trip_tracking"
    }

    private lateinit var client: FusedLocationProviderClient
    private var callback: LocationCallback? = null
    private var vanId: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        client = LocationServices.getFusedLocationProviderClient(this)
        val channel = NotificationChannel(CHANNEL_ID, "Trip tracking", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must go foreground immediately, otherwise Android kills the app.
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Trip in progress")
            .setContentText("Sharing this van's location with parents")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(1, notification)
        }
        val id = intent?.getStringExtra(EXTRA_VAN_ID)
        if (id == null) { stopSelf(); return START_NOT_STICKY }
        startTracking(id)
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startTracking(id: String) {
        stopTracking()
        vanId = id
        val ref = FirebaseDatabase.getInstance().getReference("liveLocation/$id")
        ref.child("active").setValue(true)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
            .setMinUpdateIntervalMillis(3000L)
            .build()
        callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                if (TripSession.active) TripRepository.onLocation(loc.latitude, loc.longitude, loc.speed)
                ref.updateChildren(
                    mapOf(
                        "lat" to loc.latitude,
                        "lng" to loc.longitude,
                        "speed" to loc.speed,
                        "accuracy" to loc.accuracy,
                        "timestamp" to ServerValue.TIMESTAMP,
                        "active" to true
                    )
                )
            }
        }
        client.requestLocationUpdates(request, callback!!, Looper.getMainLooper())
    }

    private fun stopTracking() {
        callback?.let { client.removeLocationUpdates(it) }
        callback = null
        vanId?.let {
            FirebaseDatabase.getInstance().getReference("liveLocation/$it/active").setValue(false)
        }
        vanId = null
    }

    override fun onDestroy() {
        stopTracking()
        super.onDestroy()
    }
}