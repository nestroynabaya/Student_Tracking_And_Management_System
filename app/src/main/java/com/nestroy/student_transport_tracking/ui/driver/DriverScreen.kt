package com.nestroy.student_transport_tracking.ui.driver

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.nestroy.student_transport_tracking.data.RouteRepository
import com.nestroy.student_transport_tracking.data.Van
import com.nestroy.student_transport_tracking.services.LocationService
import com.nestroy.student_transport_tracking.services.StopItem
import com.nestroy.student_transport_tracking.services.TripRepository
import com.nestroy.student_transport_tracking.services.TripSession
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import com.nestroy.student_transport_tracking.ui.components.ThemeToggle

class DriverViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    private val routes = RouteRepository()

    var van by mutableStateOf<Van?>(null); private set
    var loading by mutableStateOf(true); private set
    var error by mutableStateOf<String?>(null); private set
    var info by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch {
            try {
                val snap = db.collection("vans").whereEqualTo("driverId", uid).limit(1).get().await()
                van = snap.documents.firstOrNull()?.let {
                    Van(it.id, it.getString("plateNumber") ?: "", (it.getLong("capacity") ?: 0L).toInt(),
                        uid, it.getString("driverName") ?: "")
                }
            } catch (e: Exception) { error = e.message }
            loading = false
        }
    }

    fun chooseTrip(type: String) {
        val v = van ?: return
        viewModelScope.launch {
            try {
                error = null; info = null
                val stops = routes.load(v.id, type)
                if (stops.isEmpty()) { error = "No route is set for this van. Ask the administrator."; return@launch }
                val absent = db.collection("absences")
                    .whereEqualTo("driverId", uid).whereEqualTo("date", LocalDate.now().toString())
                    .get().await().documents.mapNotNull { it.getString("studentId") }.toSet()
                val morning = type == "morning"
                TripSession.prepare(v.id, uid, type, stops.map { s ->
                    StopItem(s.studentId, s.name, s.parentId,
                        if (morning) s.pickupLat else s.dropoffLat,
                        if (morning) s.pickupLng else s.dropoffLng)
                }, absent)
            } catch (e: Exception) { error = e.message }
        }
    }

    fun getReady() {
        TripRepository.notifyAll("about_to_start", "The van is about to start moving")
        info = "Parents were told the van is about to start moving."
    }

    suspend fun startTrip(): Boolean =
        try { error = null; TripRepository.start(); true } catch (e: Exception) { error = e.message; false }

    fun alert(type: String, message: String) {
        TripRepository.notifyWaiting(type, message)
        info = "Alert sent to the waiting parents."
    }
}

@Composable
fun DriverScreen(onLogout: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    val vm: DriverViewModel = viewModel(key = "driver-$uid")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val van = vm.van
    val morning = TripSession.type == "morning"
    val next = TripSession.nextStop()

    fun begin() {
        val v = vm.van ?: return
        scope.launch {
            if (vm.startTrip()) {
                val intent = Intent(context, LocationService::class.java)
                    .putExtra(LocationService.EXTRA_VAN_ID, v.id)
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.ACCESS_FINE_LOCATION] == true) begin()
        else message = "Location permission is needed to share the van's position"
    }
    fun startWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) begin() else {
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
            launcher.launch(perms.toTypedArray())
        }
    }
    fun label(s: StopItem) = when (s.status) {
        "done" -> if (morning) "Picked up" else "Dropped off"
        "absent" -> "Absent today"
        "skipped" -> "Skipped"
        else -> "Waiting"
    }

    LazyColumn(Modifier.fillMaxSize().padding(24.dp)) {
        item {
            Text("Driver dashboard", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            when {
                vm.loading -> CircularProgressIndicator()
                van == null -> Text("No van is assigned to you yet. Ask the administrator.")
                else -> Text("Van: ${van.plateNumber}", style = MaterialTheme.typography.titleMedium)
            }
            (message ?: vm.error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            vm.info?.let { Text(it) }
            Spacer(Modifier.height(8.dp))
        }
        if (van != null && TripSession.stops.isEmpty()) {
            item {
                Button({ vm.chooseTrip("morning") }, Modifier.fillMaxWidth()) { Text("Morning trip (pickups)") }
                Spacer(Modifier.height(8.dp))
                Button({ vm.chooseTrip("afternoon") }, Modifier.fillMaxWidth()) { Text("Afternoon trip (drop-offs)") }
            }
        }
        if (TripSession.stops.isNotEmpty()) {
            item {
                Text(if (morning) "Morning trip" else "Afternoon trip", style = MaterialTheme.typography.titleLarge)
                if (!TripSession.active) {
                    Row {
                        OutlinedButton({ vm.getReady() }) { Text("Get ready") }
                        Spacer(Modifier.width(8.dp))
                        Button({ startWithPermission() }) { Text("Start trip") }
                    }
                    TextButton({ TripSession.reset() }) { Text("Choose another trip") }
                } else {
                    Row {
                        OutlinedButton({ vm.alert("delay", "The van is delayed. Please expect a late arrival.") }) { Text("Delay alert") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton({ vm.alert("emergency", "The driver reported an emergency. The school will contact you.") }) { Text("Emergency") }
                    }
                    Button({
                        context.stopService(Intent(context, LocationService::class.java))
                        TripRepository.end()
                    }) { Text("End trip") }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
            }
            itemsIndexed(TripSession.stops) { i, s ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text("${i + 1}. ${s.name}: ${label(s)}", style = MaterialTheme.typography.titleMedium)
                    if (TripSession.active && s === next) {
                        Row {
                            Button({ TripRepository.confirm(s) }) { Text(if (morning) "Picked up" else "Dropped off") }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton({ TripRepository.skip(s) }) { Text("Skip") }
                        }
                    }
                }
                HorizontalDivider()
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            ThemeToggle()
            OutlinedButton(onLogout, enabled = !TripSession.active) { Text("Log out") }
        }
    }
}