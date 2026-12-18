package com.nestroy.student_transport_tracking.data

data class Parent(val id: String = "", val name: String = "", val email: String = "")

data class Student(
    val id: String = "", val name: String = "", val parentId: String = "", val parentName: String = "",
    val vanId: String = "",
    val pickupLat: Double = 0.0, val pickupLng: Double = 0.0,
    val dropoffLat: Double = 0.0, val dropoffLng: Double = 0.0
)

data class Stop(
    val studentId: String = "", val name: String = "", val parentId: String = "",
    val pickupLat: Double = 0.0, val pickupLng: Double = 0.0,
    val dropoffLat: Double = 0.0, val dropoffLng: Double = 0.0
)

data class TripEvent(val id: String = "", val type: String = "", val message: String = "", val timeMillis: Long = 0L)