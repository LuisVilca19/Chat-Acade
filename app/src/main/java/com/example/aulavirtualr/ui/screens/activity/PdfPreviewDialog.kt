package com.example.aulavirtualr.ui.screens.activity

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.aulavirtualr.data.RepositoryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPreviewDialog(
    fileName: String,
    address: String,
    onDismiss: () -> Unit,
    localFile: File? = null
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) {
        configuration.screenWidthDp.dp.toPx().toInt()
    }

    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember { mutableStateOf(0) }
    var pageIndex by remember { mutableStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val cacheFile = remember {
        localFile ?: File(context.cacheDir, "pdf-preview-${System.currentTimeMillis()}.pdf")
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { renderer?.close() }
            if (localFile == null) cacheFile.delete()
        }
    }

    LaunchedEffect(address, localFile) {
        loading = true
        error = null
        try {
            val (pdf, count) = withContext(Dispatchers.IO) {
                if (localFile == null) {
                    RepositoryProvider.repository.downloadAttachment(
                        address,
                        cacheFile
                    )
                }
                val descriptor = ParcelFileDescriptor.open(
                    cacheFile,
                    ParcelFileDescriptor.MODE_READ_ONLY
                )
                val pdfRenderer = PdfRenderer(descriptor)
                pdfRenderer to pdfRenderer.pageCount
            }
            renderer = pdf
            pageCount = count
            pageIndex = 0
        } catch (exception: Exception) {
            error = exception.message ?: "No se pudo abrir el PDF."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(pageIndex, renderer) {
        val pdf = renderer ?: return@LaunchedEffect
        if (pageIndex !in 0 until pageCount) return@LaunchedEffect

        try {
            val rendered = withContext(Dispatchers.IO) {
                pdf.openPage(pageIndex).use { page ->
                    val targetWidth = (screenWidthPx * 2)
                        .coerceIn(800, 1_600)
                    val targetHeight = (page.height.toFloat() * targetWidth / page.width)
                        .toInt()
                        .coerceAtLeast(1)
                    val result = Bitmap.createBitmap(
                        targetWidth,
                        targetHeight,
                        Bitmap.Config.ARGB_8888
                    )
                    result.eraseColor(0xFFFFFFFF.toInt())
                    page.render(
                        result,
                        null,
                        null,
                        PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                    )
                    result
                }
            }
            bitmap = rendered
        } catch (exception: Exception) {
            error = exception.message ?: "No se pudo renderizar la página."
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = Color(0xFF0B57D0),
                onPrimary = Color.White,
                background = Color.White,
                onBackground = Color(0xFF1A1A1A),
                surface = Color.White,
                onSurface = Color(0xFF1A1A1A),
                error = Color(0xFFB3261E)
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    TopAppBar(
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.White,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        title = {
                            Text(
                                text = fileName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Cerrar"
                                )
                            }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFFF1F1F1)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            loading -> CircularProgressIndicator(
                                color = Color(0xFF1A1A1A)
                            )
                            error != null -> Text(
                                text = error.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(24.dp)
                            )
                            bitmap != null -> Image(
                                bitmap = bitmap!!.asImageBitmap(),
                                contentDescription = "Vista previa del PDF",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                    }

                    if (pageCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) },
                                enabled = pageIndex > 0
                            ) {
                                Text(
                                    "Anterior",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Página ${pageIndex + 1} de $pageCount",
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = {
                                    pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1)
                                },
                                enabled = pageIndex < pageCount - 1
                            ) {
                                Text(
                                    "Siguiente",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
