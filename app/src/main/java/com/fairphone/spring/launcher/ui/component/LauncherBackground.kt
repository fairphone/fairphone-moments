/*
 * Copyright (C) 2025 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2025. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.ui.component

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.ExperimentalAnimationSpecApi
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fairphone.spring.launcher.data.model.LauncherColors
import com.fairphone.spring.launcher.data.model.Preset
import com.fairphone.spring.launcher.ui.FP6Preview
import com.fairphone.spring.launcher.util.areStaticColors
import kotlinx.coroutines.delay

/**
 * FP6 specs:
 *
 * width: 1116 px
 * height: 2484 px
 *
 * pixel per dp = 3
 *
 * width: 372.0.dp dp
 * height: 828.0.dp dp
 *
 * General Information
 * Frame Rate: 120 fps
 * Conversion: 1 second = 120 frames
 * Standard transition duration: 0.133s (16 frames)
 * For elements with gradual position changes, timing varies as per keyframes.
 */

/** Fade-out of the app's gradient when the Moments wallpaper takes over from it. */
private const val GRADIENT_FADE_OUT_MS = 250

enum class AnimationState {
    START, END
}

@OptIn(ExperimentalAnimationSpecApi::class)
@Composable
fun LauncherBackground(
    modifier: Modifier = Modifier,
    colors: LauncherColors,
    drawGradient: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    // Plays its entry only if drawn from the start; drawn later (on a return), it shows at rest.
    val animateEntry = remember { drawGradient }
    // Shown at once, faded out when the wallpaper takes over so any color difference blends.
    val fadeOutAlpha by animateFloatAsState(
        targetValue = if (drawGradient) 1f else 0f,
        animationSpec = if (drawGradient) snap() else tween(GRADIENT_FADE_OUT_MS),
        label = "gradient alpha",
    )
    // The animated value reaches 1 a frame late: use 1 directly while drawn.
    val gradientAlpha = if (drawGradient) 1f else fadeOutAlpha
    Box(modifier = modifier.fillMaxSize()) {
        // Under the content, so toggling it keeps the content's state; else the wallpaper draws it.
        if (gradientAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = gradientAlpha }
                    // With its background, which the screen drops at once when fading out.
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (colors.areStaticColors()) {
                    StaticBackground(colors = colors)
                } else {
                    AnimatedBackground(colors = colors, animateEntry = animateEntry)
                }
            }
        }
        content()
    }
}

@OptIn(ExperimentalAnimationSpecApi::class)
@Composable
fun AnimatedBackground(
    modifier: Modifier = Modifier,
    colors: LauncherColors,
    /** False: the blobs start at rest instead of sliding in. */
    animateEntry: Boolean = true,
) {
    var animationState by remember {
        mutableStateOf(if (animateEntry) AnimationState.START else AnimationState.END)
    }
    val transition = updateTransition(targetState = animationState, label = "bg anim")
    LaunchedEffect(transition) {
        delay(100)
        animationState = AnimationState.END
    }

    val correctionX = 186.dp
    val correctionY = 500.dp

    Box(modifier = modifier.fillMaxSize()) {
        val offsetAnimationSpec = remember {
            tween<Dp>(
                durationMillis = 800,
                easing = EaseOutCubic,
            )
        }
        val leftBlobXDp by transition.animateDp(
            targetValueByState = { state ->
                when (state) {
                    AnimationState.START -> -250.dp - correctionX
                    AnimationState.END -> -70.dp - correctionX
                }
            },
            transitionSpec = {
                offsetAnimationSpec
            }
        )
        val leftBlobYDp by transition.animateDp(
            targetValueByState = { state ->
                when (state) {
                    AnimationState.START -> 826.dp - correctionY
                    AnimationState.END -> 826.dp - correctionY
                }
            },
            transitionSpec = {
                offsetAnimationSpec
            }
        )
        val rightBlobXDp by transition.animateDp(
            targetValueByState = { state ->
                when (state) {
                    AnimationState.START -> 630.dp - correctionX
                    AnimationState.END -> 450.dp - correctionX
                }
            },
            transitionSpec = {
                offsetAnimationSpec
            }
        )
        val rightBlobYDp by transition.animateDp(
            targetValueByState = { state ->
                when (state) {
                    AnimationState.START -> 828.dp - correctionY
                    AnimationState.END -> 828.dp - correctionY
                }
            },
            transitionSpec = {
                offsetAnimationSpec
            }
        )

        val isDarkMode = isSystemInDarkTheme()
        val background = MaterialTheme.colorScheme.background.toArgb()
        val blobs = remember { SmoothBlobs() }
        DisposableEffect(blobs) {
            onDispose { blobs.release() }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                // The offsets are read only here, so the slide redraws without recomposing.
                .drawBehind {
                    blobs.draw(
                        canvas = drawContext.canvas.nativeCanvas,
                        width = size.width.toInt(),
                        height = size.height.toInt(),
                        density = density,
                        isDarkMode = isDarkMode,
                        background = background,
                        leftColor = colors.leftColor.toInt(),
                        rightColor = colors.rightColor.toInt(),
                        left = BlobPlacement(leftBlobXDp.toPx(), leftBlobYDp.toPx()),
                        right = BlobPlacement(rightBlobXDp.toPx(), rightBlobYDp.toPx()),
                    )
                }
        )
    }
}

@Composable
fun StaticBackground(
    colors: LauncherColors,
    modifier: Modifier = Modifier,
) {
    val overlayGradient = Brush.verticalGradient(
        colors = listOf(
            Color(colors.leftColor),
            Color(colors.rightColor)
        )
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(brush = overlayGradient)
    )
}

@Composable
@FP6Preview
fun AnimatedBackground_Preview() {
    LauncherBackground(
        colors = Preset.Custom.colors,
    )
}
