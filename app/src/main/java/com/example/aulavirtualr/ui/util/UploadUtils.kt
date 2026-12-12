package com.example.aulavirtualr.ui.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.data.repository.AulaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private val allowedExtensions = setOf(
    "pdf", "doc", "docx", "ppt", "pptx", "zip", "rar"
)

private const val MAX_FILE_BYTES = 30L * 1024 * 1024

private data class PickedFile(
    val name: String,
    val sizeBytes: Long,
    val mimeType: String
)

suspend fun uploadPickedFile(
    context: Context,
    uri: Uri,
    repository: AulaRepository,
    existingIds: Set<Int> = emptySet()
): RepositoryFile {
    val picked = withContext(Dispatchers.IO) {
        readPickedFile(context, uri)
    } ?: throw IllegalArgumentException("No se pudo leer el archivo.")

    validateFile(picked)

    val beforeIds = if (existingIds.isNotEmpty()) {
        existingIds
    } else {
        repository.getRepositoryFiles().map { it.id }.toSet()
    }

    var cacheFile: File? = null
    try {
        val localFile = withContext(Dispatchers.IO) {
            copyToCache(context, uri, picked.name)
        }
        cacheFile = localFile

        repository.uploadRepositoryFile(localFile, picked.mimeType)

        for (attempt in 0 until 6) {
            val latest = repository.getRepositoryFiles(force = true)
            val newFiles = latest.filter { it.id !in beforeIds }
            val verified = newFiles.firstOrNull {
                it.name.equals(picked.name, ignoreCase = true)
            } ?: newFiles.firstOrNull()

            if (verified != null) return verified
            delay(1_200)
        }

        throw IllegalStateException(
            "El archivo se subió, pero no se pudo confirmar en Mis Recursos. " +
                "Revisa el aula virtual antes de volver a intentarlo."
        )
    } finally {
        cacheFile?.delete()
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

    val mimeType = context.contentResolver.getType(uri) ?: mimeTypeFor(name)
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
