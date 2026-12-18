package com.nestroy.student_transport_tracking.data

import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class Van(
    val id: String = "", val plateNumber: String = "", val capacity: Int = 0,
    val driverId: String = "", val driverName: String = "", val driverPhone: String = ""
)

private fun DocumentSnapshot.toVan() = Van(
    id, getString("plateNumber") ?: "", (getLong("capacity") ?: 0L).toInt(),
    getString("driverId") ?: "", getString("driverName") ?: "", getString("driverPhone") ?: ""
)

class VanRepository(
    db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rtdb: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val col = db.collection("vans")

    fun vans(): Flow<List<Van>> = callbackFlow {
        val reg = col.orderBy("plateNumber").addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents?.map { it.toVan() } ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    suspend fun getVan(id: String): Van? {
        val d = col.document(id).get().await()
        return if (d.exists()) d.toVan() else null
    }

    suspend fun addVan(plate: String, capacity: Int) {
        col.add(mapOf("plateNumber" to plate.uppercase(), "capacity" to capacity,
            "driverId" to "", "driverName" to "", "driverPhone" to "")).await()
    }

    suspend fun assignDriver(vanId: String, driverId: String, driverName: String, driverPhone: String) {
        col.document(vanId).update(mapOf(
            "driverId" to driverId, "driverName" to driverName, "driverPhone" to driverPhone)).await()
        val ref = rtdb.getReference("vanDrivers/$vanId")
        if (driverId.isEmpty()) ref.removeValue().await() else ref.setValue(driverId).await()
    }

    suspend fun deleteVan(id: String) {
        col.document(id).delete().await()
        rtdb.getReference("vanDrivers/$id").removeValue().await()
    }
}