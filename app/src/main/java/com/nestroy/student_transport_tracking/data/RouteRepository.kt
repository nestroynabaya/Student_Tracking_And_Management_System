package com.nestroy.student_transport_tracking.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class RouteRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    suspend fun saveOrder(vanId: String, stops: List<Stop>) {
        write(vanId, "morning", stops)
        write(vanId, "afternoon", stops.reversed())
    }

    private suspend fun write(vanId: String, type: String, stops: List<Stop>) {
        db.collection("routes").document("${vanId}_$type").set(mapOf(
            "vanId" to vanId, "type" to type,
            "stops" to stops.map {
                mapOf("studentId" to it.studentId, "name" to it.name, "parentId" to it.parentId,
                    "pickupLat" to it.pickupLat, "pickupLng" to it.pickupLng,
                    "dropoffLat" to it.dropoffLat, "dropoffLng" to it.dropoffLng)
            }
        )).await()
    }

    suspend fun load(vanId: String, type: String): List<Stop> {
        val d = db.collection("routes").document("${vanId}_$type").get().await()
        if (!d.exists()) return emptyList()
        @Suppress("UNCHECKED_CAST")
        val raw = d.get("stops") as? List<Map<String, Any?>> ?: return emptyList()
        return raw.map { m ->
            Stop(
                m["studentId"] as? String ?: "", m["name"] as? String ?: "", m["parentId"] as? String ?: "",
                (m["pickupLat"] as? Number)?.toDouble() ?: 0.0, (m["pickupLng"] as? Number)?.toDouble() ?: 0.0,
                (m["dropoffLat"] as? Number)?.toDouble() ?: 0.0, (m["dropoffLng"] as? Number)?.toDouble() ?: 0.0
            )
        }
    }
}