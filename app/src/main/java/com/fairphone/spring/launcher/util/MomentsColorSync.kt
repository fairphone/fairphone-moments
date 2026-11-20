/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import com.fairphone.spring.launcher.data.model.colors
import com.fairphone.spring.launcher.domain.usecase.profile.GetActiveProfileUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Recolors the Moments gradient when the active profile's colors or the system theme change. */
class MomentsColorSync(
    context: Context,
    getActiveProfileUseCase: GetActiveProfileUseCase,
    wallpaperManager: MomentsWallpaperManager,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        val profileColors = getActiveProfileUseCase.execute(Unit)
            .map { it.colors() }
            .distinctUntilChanged()
        scope.launch {
            combine(profileColors, systemDarkTheme()) { colors, _ -> colors }
                .collect { wallpaperManager.updateColors(it) }
        }
    }

    private fun systemDarkTheme() = callbackFlow {
        val callbacks = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                trySend(
                    (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                        Configuration.UI_MODE_NIGHT_YES
                )
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        }
        trySend(appContext.isSystemInDarkTheme())
        appContext.registerComponentCallbacks(callbacks)
        awaitClose { appContext.unregisterComponentCallbacks(callbacks) }
    }.distinctUntilChanged()
}
