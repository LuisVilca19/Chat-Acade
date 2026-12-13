package com.example.aulavirtualr.ui.screens.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.R
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.ui.theme.UnamBlue
import com.example.aulavirtualr.data.remote.sigeun.SessionExpiredException
import com.example.aulavirtualr.data.remote.sigeun.SigeunApiException
import com.example.aulavirtualr.data.remote.sigeun.TwoFactorRequiredException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onDemoClick: () -> Unit
) {
    var usuario by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var savedAccounts by remember { mutableStateOf(RepositoryProvider.savedAccounts()) }
    var showSuggestions by remember { mutableStateOf(false) }
    var pendingSaveDni by remember { mutableStateOf<String?>(null) }
    var pendingSavePassword by remember { mutableStateOf<String?>(null) }
    var showSavePrompt by remember { mutableStateOf(false) }
    val passwordFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    val matchingAccounts = if (usuario.isBlank()) {
        emptyList()
    } else {
        savedAccounts.filter { it.dni.startsWith(usuario.trim()) }
    }

    fun completeLogin() {
        RepositoryProvider.onLoginSuccess()
        onLoginSuccess()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "SIGEUN · UNAM",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(UnamBlue)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_app),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Aula Virtual",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Ingresa con tu cuenta institucional",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(32.dp))

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = usuario,
                    onValueChange = { value ->
                        usuario = value
                        showSuggestions = value.isNotBlank()
                    },
                    label = { Text("Usuario (DNI)") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Person, contentDescription = null)
                    },
                    singleLine = true,
                    enabled = !loading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            showSuggestions = focusState.isFocused &&
                                usuario.isNotBlank()
                        }
                )

                DropdownMenu(
                    expanded = showSuggestions && matchingAccounts.isNotEmpty(),
                    onDismissRequest = { showSuggestions = false }
                ) {
                    matchingAccounts.forEach { account ->
                        DropdownMenuItem(
                            text = { Text(account.dni) },
                            onClick = {
                                usuario = account.dni
                                password = account.password.orEmpty()
                                showSuggestions = false
                                if (account.password == null) {
                                    passwordFocus.requestFocus()
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Contraseña") },
                leadingIcon = {
                    Icon(Icons.Outlined.Lock, contentDescription = null)
                },
                singleLine = true,
                enabled = !loading,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordFocus)
            )

            error?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (usuario.isBlank() || password.isBlank()) {
                        error = "Ingresa tu usuario y contraseña."
                        return@Button
                    }
                    RepositoryProvider.useSigeun()
                    scope.launch {
                        loading = true
                        error = null
                        val result = RepositoryProvider.repository.login(
                            usuario = usuario.trim(),
                            password = password
                        )
                        loading = false
                        result
                            .onSuccess {
                                val loginDni = usuario.trim()
                                RepositoryProvider.saveAccount(loginDni)
                                val savedPassword = RepositoryProvider
                                    .savedAccounts()
                                    .firstOrNull { it.dni == loginDni }
                                    ?.password

                                if (savedPassword != password &&
                                    !RepositoryProvider.isRememberPromptDismissed(loginDni)
                                ) {
                                    pendingSaveDni = loginDni
                                    pendingSavePassword = password
                                    showSavePrompt = true
                                } else {
                                    completeLogin()
                                }
                            }
                            .onFailure { error = it.toLoginMessage() }
                    }
                },
                enabled = !loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = "Iniciar sesión",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    RepositoryProvider.useMock()
                    onDemoClick()
                },
                enabled = !loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Explorar con datos de ejemplo")
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Tus credenciales se envían directamente a SIGEUN. Si eliges recordar la contraseña, se guarda cifrada en este dispositivo.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showSavePrompt) {
        val saveDni = pendingSaveDni
        val savePassword = pendingSavePassword
        if (saveDni != null && savePassword != null) {
            SavePasswordPrompt(
                dni = saveDni,
                onSave = {
                    RepositoryProvider.saveAccount(saveDni, savePassword)
                    RepositoryProvider.clearRememberPromptDismissed(saveDni)
                    showSavePrompt = false
                    completeLogin()
                },
                onSkip = {
                    RepositoryProvider.dismissRememberPrompt(saveDni)
                    showSavePrompt = false
                    completeLogin()
                }
            )
        }
    }
}

@Composable
private fun SavePasswordPrompt(
    dni: String,
    onSave: () -> Unit,
    onSkip: () -> Unit
) {
    var remaining by remember { mutableStateOf(1f) }
    var finished by remember { mutableStateOf(false) }

    fun finish(action: () -> Unit) {
        if (!finished) {
            finished = true
            action()
        }
    }

    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (!finished) {
            val elapsed = System.currentTimeMillis() - start
            remaining = (1f - elapsed / 10_000f).coerceAtLeast(0f)
            if (remaining <= 0f) {
                finish(onSkip)
                break
            }
            delay(50)
        }
    }

    AlertDialog(
        onDismissRequest = { finish(onSkip) },
        title = { Text("¿Guardar contraseña?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Guarda la contraseña del DNI $dni para la próxima vez. " +
                        "Solo se usará para rellenar el inicio de sesión."
                )
                LinearProgressIndicator(
                    progress = { remaining },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Se cerrará automáticamente en unos segundos.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { finish(onSave) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = { finish(onSkip) }) {
                Text("Ahora no")
            }
        }
    )
}

private fun Throwable.toLoginMessage(): String = when (this) {
    is TwoFactorRequiredException ->
        "Tu cuenta requiere verificación en dos pasos. Aún no está soportada."
    is SessionExpiredException ->
        "La sesión expiró. Intenta iniciar sesión nuevamente."
    is SigeunApiException -> when (statusCode) {
        401, 403 -> "Usuario o contraseña incorrectos."
        else -> "SIGEUN respondió con error $statusCode."
    }
    is IOException ->
        "No se pudo conectar. Revisa tu conexión a internet."
    else ->
        message ?: "Ocurrió un error inesperado."
}
