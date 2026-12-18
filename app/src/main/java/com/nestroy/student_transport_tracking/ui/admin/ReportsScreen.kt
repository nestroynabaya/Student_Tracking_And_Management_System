package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.*
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportsViewModel(
    private val repo: HistoryRepository = HistoryRepository(),
    vanRepo: VanRepository = VanRepository()
) : ViewModel() {
    var trips by mutableStateOf<List<TripRecord>>(emptyList()); private set
    var absences by mutableStateOf<List<AbsenceRecord>>(emptyList()); private set
    var vans by mutableStateOf<List<Van>>(emptyList()); private set
    var events by mutableStateOf<List<EventRow>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch { vanRepo.vans().catch { error = it.message }.collect { vans = it } }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            loading = true; error = null
            try { trips = repo.recentTrips(); absences = repo.recentAbsences() }
            catch (e: Exception) { error = e.message }
            loading = false
        }
    }

    fun loadEvents(tripId: String) {
        events = emptyList()
        viewModelScope.launch {
            try { events = repo.events(tripId) } catch (e: Exception) { error = e.message }
        }
    }
}

@Composable
fun ReportsScreen(onBack: () -> Unit, vm: ReportsViewModel = viewModel()) {
    var tab by remember { mutableIntStateOf(0) }
    var openId by remember { mutableStateOf<String?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        TextButton(onBack) { Text("Back") }
        Text("Trips and reports", style = MaterialTheme.typography.headlineMedium)
        TabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Trips") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Absences") })
        }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            OutlinedButton({ vm.refresh() }) { Text("Refresh") }
            if (vm.loading) { Spacer(Modifier.width(12.dp)); CircularProgressIndicator(Modifier.size(24.dp)) }
        }
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        if (tab == 0) {
            if (vm.trips.isEmpty() && !vm.loading) Text("No trips recorded yet.")
            LazyColumn {
                items(vm.trips, key = { it.id }) { t ->
                    val plate = vm.vans.find { it.id == t.vanId }?.plateNumber ?: "?"
                    val mins = if (t.endMillis > t.startMillis) (t.endMillis - t.startMillis) / 60000 else null
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text("${t.date}   ${t.type}   $plate", style = MaterialTheme.typography.titleMedium)
                        Text("Status: ${t.status}   Start: ${timeFmt.format(Date(t.startMillis))}" +
                                (mins?.let { "   Duration: $it min" } ?: ""))
                        TextButton({
                            if (openId == t.id) openId = null else { openId = t.id; vm.loadEvents(t.id) }
                        }) { Text(if (openId == t.id) "Hide details" else "Details") }
                        if (openId == t.id) {
                            Text("Stops", style = MaterialTheme.typography.titleSmall)
                            if (t.stops.isEmpty()) Text("No stop record (the trip may not have ended).")
                            t.stops.forEach { s ->
                                Text("${s.name}: ${s.status}" +
                                        (if (s.arrivedAt > 0) ", arrived ${timeFmt.format(Date(s.arrivedAt))}" else "") +
                                        (if (s.confirmedAt > 0) ", confirmed ${timeFmt.format(Date(s.confirmedAt))}" else ""))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Messages sent to parents", style = MaterialTheme.typography.titleSmall)
                            vm.events.forEach { e -> Text("${timeFmt.format(Date(e.timeMillis))}  ${e.message}") }
                        }
                        HorizontalDivider()
                    }
                }
            }
        } else {
            if (vm.absences.isEmpty() && !vm.loading) Text("No absences reported.")
            LazyColumn {
                items(vm.absences, key = { it.id }) { a ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text("${a.date}   ${a.studentName}", style = MaterialTheme.typography.titleMedium)
                        if (a.reason.isNotEmpty()) Text("Reason: ${a.reason}")
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}