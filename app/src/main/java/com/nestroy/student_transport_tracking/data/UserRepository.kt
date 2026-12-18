package com.nestroy.student_transport_tracking.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class Driver(val id: String = "", val name: String = "", val email: String = "", val phone: String = "")

class UserRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    fun drivers(): Flow<List<Driver>> = callbackFlow {
        val reg = db.collection("users").whereEqualTo("role", "driver")
            .addSnapshotListener { snap, err ->
                if (err != null) { close(err); return@addSnapshotListener }
                trySend(snap?.documents?.map { d ->
                    Driver(d.id, d.getString("name") ?: "", d.getString("email") ?: "", d.getString("phone") ?: "")
                }?.sortedBy { it.name } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun parents(): Flow<List<Parent>> = callbackFlow {
        val reg = db.collection("users").whereEqualTo("role", "parent")
            .addSnapshotListener { snap, err ->
                if (err != null) { close(err); return@addSnapshotListener }
                trySend(snap?.documents?.map { d ->
                    Parent(d.id, d.getString("name") ?: "", d.getString("email") ?: "")
                }?.sortedBy { it.name } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }
}