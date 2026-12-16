package com.example.aulavirtualr.ui.screens.courses

import com.example.aulavirtualr.ui.navigation.AulaBackButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.ui.components.CourseCard
import com.example.aulavirtualr.ui.components.EmptyState

@Composable
fun CoursesScreen(onBack: () -> Unit, onCourseClick: (String) -> Unit) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()

    LaunchedEffect(Unit) {
        RepositoryProvider.dashboard.refresh()
    }

    val courses = dashboard.courses
    val loading = dashboard.loading
    val error = dashboard.error

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    AulaBackButton(onBack)
                    Text(
                        text = "Mis cursos",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "Periodo ${RepositoryProvider.period()} · ${courses.size} cursos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (loading && courses.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        if (error != null) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Warning,
                    title = "No se pudieron cargar los cursos",
                    message = error
                )
            }
        }

        if (!loading && error == null && courses.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.School,
                    title = "Sin cursos",
                    message = "No se encontraron cursos para el periodo actual."
                )
            }
        }

        items(courses) { course ->
            CourseCard(
                course = course,
                onClick = { onCourseClick(course.id) }
            )
        }
    }
}
