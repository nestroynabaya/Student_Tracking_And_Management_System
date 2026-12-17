package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.Driver
import com.nestroy.student_transport_tracking.data.UserRepository
import com.nestroy.student_transport_tracking.data.Van
import com.nestroy.student_transport_tracking.data.VanRepository
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class VansViewModel(
    private val repo: VanRepository = VanRepository(),
    private val users: UserRepository = UserRepository()
) : ViewModel() {
    var vans by mutableStateOf<List<Van>>(emptyList()); private set
    var drivers by mutableStateOf<List<Driver>>(emptyList()); private set
    var error by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch {
            repo.vans().catch { error = it.message }.collect { vans = it }
        }
        viewModelScope.launch {
            users.drivers().catch { error = it.message }.collect { drivers = it }
        }
    }

    fun add(plate: String, capacity: String, onDone: () -> Unit) {
        val cap = capacity.toIntOrNull()
        if (plate.isBlank() || cap == null || cap <= 0) {
            error = "Enter a number plate and a capacity"; return
        }
        viewModelScope.launch {
            try { error = null; repo.addVan(plate.trim(), cap); onDone() }
            catch (e: Exception) { error = e.message }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            try { repo.deleteVan(id) } catch (e: Exception) { error = e.message }
        }
    }

    fun assign(van: Van, driver: Driver?) {
        viewModelScope.launch {
            try { error = null; repo.assignDriver(van.id, driver?.id ?: "", driver?.name ?: "") }
            catch (e: Exception) { error = e.message }
        }
    }

    // A driver can only drive one van, so hide drivers already taken by another van.
    fun availableFor(van: Van): List<Driver> {
        val taken = vans.filter { it.id != van.id && it.driverId.isNotEmpty() }
            .map { it.driverId }.toSet()
        return drivers.filter { it.id !in taken }
    }
}

@Composable
fun AdminHome(onVans: () -> Unit, onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Administrator dashboard", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        Button(onVans) { Text("Manage vans") }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onLogout) { Text("Log out") }
    }
}

@Composable
fun VansScreen(onBack: () -> Unit, vm: VansViewModel = viewModel()) {
    var plate by remember { mutableStateOf("") }
    var capacity by remember { mutableStateOf("") }
    var assigning by remember { mutableStateOf<Van?>(null) }

    assigning?.let { van ->
        AlertDialog(
            onDismissRequest = { assigning = null },
            title = { Text("Driver for ${van.plateNumber}") },
            text = {
                Column {
                    val options = vm.availableFor(van)
                    if (options.isEmpty()) {
                        Text("No free drivers. Create driver accounts in the Firebase console.")
                    }
                    options.forEach { d ->
                        TextButton(
                            { vm.assign(van, d); assigning = null },
                            Modifier.fillMaxWidth()
                        ) { Text("${d.name} (${d.email})") }
                    }
                    if (van.driverId.isNotEmpty()) {
                        TextButton(
                            { vm.assign(van, null); assigning = null },
                            Modifier.fillMaxWidth()
                        ) { Text("Remove driver") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ assigning = null }) { Text("Cancel") } }
        )
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        TextButton(onBack) { Text("Back") }
        Text("Vans", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(plate, { plate = it }, label = { Text("Number plate") },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(capacity, { capacity = it }, label = { Text("Capacity") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth())
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(8.dp))
        Button({ vm.add(plate, capacity) { plate = ""; capacity = "" } }, Modifier.fillMaxWidth()) {
            Text("Add van")
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn {
            items(vm.vans, key = { it.id }) { van ->
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        "${van.plateNumber}  (${van.capacity} seats)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        if (van.driverId.isEmpty()) "Driver: not assigned"
                        else "Driver: ${van.driverName}"
                    )
                    Row {
                        TextButton({ assigning = van }) { Text("Assign driver") }
                        TextButton({ vm.delete(van.id) }) { Text("Delete") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}