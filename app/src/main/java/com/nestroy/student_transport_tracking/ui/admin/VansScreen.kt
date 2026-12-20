package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.Driver
import com.nestroy.student_transport_tracking.data.UserRepository
import com.nestroy.student_transport_tracking.data.Van
import com.nestroy.student_transport_tracking.data.VanRepository
import com.nestroy.student_transport_tracking.ui.components.*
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
        viewModelScope.launch { repo.vans().catch { error = it.message }.collect { vans = it } }
        viewModelScope.launch { users.drivers().catch { error = it.message }.collect { drivers = it } }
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
            try {
                error = null
                repo.assignDriver(van.id, driver?.id ?: "", driver?.name ?: "", driver?.phone ?: "")
            } catch (e: Exception) { error = e.message }
        }
    }

    // A driver can only drive one van, so hide drivers already taken by another van.
    fun availableFor(van: Van): List<Driver> {
        val taken = vans.filter { it.id != van.id && it.driverId.isNotEmpty() }.map { it.driverId }.toSet()
        return drivers.filter { it.id !in taken }
    }
}

@Composable
private fun VanCard(van: Van, onAssign: () -> Unit, onDelete: () -> Unit) {
    InfoCard(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.Place)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(van.plateNumber, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${van.capacity} seats", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (van.driverId.isEmpty()) StatusChip("No driver assigned", ChipKind.WARNING)
        else StatusChip("Driver: ${van.driverName}", ChipKind.SUCCESS)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppOutlinedButton(
                if (van.driverId.isEmpty()) "Assign driver" else "Change driver",
                onAssign, Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete van", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun VansScreen(onBack: () -> Unit, vm: VansViewModel = viewModel()) {
    var plate by remember { mutableStateOf("") }
    var capacity by remember { mutableStateOf("") }
    var assigning by remember { mutableStateOf<Van?>(null) }
    var deleting by remember { mutableStateOf<Van?>(null) }
    val focus = LocalFocusManager.current

    assigning?.let { van ->
        AlertDialog(
            onDismissRequest = { assigning = null },
            title = { Text("Driver for ${van.plateNumber}") },
            text = {
                Column {
                    val options = vm.availableFor(van)
                    if (options.isEmpty()) Text("No free drivers. Create driver accounts in the Firebase console.")
                    options.forEach { d ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.assign(van, d); assigning = null }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(d.name, style = MaterialTheme.typography.titleMedium)
                                Text(d.email, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider()
                    }
                    if (van.driverId.isNotEmpty()) {
                        TextButton({ vm.assign(van, null); assigning = null }) { Text("Remove current driver") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ assigning = null }) { Text("Cancel") } }
        )
    }
    deleting?.let { van ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${van.plateNumber}?") },
            text = { Text("Students assigned to this van will have no van until you reassign them.") },
            confirmButton = {
                TextButton({ vm.delete(van.id); deleting = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader("Vans and drivers", onBack)
            InfoCard {
                Text("Add a van", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    plate, { plate = it }, label = { Text("Number plate") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    capacity, { capacity = it }, label = { Text("Capacity (seats)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
                vm.error?.let { Spacer(Modifier.height(8.dp)); ErrorBanner(friendlyError(it)) }
                Spacer(Modifier.height(12.dp))
                AppButton("Add van", {
                    focus.clearFocus()
                    vm.add(plate, capacity) { plate = ""; capacity = "" }
                })
            }
            SectionTitle("Vans (${vm.vans.size})")
            if (vm.vans.isEmpty()) EmptyState(Icons.Filled.Place, "No vans yet", "Add your first van above.")
        }
        items(vm.vans, key = { it.id }) { van ->
            VanCard(van, onAssign = { assigning = van }, onDelete = { deleting = van })
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}