package com.nestroy.student_transport_tracking.services

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class StopItem(
    val studentId: String, val name: String, val parentId: String,
    val lat: Double, val lng: Double
) {
    var status by mutableStateOf("waiting")
    var nearSent = false
    var arrivedSent = false
    var arrivedAt = 0L      // when the van first got within 50 m
    var confirmedAt = 0L    // when the driver tapped Picked up or Dropped off
}

object TripSession {
    var active by mutableStateOf(false)
    var tripId: String = ""
    var vanId: String = ""
    var driverId: String = ""
    var type: String = "morning"
    var nextDistance by mutableStateOf(-1f)
    val stops = mutableStateListOf<StopItem>()

    fun nextStop(): StopItem? = stops.firstOrNull { it.status == "waiting" }

    fun prepare(vanId: String, driverId: String, type: String, items: List<StopItem>, absent: Set<String>) {
        reset()
        this.vanId = vanId; this.driverId = driverId; this.type = type
        items.forEach { if (it.studentId in absent) it.status = "absent" }
        stops.addAll(items)
    }

    fun reset() { active = false; tripId = ""; stops.clear(); nextDistance = -1f }
}