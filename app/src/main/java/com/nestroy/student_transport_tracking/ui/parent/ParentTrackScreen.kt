package com.nestroy.student_transport_tracking.ui.parent

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class LiveLocation(val lat: Double, val lng: Double, val timestamp: Long, val active: Boolean)

class ParentTrackViewModel(private val vanRepo: VanRepository = VanRepository()) : ViewModel() {
    var van by mutableStateOf<Van?>(null); private set
    var live by mutableStateOf<LiveLocation?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    private var loadedFor: String? = null

    fun load(vanId: String) {
        if (loadedFor == vanId) return
        loadedFor = vanId
        error = null; live = null
        viewModelScope.launch { try { van = vanRepo.getVan(vanId) } catch (e: Exception) { error = e.message } }
        viewModelScope.launch { liveLocation(vanId).catch { error = it.message }.collect { live = it } }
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
fun ParentTrackScreen(vanId: String, childName: String, onBack: () -> Unit) {
    val vm: ParentTrackViewModel = viewModel(key = "track-$vanId")
    LaunchedEffect(vanId) { vm.load(vanId) }
    val context = LocalContext.current
    val van = vm.van
    val live = vm.live
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val ageSec = live?.let { ((now - it.timestamp) / 1000).coerceAtLeast(0) }
    val status = when {
        live == null -> "Waiting for the van to start its trip..."
        !live.active -> "Trip not active (last seen ${ageSec}s ago)"
        ageSec != null && ageSec > 30 -> "Signal lost? Last update ${ageSec}s ago"
        else -> "Live: updated ${ageSec}s ago"
    }

    Column(Modifier.fillMaxSize()) {
        TextButton(onBack) { Text("Back") }
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("$childName's van", style = MaterialTheme.typography.titleLarge)
            if (van != null) {
                Text("Plate: ${van.plateNumber}")
                Text("Driver: ${van.driverName.ifEmpty { "not assigned" }}")
                if (van.driverPhone.isNotEmpty()) {
                    Text("Phone: ${van.driverPhone}")
                    OutlinedButton({
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${van.driverPhone}")))
                    }) { Text("Call driver") }
                }
            }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text(status, style = MaterialTheme.typography.titleMedium)
            if (live != null) {
                OutlinedButton({
                    val uri = Uri.parse("geo:${live.lat},${live.lng}?q=${live.lat},${live.lng}(Van)")
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                }) { Text("Open in Maps app") }
            }
        }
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
            if (live != null) Marker(state = marker, title = van?.plateNumber ?: "Van")
        }
    }
}