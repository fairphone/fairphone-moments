/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.os.Handler
import android.os.Looper

/** The last locked ON's delayed home start; shared, as each switch event recreates the activity. */
class PendingHomeStart {

    private val handler = Handler(Looper.getMainLooper())
    private val token = Any()
    private var start: (() -> Unit)? = null

    /** Runs [start] after [delayMs], or earlier through [run]. */
    fun schedule(delayMs: Long, start: () -> Unit) {
        this.start = start
        handler.postDelayed(::run, token, delayMs)
    }

    /** Runs the pending start now, if any. */
    fun run() {
        handler.removeCallbacksAndMessages(token)
        val start = start ?: return
        this.start = null
        start()
    }

    fun cancel() {
        handler.removeCallbacksAndMessages(token)
        start = null
    }
}
