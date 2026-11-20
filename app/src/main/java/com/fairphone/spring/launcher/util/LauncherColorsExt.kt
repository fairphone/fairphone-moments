/*
 * Copyright (C) 2025-2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2025. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.fairphone.spring.launcher.data.model.LauncherColors
import com.fairphone.spring.launcher.ui.theme.LocalUseDarkTheme
import com.fairphone.spring.launcher.ui.theme.modeButtonColorStaticDarkWallpaper
import com.fairphone.spring.launcher.ui.theme.onBackgroundDark
import com.fairphone.spring.launcher.ui.theme.onBackgroundLight

fun LauncherColors.areStaticColors(): Boolean =
            this == LauncherColors.Black ||
            this == LauncherColors.White ||
            this == LauncherColors.Green ||
            this == LauncherColors.Blue

/** Static profiles force a theme (only White is light), others follow the system. */
fun LauncherColors.usesDarkTheme(isSystemInDarkTheme: Boolean): Boolean = when {
    this == LauncherColors.White -> false
    areStaticColors() -> true
    else -> isSystemInDarkTheme
}

@Composable
fun LauncherColors.getButtonContainerColor(): Color {
    val isDark = LocalUseDarkTheme.current
    return if (areStaticColors() && isDark) {
        modeButtonColorStaticDarkWallpaper
    } else {
        MaterialTheme.colorScheme.surface
    }
}

/** The Moments text color (onBackground) as ARGB, for use outside Compose. */
fun LauncherColors.getMomentsTextColor(context: Context): Int =
    if (usesDarkTheme(context.isSystemInDarkTheme())) {
        onBackgroundDark.toArgb()
    } else {
        onBackgroundLight.toArgb()
    }

/** Background the wallpaper draws behind the gradient, as an ARGB long. */
fun LauncherColors.getMomentsBackgroundColor(context: Context): Long = when {
    areStaticColors() -> rightColor
    context.isSystemInDarkTheme() -> MomentsProtocol.BACKGROUND_DARK
    else -> MomentsProtocol.BACKGROUND_LIGHT
}
