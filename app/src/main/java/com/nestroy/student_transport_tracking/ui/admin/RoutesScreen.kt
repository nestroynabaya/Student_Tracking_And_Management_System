package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
                message = "Saved. The afternoon order is the reverse of the morning order."
            } catch (e: Exception) { error = e.message }
        }
    }
}

@Composable
fun RoutesScreen(onBack: () -> Unit, vm: RoutesViewModel = viewModel()) {
    val van = vm.selected
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        TextButton({ if (van == null) onBack() else vm.select(null) }) { Text("Back") }
        Text("Routes", style = MaterialTheme.typography.headlineMedium)
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (van == null) {
            Text("Choose a van, then set the morning pickup order.")
            vm.vans.forEach { v ->
                TextButton({ vm.select(v) }, Modifier.fillMaxWidth()) { Text(v.plateNumber) }
            }
        } else {
            Text("${van.plateNumber}: morning order", style = MaterialTheme.typography.titleMedium)
            if (vm.order.isEmpty()) Text("No students are assigned to this van yet.")
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(vm.order) { i, s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("${i + 1}. ${s.name}", Modifier.weight(1f))
                        TextButton({ vm.move(i, -1) }) { Text("Up") }
                        TextButton({ vm.move(i, 1) }) { Text("Down") }
                    }
                }
            }
            vm.message?.let { Text(it) }
            Button({ vm.save() }, Modifier.fillMaxWidth(), enabled = vm.order.isNotEmpty()) { Text("Save route order") }
        }
    }
}