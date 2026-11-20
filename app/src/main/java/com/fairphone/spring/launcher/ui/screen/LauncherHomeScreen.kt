/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2025. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fairphone.spring.launcher.data.model.colors
import com.fairphone.spring.launcher.ui.navigation.HomeNavigation
import com.fairphone.spring.launcher.ui.screen.home.HomeScreenViewModel
import com.fairphone.spring.launcher.ui.theme.LocalUseDarkTheme
import com.fairphone.spring.launcher.ui.theme.SpringLauncherTheme
import com.fairphone.spring.launcher.util.usesDarkTheme
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

private const val SHOW_ANIMATION_TIME = 1000L

@Composable
fun LauncherHomeScreen(
    isContentVisible: Boolean,
    isWallpaperAnimationDone: Boolean,
    drawsOwnBackground: Boolean,
    onContentShown: () -> Unit,
    viewModel: HomeScreenViewModel = koinViewModel()
) {
    /*
     * This flag controls the triggering and synchronization of a Compose animation.
    */
    var showEntryAnimation by rememberSaveable { mutableStateOf(true) }

    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val isSystemDark = isSystemInDarkTheme()
    val useDarkTheme =
        screenState?.activeProfile?.colors()?.usesDarkTheme(isSystemDark) ?: isSystemDark

    CompositionLocalProvider(LocalUseDarkTheme provides useDarkTheme) {
        SpringLauncherTheme(darkTheme = useDarkTheme) {
            LaunchedEffect(isWallpaperAnimationDone) {
                if (isWallpaperAnimationDone) {
                    // Wallpaper slide done (or fallback started): show the UI.
                    onContentShown()
                    delay(SHOW_ANIMATION_TIME) // time within the entry animation can run
                    showEntryAnimation = false
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        // Fallback: opaque once the entry animation ran, as before the wallpaper.
                        if (!drawsOwnBackground || showEntryAnimation || !isContentVisible)
                            androidx.compose.ui.graphics.Color.Transparent
                        else MaterialTheme.colorScheme.background
                    )
            ) {
                // Composed hidden early so its costly first frames run before the wallpaper slide.
                HomeNavigation(
                    drawsOwnBackground = drawsOwnBackground,
                    showEntryAnimation = showEntryAnimation,
                    isContentVisible = isContentVisible
                )
            }
        }
    }
}
