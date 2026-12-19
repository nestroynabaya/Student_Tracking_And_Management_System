package com.nestroy.student_transport_tracking.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nestroy.student_transport_tracking.ui.components.AppButton
import com.nestroy.student_transport_tracking.ui.components.ErrorBanner
import com.nestroy.student_transport_tracking.ui.components.InfoCard
import com.nestroy.student_transport_tracking.ui.components.ThemeToggle
import com.nestroy.student_transport_tracking.ui.components.friendlyError
import androidx.compose.material.icons.filled.LocationOn

@Composable
private fun BrandHeader(subtitle: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(84.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.LocationOn, contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("School Transport", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AuthLayout(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
private fun PasswordField(
    value: String, onChange: (String) -> Unit, label: String,
    imeAction: ImeAction, onDone: () -> Unit, onNext: () -> Unit
) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        trailingIcon = { TextButton({ show = !show }) { Text(if (show) "Hide" else "Show") } },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }, onNext = { onNext() }),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun LoginScreen(vm: AuthViewModel, onRegister: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current

    fun submit() {
        focus.clearFocus()
        localError = when {
            email.isBlank() || !email.contains("@") -> "Enter a valid email address."
            password.isEmpty() -> "Enter your password."
            else -> null
        }
        if (localError == null) vm.login(email, password)
    }

    AuthLayout {
        BrandHeader("Safe, tracked journeys to and from school")
        Spacer(Modifier.height(28.dp))
        InfoCard {
            Text("Log in", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            PasswordField(
                password, { password = it }, "Password", ImeAction.Done,
                onDone = { submit() }, onNext = {}
            )
            val shown = localError ?: vm.error?.let { friendlyError(it) }
            if (shown != null) { Spacer(Modifier.height(12.dp)); ErrorBanner(shown) }
            Spacer(Modifier.height(20.dp))
            AppButton("Log in", { submit() }, loading = vm.loading)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onRegister) { Text("New parent? Create an account") }
        Spacer(Modifier.height(8.dp))
        ThemeToggle()
    }
}

@Composable
fun RegisterScreen(vm: AuthViewModel, onBack: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current

    fun submit() {
        focus.clearFocus()
        localError = when {
            name.isBlank() -> "Enter your full name."
            email.isBlank() || !email.contains("@") -> "Enter a valid email address."
            password.length < 6 -> "Choose a password with at least 6 characters."
            password != confirm -> "The two passwords do not match."
            else -> null
        }
        if (localError == null) vm.register(name, email, password)
    }

    AuthLayout {
        BrandHeader("Create a parent account to follow your child's van")
        Spacer(Modifier.height(24.dp))
        InfoCard {
            Text("Parent registration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name, onValueChange = { name = it }, label = { Text("Full name") }, singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            PasswordField(
                password, { password = it }, "Password (6+ characters)", ImeAction.Next,
                onDone = {}, onNext = { focus.moveFocus(FocusDirection.Down) }
            )
            Spacer(Modifier.height(12.dp))
            PasswordField(
                confirm, { confirm = it }, "Confirm password", ImeAction.Done,
                onDone = { submit() }, onNext = {}
            )
            val shown = localError ?: vm.error?.let { friendlyError(it) }
            if (shown != null) { Spacer(Modifier.height(12.dp)); ErrorBanner(shown) }
            Spacer(Modifier.height(20.dp))
            AppButton("Create account", { submit() }, loading = vm.loading)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onBack) { Text("Already have an account? Log in") }
    }
}

// Kept so older imports still compile; the role screens now have their own layouts.
@Composable
fun HomeScreen(title: String, onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        com.nestroy.student_transport_tracking.ui.components.AppOutlinedButton("Log out", onLogout)
    }
}