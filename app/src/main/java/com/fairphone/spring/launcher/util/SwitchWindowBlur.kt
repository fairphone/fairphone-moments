/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.view.View
import android.view.View.OnAttachStateChangeListener
import android.view.Window
import android.view.WindowManager
import java.util.function.Consumer

/** Blur behind the switch overlay window; takes the window per call instead of keeping it. */
internal class SwitchWindowBlur {

    /** False without the overlay: the window then waits, invisible, for the switch to settle. */
    private var blursBehind = true

    /** Enables the blur and follows the system's cross-window blur setting; call in onCreate. */
    fun setup(window: Window) {
        setupWindow(window)
        setupWindowBlurListener(window)
    }

    fun remove(window: Window) {
        blursBehind = false
        window.apply {
            clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            setDimAmount(0f)
            setBackgroundBlurRadius(0)
        }
    }

    fun restore(window: Window) {
        if (blursBehind) return
        blursBehind = true
        setupWindow(window)
        updateWindowForBlurs(window, window.windowManager.isCrossWindowBlurEnabled)
    }

    private fun setupWindow(window: Window) {
        window.apply {
            addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            attributes.blurBehindRadius = 20
            setBackgroundDrawableResource(android.R.color.transparent)
        }
    }

    private fun setupWindowBlurListener(window: Window) {
        val windowBlurEnabledListener = Consumer<Boolean> { updateWindowForBlurs(window, it) }
        window.decorView.addOnAttachStateChangeListener(
            object : OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    window.windowManager.addCrossWindowBlurEnabledListener(windowBlurEnabledListener)
                }

                override fun onViewDetachedFromWindow(v: View) {
                    window.windowManager.removeCrossWindowBlurEnabledListener(windowBlurEnabledListener)
                }
            }
        )
    }

    private fun updateWindowForBlurs(window: Window, blursEnabled: Boolean) {
        if (!blursBehind) return
        window.apply {
            setDimAmount(if (blursEnabled) .1f else .4f)
            setBackgroundBlurRadius(80)
            attributes.blurBehindRadius = 10
            attributes = attributes
        }
    }
}
