/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.app.KeyguardManager
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner

/**
 * The window and activity side of a settled switch position, for `SwitchStateChangeActivity`:
 * starts the Moments home and finishes the switch activity. `SwitchStateChangeViewModel`
 * decides what to do and calls it; this class holds no ViewModel.
 */
internal class MomentsSwitchHandler(
    private val activity: ComponentActivity,
    private val pendingHomeStart: PendingHomeStart,
    private val onActionDone: () -> Unit,
) {

    private val mainHandler = Handler(Looper.getMainLooper())

    init {
        // Run a pending home start once the keyguard is gone, avoiding a black frame.
        activity.window.decorView.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) pendingHomeStart.run()
        }
    }

    fun isDeviceLocked(): Boolean =
        activity.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    /** The switch action is complete: finishes the switch activity. */
    fun finishAction() {
        onActionDone()
    }

    /** A new switch event cancels a pending home start, also from a recreated activity. */
    fun cancelPendingHomeStart() {
        pendingHomeStart.cancel()
    }

    /** Without a window animation, which would slow down the wallpaper's slide. */
    fun startHome() {
        activity.startHomeActivity(activity.packageName, Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }

    /**
     * Starts the home behind the keyguard after the wallpaper's slide (it stalls otherwise),
     * showing the wallpaper meanwhile; with [finishWhenCovered], then finishes the activity.
     */
    fun startHomeWhenLocked(finishWhenCovered: Boolean) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        pendingHomeStart.schedule(LOCKED_HOME_START_DELAY_MS) {
            startHome()
            if (finishWhenCovered) finishOnceCovered()
        }
    }

    /** Finishes the activity once the home covers it, so the wallpaper stays shown meanwhile. */
    private fun finishOnceCovered() {
        val lifecycle = activity.lifecycle
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            onActionDone()
            return
        }
        var done = false
        val finish = {
            if (!done) {
                done = true
                onActionDone()
            }
        }
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                lifecycle.removeObserver(this)
                finish()
            }
        })
        mainHandler.postDelayed(finish, COVERED_TIMEOUT_MS)
    }

    private companion object {
        /** Slide (300 ms) plus blobs (100 ms delay + 800 ms) and a margin. */
        const val LOCKED_HOME_START_DELAY_MS = 1_200L

        /** In case the home never covers the activity (e.g. it failed to start). */
        const val COVERED_TIMEOUT_MS = 1_000L
    }
}
