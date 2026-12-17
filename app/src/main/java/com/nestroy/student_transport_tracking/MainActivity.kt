package com.nestroy.student_transport_tracking

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.Role
import com.nestroy.student_transport_tracking.ui.AuthViewModel
import com.nestroy.student_transport_tracking.ui.HomeScreen
import com.nestroy.student_transport_tracking.ui.LoginScreen
import com.nestroy.student_transport_tracking.ui.RegisterScreen
import com.nestroy.student_transport_tracking.ui.theme.Student_Transport_TrackingTheme
import com.nestroy.student_transport_tracking.ui.admin.AdminHome
import com.nestroy.student_transport_tracking.ui.admin.VansScreen
import com.nestroy.student_transport_tracking.ui.driver.DriverScreen
import com.nestroy.student_transport_tracking.ui.parent.ParentHome
import com.nestroy.student_transport_tracking.ui.parent.ParentTrackScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Student_Transport_TrackingTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        AppRoot()
                    }
                }
            }
        }
    }
}

@Composable
fun AppRoot(vm: AuthViewModel = viewModel()) {
    var showRegister by remember { mutableStateOf(false) }
    when (vm.role) {
        Role.PARENT -> {
            var screen by remember { mutableStateOf("home") }
            if (screen == "track") ParentTrackScreen(onBack = { screen = "home" })
            else ParentHome(onTrack = { screen = "track" }, onLogout = vm::logout)
        }
        Role.DRIVER -> DriverScreen(onLogout = vm::logout)
        Role.ADMIN -> {
            var screen by remember { mutableStateOf("home") }
            if (screen == "vans") VansScreen(onBack = { screen = "home" })
            else AdminHome(onVans = { screen = "vans" }, onLogout = vm::logout)
        }
        null -> if (showRegister) {
            RegisterScreen(vm) { showRegister = false }
        } else {
            LoginScreen(vm) { showRegister = true }
        }
    }
}