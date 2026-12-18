package com.nestroy.student_transport_tracking.services

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore

object TripLogger {
    private const val CHUNK = 20
    private val buffer = mutableListOf<Map<String, Any>>()
    private var seq = 0

    fun reset() { buffer.clear(); seq = 0 }

    fun add(lat: Double, lng: Double, speed: Float, stopIndex: Int, distance: Float, remaining: Int) {
        buffer.add(mapOf(
            "t" to System.currentTimeMillis(),
            "lat" to lat, "lng" to lng,
            "speed" to speed.toDouble(),
            "stop" to stopIndex,            // index of the next stop
            "dist" to distance.toDouble(),  // metres to that stop
            "left" to remaining             // stops still waiting
        ))
        if (buffer.size >= CHUNK) flush()
    }

    fun flush() {
        val s = TripSession
        if (buffer.isEmpty() || s.tripId.isEmpty()) return
        val chunk = buffer.toList()
        buffer.clear()
        FirebaseFirestore.getInstance().collection("tripLogs").add(mapOf(
            "tripId" to s.tripId, "vanId" to s.vanId, "driverId" to s.driverId,
            "type" to s.type, "seq" to seq++, "points" to chunk
        )).addOnFailureListener { Log.e("TripLogger", "log write failed", it) }
    }
}