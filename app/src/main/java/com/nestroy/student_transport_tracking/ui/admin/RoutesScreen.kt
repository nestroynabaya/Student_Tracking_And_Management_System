package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Place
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

class RoutesViewModel(
    vanRepo: VanRepository = VanRepository(),
    studentRepo: StudentRepository = StudentRepository(),
    private val routes: RouteRepository = RouteRepository()
) : ViewModel() {
    var vans by mutableStateOf<List<Van>>(emptyList()); private set
    var students by mutableStateOf<List<Student>>(emptyList()); private set
    var selected by mutableStateOf<Van?>(null); private set
    var message by mutableStateOf<String?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    val order = mutableStateListOf<Student>()

    init {
        viewModelScope.launch { vanRepo.vans().catch { error = it.message }.collect { vans = it } }
        viewModelScope.launch { studentRepo.allStudents().catch { error = it.message }.collect { students = it } }
    }

    fun select(van: Van?) {
        selected = van; message = null; order.clear()
        if (van == null) return
        viewModelScope.launch {
            try {
                val saved = routes.load(van.id, "morning")
                val mine = students.filter { it.vanId == van.id }
                val ordered = saved.mapNotNull { s -> mine.find { it.id == s.studentId } } +
                        mine.filter { m -> saved.none { it.studentId == m.id } }
                order.addAll(ordered)
            } catch (e: Exception) { error = e.message }
        }
    }

    fun move(i: Int, delta: Int) {
        val j = i + delta
        if (j in order.indices) { val t = order[i]; order[i] = order[j]; order[j] = t }
    }

    fun save() {
        val van = selected ?: return
        viewModelScope.launch {
            try {
                routes.saveOrder(van.id, order.map {
                    Stop(it.id, it.name, it.parentId, it.pickupLat, it.pickupLng, it.dropoffLat, it.dropoffLng)
                })
                message = "Route saved. The afternoon order is the reverse of the morning order."
            } catch (e: Exception) { error = e.message }
        }
    }
}

@Composable
fun RoutesScreen(onBack: () -> Unit, vm: RoutesViewModel = viewModel()) {
    val van = vm.selected
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader(
                if (van == null) "Routes" else "${van.plateNumber}: morning order",
                { if (van == null) onBack() else vm.select(null) }
            )
            vm.error?.let { ErrorBanner(friendlyError(it)); Spacer(Modifier.height(8.dp)) }
        }
        if (van == null) {
            item {
                Text("Choose a van, then set the order the children are picked up in the morning.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                if (vm.vans.isEmpty()) EmptyState(Icons.Filled.Place, "No vans yet", "Add a van first in Vans and drivers.")
            }
            items(vm.vans, key = { it.id }) { v ->
                val count = vm.students.count { it.vanId == v.id }
                Card(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { vm.select(v) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.Place)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.plateNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("$count student${if (count == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        } else {
            if (vm.order.isEmpty()) {
                item {
                    EmptyState(Icons.Filled.Place, "No students on this van",
                        "Add students and assign them to this van first.")
                }
            }
            itemsIndexed(vm.order, key = { _, s -> s.id }) { i, s ->
                InfoCard(Modifier.padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton({ vm.move(i, -1) }, enabled = i > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up")
                        }
                        IconButton({ vm.move(i, 1) }, enabled = i < vm.order.size - 1) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move down")
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                vm.message?.let { InfoCard { Text(it) }; Spacer(Modifier.height(12.dp)) }
                AppButton("Save route order", { vm.save() }, enabled = vm.order.isNotEmpty())
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}