/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.activity.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fairphone.spring.launcher.util.MomentsHomeSession
import com.fairphone.spring.launcher.util.MomentsSwitchCoordinator
import com.fairphone.spring.launcher.util.MomentsWallpaperManager
import com.fairphone.spring.launcher.util.MomentsWallpaperState
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MomentsWallpaperViewModel"

/** Visibility of the Moments home UI, which waits for the wallpaper's gradient. */
data class MomentsWallpaperUiState(
    /** The UI cards are shown. */
    val isContentVisible: Boolean = false,
    /** The wallpaper finished sliding the gradient in; the UI may fade in. */
    val isWallpaperAnimationDone: Boolean = false,
    /** Fallback: the app draws its own background instead of the wallpaper. */
    val drawsOwnBackground: Boolean = false,
    /** Fallback background drawn while a return hides the wallpaper (else black shows). */
    val coversWallpaper: Boolean = false,
)

/** One-time actions the Moments home activity performs for [MomentsWallpaperViewModel]. */
sealed interface MomentsWallpaperEvent {
    /** Start the default home (Launcher3) behind this activity; only sent while it is visible. */
    data object LaunchDefaultHome : MomentsWallpaperEvent

    /** Finish the activity: the exit is complete. */
    data object Finish : MomentsWallpaperEvent
}

