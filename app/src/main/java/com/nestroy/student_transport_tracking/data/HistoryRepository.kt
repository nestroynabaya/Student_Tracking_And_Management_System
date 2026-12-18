package com.nestroy.student_transport_tracking.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

data class StopOutcome(val name: String, val status: String, val arrivedAt: Long, val confirmedAt: Long)
data class TripRecord(
    val id: String, val vanId: String, val type: String, val status: String, val date: String,
    val startMillis: Long, val endMillis: Long, val stops: List<StopOutcome>
)
data class AbsenceRecord(val id: String, val studentName: String, val date: String, val reason: String)
data class EventRow(val type: String, val message: String, val timeMillis: Long)

class HistoryRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    suspend fun recentTrips(): List<TripRecord> {
        val snap = db.collection("trips").orderBy("startTime", Query.Direction.DESCENDING).limit(30).get().await()
        return snap.documents.map { d ->
            @Suppress("UNCHECKED_CAST")
            val raw = d.get("stops") as? List<Map<String, Any?>> ?: emptyList()
            TripRecord(
                d.id, d.getString("vanId") ?: "", d.getString("type") ?: "", d.getString("status") ?: "",
                d.getString("date") ?: "",
                d.getTimestamp("startTime")?.toDate()?.time ?: 0L,
                d.getTimestamp("endTime")?.toDate()?.time ?: 0L,
                raw.map { m ->
                    StopOutcome(
                        m["name"] as? String ?: "", m["status"] as? String ?: "",
                        (m["arrivedAt"] as? Number)?.toLong() ?: 0L,
                        (m["confirmedAt"] as? Number)?.toLong() ?: 0L
                    )
                }
            )
        }
    }

    // Every parent gets their own copy of an event, so show each message once.
    suspend fun events(tripId: String): List<EventRow> {
        val snap = db.collection("tripEvents").whereEqualTo("tripId", tripId).get().await()
        return snap.documents.map { d ->
            EventRow(d.getString("type") ?: "", d.getString("message") ?: "",
                d.getTimestamp("time")?.toDate()?.time ?: 0L)
        }.groupBy { it.type + "|" + it.message }
            .map { (_, v) -> v.minBy { it.timeMillis } }
            .sortedBy { it.timeMillis }
    }

    suspend fun recentAbsences(): List<AbsenceRecord> {
        val snap = db.collection("absences").orderBy("date", Query.Direction.DESCENDING).limit(50).get().await()
        return snap.documents.map { d ->
            AbsenceRecord(d.id, d.getString("studentName") ?: "", d.getString("date") ?: "",
                d.getString("reason") ?: "")
        }
    }
}