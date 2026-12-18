package com.nestroy.student_transport_tracking.ui.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.nestroy.student_transport_tracking.data.Van
import com.nestroy.student_transport_tracking.data.VanRepository
import com.nestroy.student_transport_tracking.ui.parent.LiveLocation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class LiveViewModel(vanRepo: VanRepository = VanRepository()) : ViewModel() {
    private val db = FirebaseDatabase.getInstance()
    private val listeners = mutableMapOf<String, ValueEventListener>()
    var vans by mutableStateOf<List<Van>>(emptyList()); private set
    val live = mutableStateMapOf<String, LiveLocation?>()
    var error by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch {
            vanRepo.vans().catch { error = it.message }.collect { list ->
                vans = list
                val ids = list.map { it.id }.toSet()
                listeners.keys.filter { it !in ids }.forEach { id ->
                    listeners.remove(id)?.let { db.getReference("liveLocation/$id").removeEventListener(it) }
                    live.remove(id)
                }
                ids.filter { it !in listeners }.forEach { attach(it) }
            }
        }
    }

    private fun attach(id: String) {
        val l = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val lat = s.child("lat").getValue(Double::class.java)
                val lng = s.child("lng").getValue(Double::class.java)
                val ts = s.child("timestamp").getValue(Long::class.java)
                val active = s.child("active").getValue(Boolean::class.java) ?: false
                live[id] = if (lat != null && lng != null && ts != null) LiveLocation(lat, lng, ts, active) else null
            }
            override fun onCancelled(e: DatabaseError) { error = e.message }
        }
        listeners[id] = l
        db.getReference("liveLocation/$id").addValueEventListener(l)
    }

    override fun onCleared() {
        listeners.forEach { (id, l) -> db.getReference("liveLocation/$id").removeEventListener(l) }
    }
}

private fun ago(sec: Long) = when {
    sec < 60 -> "${sec}s"
    sec < 3600 -> "${sec / 60} min"
    else -> "${sec / 3600} h"
}

@Composable
fun LiveViewScreen(onBack: () -> Unit, vm: LiveViewModel = viewModel()) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        TextButton(onBack) { Text("Back") }
        Text("Live view", style = MaterialTheme.typography.headlineMedium)
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LazyColumn {
            items(vm.vans, key = { it.id }) { van ->
                val l = vm.live[van.id]
                val age = l?.let { ((now - it.timestamp) / 1000).coerceAtLeast(0) }
                val status = when {
                    l == null || age == null -> "No data yet"
                    !l.active -> "Not on a trip (last seen ${ago(age)} ago)"
                    age > 30 -> "Signal lost? Last update ${ago(age)} ago"
                    else -> "LIVE: updated ${age}s ago"
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("${van.plateNumber}   Driver: ${van.driverName.ifEmpty { "none" }}",
                        style = MaterialTheme.typography.titleMedium)
                    Text(status)
                    if (l != null) {
                        OutlinedButton({
                            context.startActivity(Intent(Intent.ACTION_VIEW,
                                Uri.parse("geo:${l.lat},${l.lng}?q=${l.lat},${l.lng}(${van.plateNumber})")))
                        }) { Text("Open in Maps app") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}