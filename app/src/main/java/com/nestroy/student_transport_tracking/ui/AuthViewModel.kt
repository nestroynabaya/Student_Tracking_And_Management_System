package com.nestroy.student_transport_tracking.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nestroy.student_transport_tracking.data.AuthRepository
import com.nestroy.student_transport_tracking.data.Role
import kotlinx.coroutines.launch

class AuthViewModel(private val repo: AuthRepository = AuthRepository()) : ViewModel() {
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var role by mutableStateOf<Role?>(null); private set

    init {
        repo.currentUid?.let { uid ->
            viewModelScope.launch { role = runCatching { repo.fetchRole(uid) }.getOrNull() }
        }
    }

    fun login(email: String, password: String) =
        launchAuth { repo.login(email.trim(), password) }

    fun register(name: String, email: String, password: String) =
        launchAuth { repo.registerParent(name.trim(), email.trim(), password) }

    fun logout() { repo.logout(); role = null }

    private fun launchAuth(block: suspend () -> Role) {
        viewModelScope.launch {
            loading = true; error = null
            try { role = block() } catch (e: Exception) { error = e.message ?: "Something went wrong" }
            loading = false
        }
    }
}
