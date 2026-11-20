/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2025. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.activity.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fairphone.spring.launcher.data.model.SwitchState
import com.fairphone.spring.launcher.data.model.protos.LauncherProfile
import com.fairphone.spring.launcher.domain.usecase.ToggleDndUseCase
import com.fairphone.spring.launcher.domain.usecase.profile.BootstrapSpringLauncherUseCase
import com.fairphone.spring.launcher.domain.usecase.profile.GetActiveProfileUseCase
import com.fairphone.spring.launcher.util.MomentsHomeSession
import com.fairphone.spring.launcher.util.MomentsSwitchCoordinator
import com.fairphone.spring.launcher.util.MomentsSwitchHandler
import com.fairphone.spring.launcher.util.MomentsWallpaperManager
import com.fairphone.spring.launcher.util.isDoNotDisturbAccessGranted
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SwitchStateChangeViewModel(
    private val getActiveProfileUseCase: GetActiveProfileUseCase,
    private val toggleDndUseCase: ToggleDndUseCase,
    private val bootstrapSpringLauncherUseCase: BootstrapSpringLauncherUseCase,
    private val momentsWallpaperManager: MomentsWallpaperManager,
    private val switchCoordinator: MomentsSwitchCoordinator,
    private val session: MomentsHomeSession,
) : ViewModel() {

    val activeProfile: StateFlow<LauncherProfile?> =
        getActiveProfileUseCase.execute(Unit)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** Applies a switch position; returns whether to show the overlay (never over Moments). */
    internal fun onSwitchEvent(
        state: SwitchState,
        overlayRequested: Boolean,
        handler: MomentsSwitchHandler,
    ): Boolean {
        val isOverlayCase = overlayRequested && !session.isVisible
        // Same rule as performSwitchAction().
        val affectsWallpaper = !isOverlayCase || handler.isDeviceLocked() ||
            (state == SwitchState.DISABLED && session.isRunning)
        switchCoordinator.onSwitchEvent(
            state = state,
            affectsWallpaper = affectsWallpaper,
            action = { settled -> performSwitchAction(settled, isOverlayCase, handler) },
            onIgnored = { if (!isOverlayCase) handler.finishAction() },
        )
        return isOverlayCase
    }

    /** Runs the [state]'s action; returns true if it started a wallpaper transition. */
    private fun performSwitchAction(
        state: SwitchState,
        isOverlayCase: Boolean,
        handler: MomentsSwitchHandler,
    ): Boolean {
        handleDnd(state)

        // Skip the wallpaper in the overlay case, unless on the lock screen.
        val isLocked = handler.isDeviceLocked()
        val touchesWallpaper = !isOverlayCase || isLocked
        // Unlocked ON: the home sends ON itself once its window is shown.
        val homeSendsOn = state == SwitchState.ENABLED && !isOverlayCase && !isLocked
        if (touchesWallpaper && !homeSendsOn) {
            handleLockscreenWallpaper(state)
        }

        val homeRunning = session.isRunning
        handler.cancelPendingHomeStart()
        when (state) {
            // When locked, start the home behind the keyguard, even in the overlay case.
            SwitchState.ENABLED -> if (isLocked) {
                handler.startHomeWhenLocked(finishWhenCovered = !isOverlayCase)
                return touchesWallpaper
            } else if (!isOverlayCase) {
                handler.startHome()
            }

            SwitchState.DISABLED -> session.requestExit()
        }
        if (!isOverlayCase) handler.finishAction()
        // Exiting a running home hides the wallpaper too.
        return touchesWallpaper || (state == SwitchState.DISABLED && homeRunning)
    }

    private fun handleDnd(switchState: SwitchState) = viewModelScope.launch {
        val enableDnd = when (switchState) {
            SwitchState.ENABLED -> true
            SwitchState.DISABLED -> false
        }
        bootstrapSpringLauncherUseCase.execute(Unit)
        toggleDndUseCase.execute(enableDnd)
    }

    /** Shows or hides the Moments wallpaper gradient as soon as the switch settles. */
    private fun handleLockscreenWallpaper(switchState: SwitchState) {
        when (switchState) {
            SwitchState.ENABLED -> momentsWallpaperManager.showActiveProfile()
            SwitchState.DISABLED -> momentsWallpaperManager.hide()
        }
    }

    fun isDndPermissionGranted(context: Context): Boolean {
        return context.isDoNotDisturbAccessGranted()
    }
}
