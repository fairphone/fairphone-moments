/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.ui.animations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.fairphone.spring.launcher.ui.navigation.ENTER_EXIT_DURATION
import com.fairphone.spring.launcher.ui.navigation.FADE_IN_DURATION

/** Enter transition: fade in over the wallpaper, or expand the own background in the fallback. */
internal fun homeEnterTransition(drawsOwnBackground: Boolean, showEntryAnimation: Boolean) =
    if (drawsOwnBackground && showEntryAnimation) {
        expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = tween(durationMillis = ENTER_EXIT_DURATION)
        )
    } else if (!drawsOwnBackground) {
        fadeIn(animationSpec = tween(MOMENTS_FADE_IN_DURATION, easing = FastOutSlowInEasing))
    } else {
        fadeIn(animationSpec = tween(FADE_IN_DURATION))
    }

/** Matches the wallpaper's CROSSFADE_DURATION_MS. */
private const val MOMENTS_FADE_IN_DURATION = 600

/** Exit transition matching [homeEnterTransition]. */
internal fun homeExitTransition(drawsOwnBackground: Boolean) =
    if (drawsOwnBackground) {
        shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = tween(durationMillis = ENTER_EXIT_DURATION)
        )
    } else {
        fadeOut(animationSpec = tween(FADE_IN_DURATION))
    }

/** Opaque background in the fallback only. */
@Composable
internal fun Modifier.launcherBackground(drawsOwnBackground: Boolean): Modifier =
    if (drawsOwnBackground) {
        background(MaterialTheme.colorScheme.background)
    } else {
        fillMaxSize()
    }
