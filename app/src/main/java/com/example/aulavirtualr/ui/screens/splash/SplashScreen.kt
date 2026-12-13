package com.example.aulavirtualr.ui.screens.splash

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.aulavirtualr.ui.theme.UnamBlueDeep
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.aulavirtualr.R
import com.example.aulavirtualr.data.RepositoryProvider
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.logo_intro_animation)
    )
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1
    )

    var soundPlayed by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val player = remember {
        runCatching { MediaPlayer.create(context, R.raw.entry_chime) }.getOrNull()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { player?.release() }
        }
    }

    LaunchedEffect(composition) {
        if (composition == null) return@LaunchedEffect

        snapshotFlow { progress }.collect { value ->
            if (!soundPlayed && value >= 0.28f) {
                soundPlayed = true
                if (RepositoryProvider.entrySoundEnabled() && canPlaySound(context)) {
                    runCatching {
                        player?.seekTo(0)
                        player?.setVolume(0.7f, 0.7f)
                        player?.start()
                    }
                }
            }

            if (value >= 0.99f && !finished) {
                finished = true
                onFinished()
            }
        }
    }

    // Respaldo por si el Lottie no puede cargar.
    LaunchedEffect(Unit) {
        delay(2_500)
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(UnamBlueDeep),
        contentAlignment = Alignment.Center
    ) {
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier
                .size(300.dp)
                .aspectRatio(1f)
        )
    }
}

private fun canPlaySound(context: Context): Boolean = try {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
        false
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.currentInterruptionFilter ==
            NotificationManager.INTERRUPTION_FILTER_ALL
    } else {
        true
    }
} catch (_: Exception) {
    false
}
