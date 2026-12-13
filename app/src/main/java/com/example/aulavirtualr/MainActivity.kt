package com.example.aulavirtualr

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.ui.navigation.AppNavigation
import com.example.aulavirtualr.ui.theme.AulaVirtualRTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(RepositoryProvider.themeMode()) }
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            AulaVirtualRTheme(darkTheme = darkTheme) {
                AppNavigation(
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        RepositoryProvider.setThemeMode(mode)
                    }
                )
            }
        }
    }
}
