/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.util.Log
import com.fairphone.spring.launcher.data.model.SwitchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "MomentsSwitchCoordinator"

/** Applies switch positions (Settings debounces them) one at a time, waiting for transitions. */
class MomentsSwitchCoordinator(
    private val wallpaperManager: MomentsWallpaperManager,
    private val session: MomentsHomeSession,
) {

    // Process-wide so the transition timeout outlives the switch activity.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Runs a switch position's action; returns true if it started a wallpaper transition. */
    fun interface Action {
        fun apply(state: SwitchState): Boolean
    }

    private var desired: SwitchState? = null
    private var applied: SwitchState? = null
    private var busyTarget: SwitchState? = null

    // Callbacks of the latest event, from the live activity.
    private var action: Action? = null
    private var onIgnored: (() -> Unit)? = null

    private var busyTimeoutJob: Job? = null
    private var stateCollector: Job? = null

    /** The latest flip turned the switch OFF. */
    val isOffRequested: Boolean
        get() = desired == SwitchState.DISABLED

    /** Records a flip: [action] runs if it changed the position, else [onIgnored]. */
    fun onSwitchEvent(
        state: SwitchState,
        affectsWallpaper: Boolean,
        action: Action,
        onIgnored: () -> Unit,
    ) {
        startCollectingStates()
        if (applied == null) {
            // First event: a running Moments home counts as ON, the wallpaper may have hidden.
            val isOn = wallpaperManager.isShown() || session.isRunning
            applied = if (isOn) SwitchState.ENABLED else SwitchState.DISABLED
        }

        if (affectsWallpaper && state != applied && busyTarget == null) {
            wallpaperManager.sendPrewarmHint()
        }

        desired = state
        this.action = action
        this.onIgnored = onIgnored

        applyDesired()
    }

    private fun applyDesired() {
        val target = desired ?: return
        if (busyTarget != null) {
            // An OFF during an enter the wallpaper already dropped: nothing to wait for.
            val enterDropped = busyTarget == SwitchState.ENABLED &&
                target == SwitchState.DISABLED &&
                wallpaperManager.currentState() == MomentsWallpaperState.HIDDEN
            if (!enterDropped) return
            busyTimeoutJob?.cancel()
            busyTarget = null
        }
        if (target == applied) {
            // A home reopened with OFF applied (e.g. by its own exit) must still exit.
            if (target == SwitchState.DISABLED && session.isRunning) {
                Log.i(TAG, "OFF applied but the Moments home runs: exiting it")
                session.requestExit()
            }
            onIgnored?.invoke()
            clearCallbacks()
            return
        }

        val currentAction = action
        clearCallbacks()
        applied = target
        // Without the Moments wallpaper there is no transition to wait for.
        val startedTransition = (currentAction?.apply(target) ?: false) &&
            wallpaperManager.isMomentsWallpaperActive()
        // An OFF while the wallpaper already hid itself has no transition to wait for.
        val alreadyThere = target == SwitchState.DISABLED &&
            startedTransition && wallpaperManager.currentState() == MomentsWallpaperState.HIDDEN
        if (startedTransition && !alreadyThere) {
            busyTarget = target
            busyTimeoutJob = scope.launch {
                delay(BUSY_TIMEOUT_MS)
                Log.w(TAG, "transition to $busyTarget TIMEOUT, continuing")
                endBusy()
            }
        }
    }

    private fun endBusy() {
        busyTimeoutJob?.cancel()
        busyTarget = null
        // Re-check flips made during the transition, even ones back where they started.
        applyDesired()
    }

    /** Records an OFF whose event never arrived and drops any running transition. */
    fun onSwitchedOffElsewhere() {
        busyTimeoutJob?.cancel()
        busyTarget = null
        desired = SwitchState.DISABLED
        applied = SwitchState.DISABLED
        clearCallbacks()
    }

    private fun clearCallbacks() {
        action = null
        onIgnored = null
    }

    private fun startCollectingStates() {
        if (stateCollector != null) return
        stateCollector = scope.launch {
            wallpaperManager.observeState().collect { state ->
                val target = busyTarget ?: return@collect
                val done = when (target) {
                    // HIDDEN with an OFF waiting: the wallpaper hid itself, CHANGED never comes.
                    SwitchState.ENABLED ->
                        state == MomentsWallpaperState.CHANGED ||
                            state == MomentsWallpaperState.FAILED ||
                            (state == MomentsWallpaperState.HIDDEN && desired == SwitchState.DISABLED)
                    SwitchState.DISABLED -> state == MomentsWallpaperState.HIDDEN
                }
                if (done) {
                    endBusy()
                }
            }
        }
    }

    companion object {
        /** Upper bound for a transition, in case the wallpaper never reports its end. */
        const val BUSY_TIMEOUT_MS = 2500L
    }
}
