package com.example.aulavirtualr.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.aulavirtualr.R
import com.example.aulavirtualr.ui.theme.LocalDarkTheme
import kotlinx.coroutines.delay

/**
 * Fondo decorativo del chat vacío. Va y vuelve en bucle, con una respiración
 * suave de opacidad; arranca cada vez que se muestra el estado vacío.
 */
@Composable
fun AssistantBackgroundLottie(modifier: Modifier = Modifier) {
    val isDark = LocalDarkTheme.current
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(
            if (isDark) R.raw.background2_dark else R.raw.background2_light
        )
    )
    val transition = rememberInfiniteTransition(label = "assistantBackground")
    val backgroundAlpha by transition.animateFloat(
        initialValue = if (isDark) 0.08f else 0.11f,
        targetValue = if (isDark) 0.16f else 0.21f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "assistantBackgroundAlpha"
    )
    val animation = animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        reverseOnRepeat = true,
        speed = 0.5f
    )
    LottieAnimation(
        composition = composition,
        progress = { animation.progress },
        modifier = modifier.alpha(backgroundAlpha)
    )
}

/** Indicador compacto de "la IA está trabajando". */
@Composable
fun WorkingLottie(modifier: Modifier = Modifier) {
    val isDark = LocalDarkTheme.current
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(
            if (isDark) R.raw.loading_dark else R.raw.loading_light
        )
    )
    LottieAnimation(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        modifier = modifier
    )
}

/**
 * Confeti de una sola pasada para celebrar una entrega. No consume toques:
 * es una capa dibujada, sin clickable ni pointerInput.
 */
@Composable
fun ConfettiOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    val isDark = LocalDarkTheme.current
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(
            if (isDark) R.raw.confetti_dark else R.raw.confetti_light
        )
    )
    val animation = animateLottieCompositionAsState(
        composition = composition,
        iterations = 1
    )
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(composition) {
        if (composition != null) started = true
    }
    LaunchedEffect(started, animation.isAtEnd) {
        if (started && animation.isAtEnd) onFinished()
    }
    // Respaldo por si la composición no llega a cargar.
    LaunchedEffect(visible) {
        delay(6_000)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(609f / 812f)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.BottomCenter
    ) {
        LottieAnimation(
            composition = composition,
            progress = { animation.progress },
            modifier = Modifier.fillMaxSize()
        )
    }
}
