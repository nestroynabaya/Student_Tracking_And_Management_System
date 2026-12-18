package com.nestroy.student_transport_tracking.ui.parent

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.nestroy.student_transport_tracking.data.*
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

class ParentViewModel(app: Application) : AndroidViewModel(app) {
    private val db = FirebaseFirestore.getInstance()
    private val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    private val vanRepo = VanRepository()
    private var registration: ListenerRegistration? = null
    private var firstLoad = true

    var children by mutableStateOf<List<Student>>(emptyList()); private set
    var events by mutableStateOf<List<TripEvent>>(emptyList()); private set
    var error by mutableStateOf<String?>(null); private set
    var message by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch {
            StudentRepository().studentsOfParent(uid).catch { error = it.message }.collect { children = it }
        }
        registration = db.collection("tripEvents").whereEqualTo("parentId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) { error = err.message; return@addSnapshotListener }
                if (snap == null) return@addSnapshotListener
                events = snap.documents.map { d ->
                    TripEvent(d.id, d.getString("type") ?: "", d.getString("message") ?: "",
                        d.getTimestamp("time")?.toDate()?.time ?: System.currentTimeMillis())
                }.sortedByDescending { it.timeMillis }
                if (!firstLoad) {
                    snap.documentChanges
                        .filter { it.type == DocumentChange.Type.ADDED && !it.document.metadata.hasPendingWrites() }
                        .forEach { notifyLocal(it.document.getString("message") ?: "") }
                }
                firstLoad = false
            }
    }

    override fun onCleared() { registration?.remove() }

    fun reportAbsence(child: Student, date: LocalDate, reason: String) {
        viewModelScope.launch {
            try {
                val van = vanRepo.getVan(child.vanId)
                db.collection("absences").add(mapOf(
                    "studentId" to child.id, "studentName" to child.name, "parentId" to uid,
                    "vanId" to child.vanId, "driverId" to (van?.driverId ?: ""),
                    "date" to date.toString(), "reason" to reason.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )).await()
                message = "Absence sent for ${child.name} on $date"
            } catch (e: Exception) { message = e.message }
        }
    }

    private fun notifyLocal(text: String) {
        val ctx = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("trip_alerts", "Trip alerts", NotificationManager.IMPORTANCE_HIGH))
        val n = NotificationCompat.Builder(ctx, "trip_alerts")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("School van").setContentText(text).setAutoCancel(true).build()
        nm.notify((System.currentTimeMillis() % 100000).toInt(), n)
    }
}