package com.nestroy.student_transport_tracking.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

enum class Role { PARENT, DRIVER, ADMIN }

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUid: String? get() = auth.currentUser?.uid

    suspend fun login(email: String, password: String): Role {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        return fetchRole(result.user!!.uid)
    }

    suspend fun registerParent(name: String, email: String, password: String): Role {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        db.collection("users").document(result.user!!.uid)
            .set(mapOf("name" to name, "email" to email, "role" to "parent")).await()
        return Role.PARENT
    }

    suspend fun fetchRole(uid: String): Role {
        val doc = db.collection("users").document(uid).get().await()
        return when (doc.getString("role")) {
            "parent" -> Role.PARENT
            "driver" -> Role.DRIVER
            "admin" -> Role.ADMIN
            else -> throw IllegalStateException("No role assigned to this account")
        }
    }

    fun logout() = auth.signOut()
}
