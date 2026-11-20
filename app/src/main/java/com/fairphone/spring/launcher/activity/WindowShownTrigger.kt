/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.activity

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs a requested action once the activity's window is on screen and has settled: [SETTLE_MS]
 * after its first frame (~50 ms after onResume) or the end of its enter animation, whichever
 * comes first, or after [MAX_WAIT_MS].
 *
 * The Moments home sends the wallpaper's ON signal this way, so the slide-in plays over its
 * empty, transparent window instead of over Launcher3 or the previous app, mirroring the exit.
 * Waiting until the window's first frames are done keeps them from slowing the slide down.
 *
 * Keeps no reference to the activity: it is passed per call, and a pending action is dropped
 * once it runs. The activity forwards [onEnterAnimationComplete] and [onStop].
 */
internal class WindowShownTrigger {
    /** True once the enter animation of the window finished, until onStop. */
    private var windowShown = false
    private var pendingAction: (() -> Unit)? = null
    private var settleJob: Job? = null
    private var fallbackJob: Job? = null

    /** Runs [onShown] now if the window is already on screen, otherwise once it appears. */
    fun request(activity: ComponentActivity, onShown: () -> Unit) {
        if (windowShown) {
            onShown()
            return
        }
        pendingAction = onShown
        val scope = activity.lifecycleScope
        val decorView = activity.window.decorView
        decorView.viewTreeObserver.registerFrameCommitCallback { settleThenRun(scope) }
        // Make sure a frame is drawn even if nothing else invalidates the window.
        decorView.invalidate()
        fallbackJob?.cancel()
        fallbackJob = scope.launch {
            delay(MAX_WAIT_MS)
            runPending()
        }
    }

    fun onEnterAnimationComplete(activity: ComponentActivity) {
        windowShown = true
        settleThenRun(activity.lifecycleScope)
    }

    fun onStop() {
        windowShown = false
    }

    /** The window is on screen: runs a pending request once its first frames are done. */
    private fun settleThenRun(scope: CoroutineScope) {
        if (pendingAction == null || settleJob?.isActive == true) return
        settleJob = scope.launch {
            delay(SETTLE_MS)
            runPending()
        }
    }

    /** Runs a pending request once, from whichever trigger comes first. */
    private fun runPending() {
        val action = pendingAction ?: return
        pendingAction = null
        settleJob?.cancel()
        fallbackJob?.cancel()
        action()
    }

    private companion object {
        /** After the window appears, the time its first frames take; measured on FP6. */
        const val SETTLE_MS = 100L

        /** Fallback if no frame commit is reported; normally the first frame comes much earlier. */
        const val MAX_WAIT_MS = 100L + SETTLE_MS
    }
}
