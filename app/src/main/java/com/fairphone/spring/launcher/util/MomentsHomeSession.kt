/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

/** Tracks the Moments home activity's state and lets the switch flow exit it; main thread only. */
class MomentsHomeSession {

    private var exitHandler: (() -> Unit)? = null

    /** True from the home's creation until its exit finishes it. */
    val isRunning: Boolean
        get() = exitHandler != null

    /** True while the home is started, including under the translucent switch activity. */
    @Volatile
    var isVisible = false

    /** Called by the running home with the function that starts its exit. */
    fun attach(onExitRequested: () -> Unit) {
        exitHandler = onExitRequested
    }

    /** Called by the home when it finishes; ignored if another home attached since. */
    fun detach(onExitRequested: () -> Unit) {
        if (exitHandler === onExitRequested) exitHandler = null
    }

    /** Hides the Moments wallpaper and exits the running home, if any. */
    fun requestExit() {
        exitHandler?.invoke()
    }
}
