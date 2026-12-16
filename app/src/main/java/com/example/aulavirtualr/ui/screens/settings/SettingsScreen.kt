package com.example.aulavirtualr.ui.screens.settings

import com.example.aulavirtualr.ui.navigation.AulaBackButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.R
import com.example.aulavirtualr.ui.theme.UnamBlue
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.remote.ai.AiApi
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    onLogout: () -> Unit,
    onOpenResources: () -> Unit
) {
    var entrySoundEnabled by remember {
        mutableStateOf(RepositoryProvider.entrySoundEnabled())
    }
    var savedAccounts by remember {
        mutableStateOf(RepositoryProvider.savedAccounts())
    }
    var serverUrl by rememberSaveable {
        mutableStateOf(RepositoryProvider.serverUrl())
    }
    var serverToken by rememberSaveable {
        mutableStateOf(RepositoryProvider.serverToken())
    }
    var showServerToken by rememberSaveable { mutableStateOf(false) }
    var serverStatus by remember { mutableStateOf<String?>(null) }
    var testingServer by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val aiApi = remember { AiApi() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            AulaBackButton(onBack)
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            color = UnamBlue,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_app),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = RepositoryProvider.displayName(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "SIGEUN · Periodo ${RepositoryProvider.period()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text(
            text = "Cuentas guardadas",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (savedAccounts.isEmpty()) {
            Text(
                text = "No hay cuentas guardadas en este dispositivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            savedAccounts.forEach { account ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "•••• ${account.dni.takeLast(4)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                RepositoryProvider.forgetAccount(account.dni)
                                savedAccounts = RepositoryProvider.savedAccounts()
                            }
                        ) {
                            Text("Olvidar")
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    RepositoryProvider.forgetAllAccounts()
                    savedAccounts = emptyList()
                }
            ) {
                Text("Olvidar todas las cuentas")
            }
        }

        Text(
            text = "Preferencias",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = "Tema de la app",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "system" to "Sistema",
                "light" to "Claro",
                "dark" to "Oscuro"
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        SettingsToggle(
            icon = Icons.Outlined.MusicNote,
            title = "Sonido de inicio",
            subtitle = "Chime suave al abrir la app",
            checked = entrySoundEnabled,
            enabled = true,
            onCheckedChange = { enabled ->
                entrySoundEnabled = enabled
                RepositoryProvider.setEntrySoundEnabled(enabled)
            }
        )

        Text(
            text = "Servidor de informes",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("URL del servidor") },
            placeholder = { Text("https://64.23.229.136.nip.io") },
            singleLine = true,
            shape = MaterialTheme.shapes.small
        )

        OutlinedTextField(
            value = serverToken,
            onValueChange = { serverToken = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Token de la app") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            visualTransformation = if (showServerToken) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = { showServerToken = !showServerToken }) {
                    Icon(
                        imageVector = if (showServerToken) {
                            Icons.Outlined.VisibilityOff
                        } else {
                            Icons.Outlined.Visibility
                        },
                        contentDescription = if (showServerToken) {
                            "Ocultar token"
                        } else {
                            "Mostrar token"
                        }
                    )
                }
            }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    RepositoryProvider.setServerUrl(serverUrl)
                    RepositoryProvider.setServerToken(serverToken)
                    serverStatus = "Guardado"
                },
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.small
            ) {
                Text("Guardar")
            }
            OutlinedButton(
                onClick = {
                    val url = serverUrl.trim()
                    if (url.isBlank()) {
                        serverStatus = "Falta la URL"
                        return@OutlinedButton
                    }
                    testingServer = true
                    serverStatus = null
                    scope.launch {
                        val ok = runCatching { aiApi.health(url) }.getOrDefault(false)
                        serverStatus = if (ok) "Conexión OK" else "No se pudo conectar"
                        testingServer = false
                    }
                },
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.small,
                enabled = !testingServer
            ) {
                if (testingServer) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Probar")
                }
            }
        }

        serverStatus?.let { status ->
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = if (status == "Conexión OK" || status == "Guardado") {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }

        Text(
            text = "La IA se ejecuta en el servidor. Este token es el de la app, no la key del modelo.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsRow(
            icon = Icons.Outlined.Folder,
            title = "Mis Recursos",
            subtitle = "Subir archivos al aula virtual",
            onClick = onOpenResources
        )

        SettingsRow(
            icon = Icons.Outlined.PrivacyTip,
            title = "Privacidad",
            subtitle = "Los datos de ejemplo se guardan solo en el dispositivo"
        )

        SettingsRow(
            icon = Icons.Outlined.Info,
            title = "Acerca de",
            subtitle = "Aula Virtual 0.1.0"
        )

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Outlined.PowerSettingsNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Cerrar sesión")
        }
    }
}

@Composable
private fun SettingsToggle(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
