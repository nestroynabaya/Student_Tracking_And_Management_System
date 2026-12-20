package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.*
import com.nestroy.student_transport_tracking.ui.components.*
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

private fun stopLabel(status: String, morning: Boolean) = when (status) {
    "done" -> if (morning) "Picked up" else "Dropped off"
    "absent" -> "Absent"
    "skipped" -> "Skipped"
    else -> "Not reached"
}

private fun stopKind(status: String) = when (status) {
    "done" -> ChipKind.SUCCESS
    "absent", "skipped" -> ChipKind.WARNING
    else -> ChipKind.NEUTRAL
}

@Composable
fun ReportsScreen(vm: ReportsViewModel = viewModel()) {
    var tab by remember { mutableIntStateOf(0) }
    var openId by remember { mutableStateOf<String?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Reports", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconButton({ vm.refresh() }) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
        }
        TabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Trips") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Absences") })
        }
        if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        vm.error?.let { Spacer(Modifier.height(8.dp)); ErrorBanner(friendlyError(it)) }

        if (tab == 0) {
            LazyColumn(Modifier.fillMaxSize()) {
                if (vm.trips.isEmpty() && !vm.loading) {
                    item { EmptyState(Icons.Filled.List, "No trips yet", "Completed trips will be listed here.") }
                }
                items(vm.trips, key = { it.id }) { t ->
                    val plate = vm.vans.find { it.id == t.vanId }?.plateNumber ?: "Unknown van"
                    val morning = t.type == "morning"
                    val mins = if (t.endMillis > t.startMillis) (t.endMillis - t.startMillis) / 60000 else null
                    val counted = t.stops.count { it.status != "absent" }
                    val done = t.stops.count { it.status == "done" }
                    InfoCard(Modifier.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(plate, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${t.date}, started ${timeFmt.format(Date(t.startMillis))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusChip(if (morning) "Morning" else "Afternoon", ChipKind.INFO)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (t.status == "ended") StatusChip("Completed", ChipKind.SUCCESS)
                            else StatusChip("In progress or interrupted", ChipKind.WARNING)
                            if (mins != null) {
                                Spacer(Modifier.width(10.dp))
                                Text("$mins min", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        if (t.stops.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("$done of $counted stops completed", style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton({
                            if (openId == t.id) openId = null else { openId = t.id; vm.loadEvents(t.id) }
                        }) { Text(if (openId == t.id) "Hide details" else "Show details") }
                        if (openId == t.id) {
                            Text("Stops", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (t.stops.isEmpty()) Text("No stop details were saved for this trip.",
                                style = MaterialTheme.typography.bodySmall)
                            t.stops.forEach { s ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(s.name, style = MaterialTheme.typography.bodyLarge)
                                        val times = buildList {
                                            if (s.arrivedAt > 0) add("arrived ${timeFmt.format(Date(s.arrivedAt))}")
                                            if (s.confirmedAt > 0) add("confirmed ${timeFmt.format(Date(s.confirmedAt))}")
                                        }.joinToString(", ")
                                        if (times.isNotEmpty()) Text(times, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusChip(stopLabel(s.status, morning), stopKind(s.status))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Messages sent to parents", style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold)
                            vm.events.forEach { e ->
                                Text("${timeFmt.format(Date(e.timeMillis))}   ${e.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                if (vm.absences.isEmpty() && !vm.loading) {
                    item { EmptyState(Icons.Filled.DateRange, "No absences reported", "Reported absences will appear here.") }
                }
                items(vm.absences, key = { it.id }) { a ->
                    InfoCard(Modifier.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Filled.DateRange)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(a.studentName, style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold)
                                Text(a.date, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (a.reason.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Reason: ${a.reason}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}