/** Moments home logic: shows the UI over the gradient (or a fallback) and runs the exit. */
class MomentsWallpaperViewModel(
    private val wallpaperManager: MomentsWallpaperManager,
    private val session: MomentsHomeSession,
    private val switchCoordinator: MomentsSwitchCoordinator,
) : ViewModel() {

    // Decided before the first frame to avoid a transparent fallback window.
    private val _uiState = MutableStateFlow(
        MomentsWallpaperUiState(drawsOwnBackground = !wallpaperManager.isMomentsWallpaperActive())
    )
    val uiState: StateFlow<MomentsWallpaperUiState> = _uiState.asStateFlow()

    private val _events = Channel<MomentsWallpaperEvent>(Channel.BUFFERED)
    val events: Flow<MomentsWallpaperEvent> = _events.receiveAsFlow()

    private var waitingForDisabled = false
    private var waitingForHidden = false

    /** True from [executeExit] until finish, so a resume doesn't show the gradient again. */
    private var isExiting = false
    private var exitJob: Job? = null
    private var replyTimeoutJob: Job? = null
    private var coverJob: Job? = null

    private val exitRequest: () -> Unit = ::requestExit

    init {
        session.attach(exitRequest)
        viewModelScope.launch {
            wallpaperManager.observeState().collect(::onWallpaperState)
        }
    }

    /** The home started (true) or stopped (false), as the switch flow needs to know. */
    fun onVisibilityChanged(isVisible: Boolean) {
        session.isVisible = isVisible
    }

    /** Whether the switch turned OFF since the last ON. */
    fun isExitInProgress(): Boolean = waitingForDisabled || waitingForHidden || isExiting

    /** Called on every resume; returns true if the activity must send ON ([showWallpaper]). */
    fun onResumed(isFinishing: Boolean, holdsHomeRole: Boolean): Boolean {
        if (!canShowWallpaper(isFinishing, holdsHomeRole)) {
            return false
        }
        if (wallpaperManager.currentState() == MomentsWallpaperState.CHANGED) {
            _uiState.update { it.copy(isContentVisible = true, isWallpaperAnimationDone = true) }
        }
        return true
    }

    /** The switch turned ON again, possibly during an exit: cancel it and sync the UI. */
    fun onNewIntent() {
        exitJob?.cancel()
        exitJob = null
        waitingForDisabled = false
        waitingForHidden = false
        isExiting = false
        val shown = wallpaperManager.currentState() == MomentsWallpaperState.CHANGED
        _uiState.update {
            it.copy(
                isContentVisible = shown,
                isWallpaperAnimationDone = shown,
                // Keep the background of a UI still on screen.
                drawsOwnBackground = if (shown) it.drawsOwnBackground
                else !wallpaperManager.isMomentsWallpaperActive(),
            )
        }
    }

    /** Whether ON may be sent now; checked on resume and again right before sending. */
    fun canShowWallpaper(isFinishing: Boolean, holdsHomeRole: Boolean): Boolean {
        if (isExitInProgress() || isFinishing) {
            return false
        }
        if (!holdsHomeRole) {
            // The home role is held only while the switch is ON.
            if (switchCoordinator.isOffRequested) {
                // The OFF arrived: its action runs the exit.
                return false
            }
            // The OFF event was lost during fast flips.
            Log.i(TAG, "Moments home without the home role: the switch is OFF, exiting")
            switchCoordinator.onSwitchedOffElsewhere()
            requestExit()
            return false
        }
        return true
    }

    /** Back to the shown Moments home: draws the fallback background until [uncoverWallpaper]. */
    fun onReturningToHome() {
        if (isExitInProgress() || _uiState.value.drawsOwnBackground) return
        // Not before its UI was shown (e.g. behind the keyguard), or its entry plays on unlock.
        if (!_uiState.value.isContentVisible) return
        if (wallpaperManager.currentState() != MomentsWallpaperState.CHANGED) return
        _uiState.update { it.copy(coversWallpaper = true) }
        coverJob?.cancel()
        coverJob = viewModelScope.launch {
            delay(COVER_TIMEOUT_MS)
            uncoverWallpaper()
        }
    }

    /** The home's enter transition ended or it stopped: the wallpaper shows again. */
    fun uncoverWallpaper() {
        coverJob?.cancel()
        coverJob = null
        if (_uiState.value.coversWallpaper) {
            _uiState.update { it.copy(coversWallpaper = false) }
        }
    }

    /** The UI faded in after the gradient. Ignored once the exit started. */
    fun onContentShown() {
        if (isExitInProgress()) return
        _uiState.update { it.copy(isContentVisible = true) }
    }

    /** Sends the ON signal with the active profile's colors. */
    fun showWallpaper() {
        if (!wallpaperManager.isMomentsWallpaperActive()) {
            showContentWithOwnBackground("Moments wallpaper not active")
            return
        }
        replyTimeoutJob?.cancel()
        replyTimeoutJob = viewModelScope.launch {
            delay(WALLPAPER_REPLY_TIMEOUT_MS)
            if (!isExitInProgress() && !_uiState.value.isWallpaperAnimationDone) {
                showContentWithOwnBackground("no reply from the wallpaper after ${WALLPAPER_REPLY_TIMEOUT_MS}ms")
            }
        }
        wallpaperManager.showActiveProfile()
    }

    /** Hides the UI and gradient, then exits on DISABLED or timeout; ignored if already exiting. */
    fun requestExit() {
        if (isExitInProgress()) {
            return
        }
        exitJob?.cancel()
        replyTimeoutJob?.cancel()
        coverJob?.cancel()
        // Keep the fallback background to avoid flashing the user's wallpaper.
        _uiState.update { MomentsWallpaperUiState(drawsOwnBackground = it.drawsOwnBackground) }
        wallpaperManager.hide()
        if (!wallpaperManager.isMomentsWallpaperActive()) {
            executeExit()
            return
        }
        waitingForDisabled = true
        exitJob = viewModelScope.launch {
            delay(STATE_DISABLED_TIMEOUT_MS)
            if (waitingForDisabled) {
                executeExit()
            }
        }
    }

    private fun onWallpaperState(state: MomentsWallpaperState) {
        when (state) {
            // A late duplicate notification must not bring the UI back during the exit.
            MomentsWallpaperState.CHANGED -> if (!isExitInProgress()) {
                replyTimeoutJob?.cancel()
                // A fallback on screen stays until the next entry.
                _uiState.update { it.copy(isWallpaperAnimationDone = true) }
            }
            MomentsWallpaperState.FAILED -> if (!isExitInProgress()) {
                showContentWithOwnBackground("the wallpaper failed to draw the gradient")
            }
            MomentsWallpaperState.DISABLED -> {
                replyTimeoutJob?.cancel()
                _uiState.update { it.copy(isWallpaperAnimationDone = false) }
                if (waitingForDisabled) {
                    waitForWallpaperHidden()
                } else {
                    // Not our exit: only hide the UI.
                    _uiState.update { it.copy(isContentVisible = false) }
                }
            }
            MomentsWallpaperState.HIDDEN -> {
                replyTimeoutJob?.cancel()
                _uiState.update { it.copy(isWallpaperAnimationDone = false) }
                if (waitingForDisabled || waitingForHidden) {
                    executeExit()
                } else {
                    _uiState.update { it.copy(isContentVisible = false) }
                }
            }
        }
    }

    /** Fallback: the app draws its own gradient background and the UI fades in at once. */
    private fun showContentWithOwnBackground(reason: String) {
        replyTimeoutJob?.cancel()
        if (!_uiState.value.drawsOwnBackground || !_uiState.value.isWallpaperAnimationDone) {
            Log.i(TAG, "FALLBACK: $reason, the app draws its own gradient background")
        }
        _uiState.update { it.copy(isWallpaperAnimationDone = true, drawsOwnBackground = true) }
    }

    private fun waitForWallpaperHidden() {
        waitingForDisabled = false
        waitingForHidden = true
        isExiting = true
        _uiState.update { it.copy(isContentVisible = false) }
        exitJob?.cancel()
        exitJob = viewModelScope.launch {
            delay(STATE_HIDDEN_TIMEOUT_MS)
            if (waitingForHidden) {
                executeExit()
            }
        }
    }

    private fun executeExit() {
        // The UI already faded out while the wallpaper slid the gradient out: no need to wait.
        val uiAlreadyHidden = waitingForHidden
        waitingForDisabled = false
        waitingForHidden = false
        isExiting = true
        exitJob?.cancel()
        _uiState.update { it.copy(isContentVisible = false) }
        // Fallback: let the background shrink before Launcher3 opens.
        val fallback = _uiState.value.drawsOwnBackground && !uiAlreadyHidden
        if (!fallback) launchDefaultHome()
        exitJob = viewModelScope.launch {
            delay(
                when {
                    uiAlreadyHidden -> 0L
                    fallback -> FALLBACK_EXIT_MS
                    else -> UI_FADE_OUT_MS
                }
            )
            if (fallback) launchDefaultHome()
            session.detach(exitRequest)
            _events.send(MomentsWallpaperEvent.Finish)
        }
    }

    /** When stopped, the user is in another app: the exit only finishes. */
    private fun launchDefaultHome() {
        if (session.isVisible) _events.trySend(MomentsWallpaperEvent.LaunchDefaultHome)
    }

    override fun onCleared() {
        session.detach(exitRequest)
    }

    companion object {
        /** Without DISABLED by then, the wallpaper had nothing to hide. */
        const val STATE_DISABLED_TIMEOUT_MS = 500L

        /** Fallback if HIDDEN never arrives: the wallpaper's longest hide (3 s) plus a margin. */
        const val STATE_HIDDEN_TIMEOUT_MS = 3500L

        /** Fallback if a show gets no reply: as [STATE_HIDDEN_TIMEOUT_MS]. */
        const val WALLPAPER_REPLY_TIMEOUT_MS = 3500L

        /** Duration of the UI's fade-out when the exit didn't wait for the wallpaper. */
        const val UI_FADE_OUT_MS = 200L

        /** Fallback background shrink (ENTER_EXIT_DURATION) before Launcher3 opens. */
        const val FALLBACK_EXIT_MS = 400L

        /** Uncovers the wallpaper if the enter transition's end is never reported. */
        const val COVER_TIMEOUT_MS = 1000L
    }
}
