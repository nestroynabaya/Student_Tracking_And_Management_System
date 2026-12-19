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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.nestroy.student_transport_tracking.ui.components.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import com.nestroy.student_transport_tracking.ui.theme.StatusGreen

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
        try { error = null; info = null; TripRepository.start(); true } catch (e: Exception) { error = e.message; false }

    fun alert(type: String, message: String) {
        TripRepository.notifyWaiting(type, message)
        info = "Alert sent to the waiting parents."
    }
}

private fun distanceText(m: Float): String =
    if (m < 0) "Waiting for GPS..." else if (m >= 1000) "%.1f km away".format(m / 1000) else "%.0f m away".format(m)

@Composable
private fun StopRow(index: Int, stop: StopItem, morning: Boolean, highlight: Boolean) {
    val (label, kind) = when (stop.status) {
        "done" -> (if (morning) "Picked up" else "Dropped off") to ChipKind.SUCCESS
        "absent" -> "Absent today" to ChipKind.WARNING
        "skipped" -> "Skipped" to ChipKind.WARNING
        else -> (if (highlight) "Next" else "Waiting") to (if (highlight) ChipKind.INFO else ChipKind.NEUTRAL)
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${index + 1}", fontWeight = FontWeight.Bold, fontSize = 18.sp,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(32.dp))
        Text(stop.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        StatusChip(label, kind)
    }
    HorizontalDivider()
}

@Composable
private fun AlertButton(text: String, danger: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.height(52.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun DriverScreen(onLogout: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    val vm: DriverViewModel = viewModel(key = "driver-$uid")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }   // "delay", "emergency", "end"
    val van = vm.van
    val morning = TripSession.type == "morning"
    val next = TripSession.nextStop()
    val stops = TripSession.stops
    val counted = stops.count { it.status != "absent" }
    val handled = stops.count { it.status == "done" || it.status == "skipped" }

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
        else message = "Location permission is needed to share the van's position."
    }
    fun startWithPermission() {
        message = null
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) begin() else {
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
            launcher.launch(perms.toTypedArray())
        }
    }
    fun endTrip() {
        context.stopService(Intent(context, LocationService::class.java))
        TripRepository.end()
    }

    confirm?.let { kind ->
        val (title, body, action) = when (kind) {
            "delay" -> Triple("Send a delay alert?", "Parents still waiting will be told the van is delayed.") {
                vm.alert("delay", "The van is delayed. Please expect a late arrival.")
            }
            "emergency" -> Triple("Report an emergency?", "Parents still waiting will be told there is an emergency and the school will contact them.") {
                vm.alert("emergency", "The driver reported an emergency. The school will contact you.")
            }
            else -> Triple("End this trip?",
                if (next != null) "Some stops are still waiting. Ending now stops location sharing." else "Location sharing will stop.") {
                endTrip()
            }
        }
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(title) }, text = { Text(body) },
            confirmButton = { TextButton({ action(); confirm = null }) { Text("Yes") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader("Driver")
            when {
                vm.loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                van == null -> EmptyState(Icons.Filled.LocationOn, "No van assigned yet",
                    "Ask the school administrator to assign a van to your account.")
                else -> StatusChip("Van ${van.plateNumber}", ChipKind.INFO)
            }
            Spacer(Modifier.height(12.dp))
            (message ?: vm.error)?.let { ErrorBanner(friendlyError(it)); Spacer(Modifier.height(12.dp)) }
            vm.info?.let { InfoCard { Text(it) }; Spacer(Modifier.height(12.dp)) }
        }

        // 1. Choose a trip
        if (van != null && stops.isEmpty()) {
            item {
                SectionTitle("Start a trip")
                InfoCard {
                    Text("Morning trip", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Pick up the children in route order.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    AppButton("Choose morning trip", { vm.chooseTrip("morning") })
                }
                Spacer(Modifier.height(12.dp))
                InfoCard {
                    Text("Afternoon trip", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Drop the children home in reverse order.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    AppButton("Choose afternoon trip", { vm.chooseTrip("afternoon") })
                }
            }
        }

        // 2. Trip prepared, not started
        if (stops.isNotEmpty() && !TripSession.active) {
            item {
                SectionTitle(if (morning) "Morning trip ready" else "Afternoon trip ready")
                InfoCard {
                    Text("$counted stop${if (counted == 1) "" else "s"} today" +
                            if (stops.size > counted) " (${stops.size - counted} absent)" else "",
                        style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    AppOutlinedButton("Get ready (tell parents)", { vm.getReady() })
                    Spacer(Modifier.height(8.dp))
                    AppButton("Start trip", { startWithPermission() }, Modifier.height(64.dp))
                    TextButton({ TripSession.reset() }) { Text("Choose another trip") }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        // 3. Trip in progress
        if (TripSession.active) {
            item {
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip("Trip in progress", ChipKind.SUCCESS)
                        Spacer(Modifier.weight(1f))
                        Text("$handled of $counted done", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (counted == 0) 0f else handled.toFloat() / counted },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (next != null) {
                    Card(
                        Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text(if (morning) "NEXT PICKUP" else "NEXT DROP-OFF",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(next.name, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(distanceText(TripSession.nextDistance),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.height(16.dp))
                            AppButton(if (morning) "Picked up" else "Dropped off",
                                { TripRepository.confirm(next) }, Modifier.height(64.dp))
                            Spacer(Modifier.height(8.dp))
                            AppOutlinedButton("Skip this stop", { TripRepository.skip(next) })
                        }
                    }
                } else {
                    InfoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusGreen)
                            Spacer(Modifier.width(8.dp))
                            Text("All stops are done", style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold)
                        }
                        Text("You can end the trip now.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertButton("Delay", false, { confirm = "delay" }, Modifier.weight(1f))
                    AlertButton("Emergency", true, { confirm = "emergency" }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                if (next == null) AppButton("End trip", { confirm = "end" })
                else AppOutlinedButton("End trip", { confirm = "end" })
                Spacer(Modifier.height(8.dp))
            }
        }

        // Stop list (all states)
        if (stops.isNotEmpty()) {
            item { SectionTitle("Stops") }
            itemsIndexed(stops) { i, s -> StopRow(i, s, morning, TripSession.active && s === next) }
        }

        item {
            SectionTitle("Settings")
            InfoCard {
                Text("Appearance", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                ThemeToggle()
                Spacer(Modifier.height(16.dp))
                AppOutlinedButton("Log out", onLogout, enabled = !TripSession.active)
                if (TripSession.active) {
                    Text("End the trip before logging out.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}