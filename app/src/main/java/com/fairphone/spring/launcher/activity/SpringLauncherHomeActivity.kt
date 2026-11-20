/*
 * Copyright (C) 2025 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2025. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.activity

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.window.OnBackInvokedCallback
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.fairphone.spring.launcher.activity.viewmodel.MomentsWallpaperEvent
import com.fairphone.spring.launcher.activity.viewmodel.MomentsWallpaperViewModel
import com.fairphone.spring.launcher.ui.screen.LauncherHomeScreen
import com.fairphone.spring.launcher.util.holdsHomeRole
import com.fairphone.spring.launcher.util.startHomeActivity
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * The Moments home. Its window is transparent: the Moments wallpaper draws the gradient behind
 * the UI. The wallpaper protocol and the exit run in [MomentsWallpaperViewModel].
 */
class SpringLauncherHomeActivity : ComponentActivity() {

    private val viewModel: MomentsWallpaperViewModel by viewModel()

    private val wallpaperTrigger = WindowShownTrigger()

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Transparent, not translucent: a translucent window would let activities behind it
        // (e.g. Launcher3) show through instead of the wallpaper.
        window.setBackgroundDrawableResource(android.R.color.transparent)
        // Recreated (e.g. a theme change while in another app): back like on a restart.
        if (savedInstanceState != null) viewModel.onReturningToHome()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LauncherHomeScreen(
                isContentVisible = uiState.isContentVisible,
                isWallpaperAnimationDone = uiState.isWallpaperAnimationDone,
                // The fallback stands in for the wallpaper the system hides on a return.
                drawsOwnBackground = uiState.drawsOwnBackground || uiState.coversWallpaper,
                onContentShown = viewModel::onContentShown,
            )
        }

        collectWallpaperEvents()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.onNewIntent()
        requestShowWallpaper()
    }

    override fun onRestart() {
        super.onRestart()
        // Not on unlock: the wallpaper stays shown, and the fallback would delay the first frame.
        if (!getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            viewModel.onReturningToHome()
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onVisibilityChanged(true)
    }

    override fun onStop() {
        super.onStop()
        viewModel.onVisibilityChanged(false)
        wallpaperTrigger.onStop()
        viewModel.uncoverWallpaper()
    }

    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        wallpaperTrigger.onEnterAnimationComplete(this)
        viewModel.uncoverWallpaper()
    }

    /** Leaving Moments goes through the wallpaper's slide-out, see [MomentsWallpaperViewModel]. */
    override fun finish() {
        viewModel.requestExit()
    }

    private val onBackInInvokedCallback: OnBackInvokedCallback = OnBackInvokedCallback {
        // ignore back button
    }

    @SuppressLint("WrongConstant")
    override fun onResume() {
        super.onResume()
        onBackInvokedDispatcher.registerOnBackInvokedCallback(0, onBackInInvokedCallback)
        hideGestureBar()
        if (viewModel.onResumed(isFinishing, holdsHomeRole())) {
            requestShowWallpaper()
        }
    }

    override fun onPause() {
        super.onPause()
        onBackInvokedDispatcher.unregisterOnBackInvokedCallback(onBackInInvokedCallback)
        showGestureBar()
    }

    /** Performs the view model's exit events, also while not started; Finish really finishes. */
    private fun collectWallpaperEvents() {
        lifecycleScope.launch {
            viewModel.events.collect { event ->
                when (event) {
                    MomentsWallpaperEvent.LaunchDefaultHome -> startHomeActivity()
                    MomentsWallpaperEvent.Finish -> super.finish()
                }
            }
        }
    }

    /** Sends the wallpaper's ON once the window is shown, see [WindowShownTrigger]. */
    private fun requestShowWallpaper() {
        wallpaperTrigger.request(this) {
            if (viewModel.canShowWallpaper(isFinishing, holdsHomeRole())) {
                viewModel.showWallpaper()
            }
        }
    }

    private fun hideGestureBar() {
        window.insetsController?.apply {
            hide(android.view.WindowInsets.Type.navigationBars())
            systemBarsBehavior =
                android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun showGestureBar() {
        window.insetsController?.apply {
            show(android.view.WindowInsets.Type.navigationBars())
            systemBarsBehavior =
                android.view.WindowInsetsController.BEHAVIOR_DEFAULT
        }
    }
}
