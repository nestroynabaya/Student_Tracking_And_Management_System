package com.nestroy.student_transport_tracking.services

import android.location.Location
import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

object TripRepository {
    const val NEAR_METERS = 500f      // "about to arrive"
    const val ARRIVED_METERS = 50f    // "arrived"
    private val db get() = FirebaseFirestore.getInstance()

    private fun send(type: String, message: String, parentId: String, studentName: String = "") {
        val s = TripSession
        db.collection("tripEvents").add(mapOf(
            "tripId" to s.tripId, "vanId" to s.vanId, "driverId" to s.driverId,
            "parentId" to parentId, "studentName" to studentName,
            "type" to type, "message" to message, "time" to FieldValue.serverTimestamp()
        )).addOnFailureListener { Log.e("TripRepository", "event failed", it) }
    }

    fun notifyAll(type: String, message: String) {
        TripSession.stops.filter { it.status != "absent" }.map { it.parentId }.distinct()
            .forEach { send(type, message, it) }
    }

    fun notifyWaiting(type: String, message: String) {
        TripSession.stops.filter { it.status == "waiting" }.map { it.parentId }.distinct()
            .forEach { send(type, message, it) }
    }

    suspend fun start() {
        val s = TripSession
        TripLogger.reset()
        val ref = db.collection("trips").add(mapOf(
            "vanId" to s.vanId, "driverId" to s.driverId, "type" to s.type, "status" to "started",
            "date" to LocalDate.now().toString(), "startTime" to FieldValue.serverTimestamp()
        )).await()
        s.tripId = ref.id
        s.active = true
        notifyAll("started", "The van has started moving")
    }

    fun end() {
        val id = TripSession.tripId
        if (id.isNotEmpty()) {
            TripLogger.flush()
            val stops = TripSession.stops.map {
                mapOf("studentId" to it.studentId, "name" to it.name, "status" to it.status,
                    "arrivedAt" to it.arrivedAt, "confirmedAt" to it.confirmedAt)
            }
            db.collection("trips").document(id).update(mapOf(
                "status" to "ended", "endTime" to FieldValue.serverTimestamp(), "stops" to stops))
        }
        TripSession.reset()
    }

    fun confirm(stop: StopItem) {
        stop.status = "done"
        stop.confirmedAt = System.currentTimeMillis()
        val morning = TripSession.type == "morning"
        send(if (morning) "picked_up" else "dropped_off",
            if (morning) "${stop.name} has been picked up" else "${stop.name} has been dropped off",
            stop.parentId, stop.name)
    }

    fun skip(stop: StopItem) { stop.status = "skipped" }

    // Called by LocationService on every GPS update during a trip.
    fun onLocation(lat: Double, lng: Double, speed: Float) {
        val stop = TripSession.nextStop() ?: return
        val result = FloatArray(1)
        Location.distanceBetween(lat, lng, stop.lat, stop.lng, result)
        val d = result[0]
        TripSession.nextDistance = d
        TripLogger.add(lat, lng, speed, TripSession.stops.indexOf(stop), d,
            TripSession.stops.count { it.status == "waiting" })
        val place = if (TripSession.type == "morning") "pickup point" else "drop-off point"
        if (d <= NEAR_METERS && !stop.nearSent) {
            stop.nearSent = true
            send("about_to_arrive", "The van is about to reach ${stop.name}'s $place", stop.parentId, stop.name)
        }
        if (d <= ARRIVED_METERS && !stop.arrivedSent) {
            stop.arrivedSent = true
            stop.arrivedAt = System.currentTimeMillis()
            send("arrived", "The van has arrived at ${stop.name}'s $place", stop.parentId, stop.name)
        }
    }
}