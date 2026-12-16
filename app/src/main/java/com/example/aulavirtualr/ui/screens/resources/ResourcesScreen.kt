package com.example.aulavirtualr.ui.screens.resources

import androidx.compose.runtime.collectAsState

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.ui.components.AulaLoading
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.screens.activity.PdfPreviewDialog
import com.example.aulavirtualr.ui.util.formatDueDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val allowedExtensions = setOf(
    "pdf", "doc", "docx", "ppt", "pptx", "zip", "rar"
)

private const val MAX_FILE_BYTES = 30L * 1024 * 1024

private data class PickedFile(
    val name: String,
    val sizeBytes: Long,
    val mimeType: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourcesScreen(onBack: () -> Unit) {
    val repository = RepositoryProvider.repository
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var files by remember { mutableStateOf<List<RepositoryFile>>(emptyList()) }
    val online by RepositoryProvider.online.collectAsState()
    var loading by remember { mutableStateOf(true) }
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var previewFile by remember { mutableStateOf<RepositoryFile?>(null) }
    var query by remember { mutableStateOf("") }
    val filteredFiles = if (query.isBlank()) {
        files
    } else {
        files.filter { it.name.contains(query, ignoreCase = true) }
    }

    fun refresh(force: Boolean = false) {
        scope.launch {
            loading = true
            error = null
            try {
                files = repository.getRepositoryFiles(force = force)
            } catch (exception: Exception) {
                error = exception.message ?: "No se pudieron cargar los recursos."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(online) {
        if (online) refresh(force = false) else { loading = false; error = "Sin conexión" }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            uploading = true
            error = null
            message = null
            var cacheFile: File? = null
            try {
                val picked = withContext(Dispatchers.IO) {
                    readPickedFile(context, uri)
                } ?: throw IllegalArgumentException("No se pudo leer el archivo.")

                validateFile(picked)

                val localFile = withContext(Dispatchers.IO) {
                    copyToCache(context, uri, picked.name)
                }
                cacheFile = localFile

                val beforeIds = files.map { it.id }.toSet()
                repository.uploadRepositoryFile(localFile, picked.mimeType)

                var verified: RepositoryFile? = null
                for (attempt in 0 until 5) {
                    val latest = repository.getRepositoryFiles(force = true)
                    val newFiles = latest.filter { it.id !in beforeIds }
                    verified = newFiles.firstOrNull {
                        it.name.equals(picked.name, ignoreCase = true)
                    } ?: newFiles.firstOrNull()

                    if (verified != null) {
                        files = latest
                        break
                    }
                    delay(1_200)
                }

                if (verified == null) {
                    throw IllegalStateException(
                        "El archivo se subió, pero no se pudo confirmar en Mis Recursos. " +
                            "Revisa el aula virtual antes de volver a intentarlo."
                    )
                }

                message = "Subido y verificado: ${verified.name}"
            } catch (exception: Exception) {
                error = exception.message ?: "No se pudo subir el archivo."
            } finally {
                uploading = false
                cacheFile?.delete()
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Text(
                        text = "Mis Recursos",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { refresh(force = true) }, enabled = online && !loading && !uploading) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Actualizar"
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Subir a Mis Recursos",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Esto solo guarda el archivo en Mis Recursos. " +
                                "No lo adjunta ni lo entrega en ninguna tarea.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "PDF, DOC, DOCX, PPT, PPTX, ZIP o RAR · máximo 30 MB.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = online && !uploading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (uploading) "Subiendo..." else "Elegir archivo")
                        }
                        if (uploading) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Subiendo y verificando en Mis Recursos...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            message?.let { success ->
                item {
                    Text(
                        text = success,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            error?.let { failure ->
                item {
                    Text(
                        text = failure,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar archivo") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Text(
                    text = if (query.isBlank()) {
                        "Archivos en Mis Recursos (${files.size})"
                    } else {
                        "Resultados: ${filteredFiles.size} de ${files.size}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (loading && files.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AulaLoading(message = "Cargando recursos...")
                    }
                }
            } else if (files.isEmpty() && error == null) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.Folder,
                        title = "Sin archivos",
                        message = "Todavía no tienes archivos en Mis Recursos."
                    )
                }
            } else if (filteredFiles.isEmpty()) {
                item {
                    Text(
                        text = "No hay archivos que coincidan con “$query”.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(filteredFiles, key = { it.id }) { file ->
                    FileRow(
                        file = file,
                        onPreview = { previewFile = it },
                        onOpen = { openFile(context, it) }
                    )
                }
            }
        }
    }

    previewFile?.let { file ->
        PdfPreviewDialog(
            fileName = file.name,
            address = file.address,
            onDismiss = { previewFile = null }
        )
    }
}

@Composable
private fun FileRow(
    file: RepositoryFile,
    onPreview: (RepositoryFile) -> Unit,
    onOpen: (RepositoryFile) -> Unit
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
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${file.type.uppercase(Locale.getDefault())} · ${formatSize(file.sizeKb)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                file.uploadedAt?.let { date ->
                    Text(
                        text = date.formatDueDate(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!file.address.isBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = file.address,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (file.name.endsWith(".pdf", ignoreCase = true) ||
                file.address.endsWith(".pdf", ignoreCase = true)
            ) {
                TextButton(enabled = RepositoryProvider.online.collectAsState().value, onClick = { onPreview(file) }) {
                    Text("Ver")
                }
            } else {
                TextButton(enabled = RepositoryProvider.online.collectAsState().value, onClick = { onOpen(file) }) {
                    Text("Abrir")
                }
            }
        }
    }
}

private fun readPickedFile(context: Context, uri: Uri): PickedFile? {
    var name = "archivo"
    var size = -1L

    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (cursor.moveToFirst()) {
            if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                size = cursor.getLong(sizeIndex)
            }
        }
    }

    val mimeType = context.contentResolver.getType(uri)
        ?: mimeTypeFor(name)

    return PickedFile(name = name, sizeBytes = size, mimeType = mimeType)
}

private fun copyToCache(context: Context, uri: Uri, name: String): File {
    val dir = File(context.cacheDir, "uploads").apply { mkdirs() }
    val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val target = File(dir, "${System.currentTimeMillis()}_$safeName")
    context.contentResolver.openInputStream(uri)?.use { input ->
        target.outputStream().use { output ->
            input.copyTo(output)
        }
    } ?: throw IllegalStateException("No se pudo abrir el archivo seleccionado.")

    if (target.length() > MAX_FILE_BYTES) {
        target.delete()
        throw IllegalArgumentException("El archivo supera los 30 MB.")
    }
    return target
}

private fun validateFile(file: PickedFile) {
    val extension = file.name.substringAfterLast('.', "").lowercase()
    if (extension !in allowedExtensions) {
        throw IllegalArgumentException(
            "Formato no permitido. Usa PDF, DOC, DOCX, PPT, PPTX, ZIP o RAR."
        )
    }
    if (file.sizeBytes > MAX_FILE_BYTES) {
        throw IllegalArgumentException("El archivo supera los 30 MB.")
    }
}

private fun mimeTypeFor(name: String): String = when (
    name.substringAfterLast('.', "").lowercase()
) {
    "pdf" -> "application/pdf"
    "doc" -> "application/msword"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "ppt" -> "application/vnd.ms-powerpoint"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "zip" -> "application/zip"
    "rar" -> "application/vnd.rar"
    else -> "application/octet-stream"
}

private fun formatSize(sizeKb: Double): String =
    if (sizeKb >= 1024) {
        String.format(Locale.getDefault(), "%.1f MB", sizeKb / 1024)
    } else {
        String.format(Locale.getDefault(), "%.0f KB", sizeKb)
    }

private fun openFile(context: Context, file: RepositoryFile) {
    val url = "https://sigeun.unam.edu.pe/storage/" + file.address.trimStart('/')
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(url), mimeTypeFor(file.name))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Abrir archivo"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(
            context,
            "No hay una app instalada para abrir este formato.",
            Toast.LENGTH_LONG
        ).show()
    }
}
