package com.example.aulavirtualr

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.aulavirtualr.ui.navigation.AppNavigation
import com.example.aulavirtualr.ui.theme.AulaVirtualRTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AulaVirtualRTheme {
                AppNavigation()
            }
        }
    }
}
