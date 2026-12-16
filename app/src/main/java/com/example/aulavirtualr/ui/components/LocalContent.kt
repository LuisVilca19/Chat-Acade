package com.example.aulavirtualr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.aulavirtualr.data.RepositoryProvider
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalContent(modifier: Modifier, refreshable: Boolean, content: @Composable () -> Unit) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()
    val online by RepositoryProvider.online.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (RepositoryProvider.local != null && RepositoryProvider.isLoggedIn()) RepositoryProvider.dashboard.refresh()
    }
    LaunchedEffect(online) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
            if (online && RepositoryProvider.local != null && RepositoryProvider.isLoggedIn()) {
                RepositoryProvider.dashboard.refresh()
            }
        }
    }
    Column(modifier.fillMaxSize()) {
        if (RepositoryProvider.local != null && (!online || dashboard.stale)) {
            val minutes = ((now - dashboard.updated) / 60_000).coerceAtLeast(0)
            val age = if (dashboard.updated == 0L) "" else if (minutes == 0L) " · Agenda actualizada hace instantes"
                else " · Agenda actualizada hace $minutes min"
            Text((if (online) "Sincronización incompleta" else "Sin conexión") + age,
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (refreshable) {
            PullToRefreshBox(
                isRefreshing = dashboard.manual,
                onRefresh = { if (online && !dashboard.manual) RepositoryProvider.dashboard.refresh(force = true) },
                modifier = Modifier.fillMaxSize()
            ) { content() }
        } else content()
    }
}
