package com.nestroy.student_transport_tracking.ui.parent

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import com.nestroy.student_transport_tracking.data.Van
import com.nestroy.student_transport_tracking.data.VanRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class LiveLocation(val lat: Double, val lng: Double, val timestamp: Long, val active: Boolean)

class ParentTrackViewModel(private val vanRepo: VanRepository = VanRepository()) : ViewModel() {
    var vans by mutableStateOf<List<Van>>(emptyList()); private set
    var selected by mutableStateOf<Van?>(null); private set
    var live by mutableStateOf<LiveLocation?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    private var job: Job? = null

    init {
        viewModelScope.launch { vanRepo.vans().catch { error = it.message }.collect { vans = it } }
    }

    fun select(van: Van?) {
        job?.cancel()
        selected = van
        live = null
        if (van == null) return
        job = viewModelScope.launch {
            liveLocation(van.id).catch { error = it.message }.collect { live = it }
        }
    }

    private fun liveLocation(vanId: String): Flow<LiveLocation?> = callbackFlow {
        val ref = FirebaseDatabase.getInstance().getReference("liveLocation/$vanId")
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val lat = s.child("lat").getValue(Double::class.java)
                val lng = s.child("lng").getValue(Double::class.java)
                val ts = s.child("timestamp").getValue(Long::class.java)
                val active = s.child("active").getValue(Boolean::class.java) ?: false
                trySend(if (lat != null && lng != null && ts != null) LiveLocation(lat, lng, ts, active) else null)
            }
            override fun onCancelled(e: DatabaseError) { close(e.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
}

@Composable
fun ParentHome(onTrack: () -> Unit, onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Parent dashboard", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        Button(onTrack) { Text("Track a van (test)") }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onLogout) { Text("Log out") }
    }
}

@Composable
fun ParentTrackScreen(onBack: () -> Unit, vm: ParentTrackViewModel = viewModel()) {
    val van = vm.selected
    Column(Modifier.fillMaxSize()) {
        TextButton({ if (van == null) onBack() else vm.select(null) }) { Text("Back") }
        if (van == null) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text("Choose a van", style = MaterialTheme.typography.headlineMedium)
                vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                vm.vans.forEach { v ->
                    TextButton({ vm.select(v) }, Modifier.fillMaxWidth()) {
                        Text("${v.plateNumber}  (driver: ${v.driverName.ifEmpty { "none" }})")
                    }
                }
            }
        } else {
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
            val live = vm.live
            val ageSec = live?.let { ((now - it.timestamp) / 1000).coerceAtLeast(0) }
            val status = when {
                live == null -> "Waiting for location..."
                !live.active -> "Trip not active (last seen ${ageSec}s ago)"
                ageSec != null && ageSec > 30 -> "Signal lost? Last update ${ageSec}s ago"
                else -> "Live: updated ${ageSec}s ago"
            }
            Text(
                "${van.plateNumber}: $status",
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium
            )
            val camera = rememberCameraPositionState()
            val marker = rememberMarkerState()
            LaunchedEffect(live?.lat, live?.lng) {
                live?.let {
                    val p = LatLng(it.lat, it.lng)
                    marker.position = p
                    camera.animate(CameraUpdateFactory.newLatLngZoom(p, 16f))
                }
            }
            GoogleMap(Modifier.fillMaxSize(), cameraPositionState = camera) {
                if (live != null) Marker(state = marker, title = van.plateNumber)
            }
        }
    }
}
