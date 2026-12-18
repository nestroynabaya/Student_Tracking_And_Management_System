package com.nestroy.student_transport_tracking.data

import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

fun DocumentSnapshot.toStudent() = Student(
    id, getString("name") ?: "", getString("parentId") ?: "", getString("parentName") ?: "",
    getString("vanId") ?: "",
    getDouble("pickupLat") ?: 0.0, getDouble("pickupLng") ?: 0.0,
    getDouble("dropoffLat") ?: 0.0, getDouble("dropoffLng") ?: 0.0
)

class StudentRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rtdb: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val col = db.collection("students")

    fun allStudents(): Flow<List<Student>> = callbackFlow {
        val reg = col.addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents?.map { it.toStudent() }?.sortedBy { it.name } ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    fun studentsOfParent(parentId: String): Flow<List<Student>> = callbackFlow {
        val reg = col.whereEqualTo("parentId", parentId).addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents?.map { it.toStudent() }?.sortedBy { it.name } ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    suspend fun addStudent(s: Student) {
        col.add(mapOf(
            "name" to s.name, "parentId" to s.parentId, "parentName" to s.parentName, "vanId" to s.vanId,
            "pickupLat" to s.pickupLat, "pickupLng" to s.pickupLng,
            "dropoffLat" to s.dropoffLat, "dropoffLng" to s.dropoffLng
        )).await()
        db.collection("vanParents").document("${s.vanId}_${s.parentId}")
            .set(mapOf("vanId" to s.vanId, "parentId" to s.parentId)).await()
        rtdb.getReference("vanParents/${s.vanId}/${s.parentId}").setValue(true).await()
    }

    suspend fun deleteStudent(s: Student) {
        col.document(s.id).delete().await()
        val left = col.whereEqualTo("parentId", s.parentId).whereEqualTo("vanId", s.vanId).get().await()
        if (left.isEmpty) {
            db.collection("vanParents").document("${s.vanId}_${s.parentId}").delete().await()
            rtdb.getReference("vanParents/${s.vanId}/${s.parentId}").removeValue().await()
        }
    }
}