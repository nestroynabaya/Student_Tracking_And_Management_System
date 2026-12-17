package com.nestroy.student_transport_tracking.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class Van(
    val id: String = "",
    val plateNumber: String = "",
    val capacity: Int = 0,
    val driverId: String = "",
    val driverName: String = ""
)

class VanRepository(db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    private val col = db.collection("vans")

    fun vans(): Flow<List<Van>> = callbackFlow {
        val reg = col.orderBy("plateNumber").addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents?.map { d ->
                Van(
                    d.id,
                    d.getString("plateNumber") ?: "",
                    (d.getLong("capacity") ?: 0L).toInt(),
                    d.getString("driverId") ?: "",
                    d.getString("driverName") ?: ""
                )
            } ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    suspend fun addVan(plate: String, capacity: Int) {
        col.add(
            mapOf(
                "plateNumber" to plate.uppercase(),
                "capacity" to capacity,
                "driverId" to "",
                "driverName" to ""
            )
        ).await()
    }

    suspend fun assignDriver(vanId: String, driverId: String, driverName: String) {
        col.document(vanId).update(
            mapOf("driverId" to driverId, "driverName" to driverName)
        ).await()
    }

    suspend fun deleteVan(id: String) { col.document(id).delete().await() }
}