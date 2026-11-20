/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.database.ContentObserver
import android.os.Binder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.fairphone.spring.launcher.data.model.LauncherColors
import com.fairphone.spring.launcher.data.model.colors
import com.fairphone.spring.launcher.domain.usecase.profile.GetActiveProfileUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MomentsWallpaperManager"

/** Launcher side of [MomentsProtocol]: shows, hides and recolors the gradient, reports state. */
class MomentsWallpaperManager(
    context: Context,
    private val getActiveProfileUseCase: GetActiveProfileUseCase,
) {
    private val appContext = context.applicationContext

    // Process-wide: a show must outlive the screen that started it.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val resolver = appContext.contentResolver

    // Lets the wallpaper watch this process.
    private val processToken = Binder()

    private val visibilityLock = Any()
    private var hideGeneration = 0L

    /** The last colors written while shown ([visibilityLock]), to skip writing them again. */
    private var lastWritten: WrittenColors? = null

    private data class WrittenColors(val packed: Int, val textColor: Int, val full: Pair<Int, Int>)

    fun currentState(): MomentsWallpaperState = MomentsWallpaperState.fromValue(
        callProvider(MomentsProtocol.METHOD_GET_STATE)?.getInt(MomentsProtocol.EXTRA_VALUE)
            ?: MomentsWallpaperState.DISABLED.value
    )

    /** True if the Moments wallpaper is the active image wallpaper and its provider answers. */
    fun isMomentsWallpaperActive(): Boolean =
        imageWallpaperPackage() == MomentsProtocol.WALLPAPER_PACKAGE &&
            WallpaperManager.getInstance(appContext).wallpaperInfo == null &&
            callProvider(MomentsProtocol.METHOD_GET_STATE) != null

    /** Package of the system's image wallpaper (image_wallpaper_component), or null. */
    @SuppressLint("DiscouragedApi")
    private fun imageWallpaperPackage(): String? {
        val res = appContext.resources
        val id = res.getIdentifier("image_wallpaper_component", "string", "android")
        if (id == 0) return null
        return ComponentName.unflattenFromString(res.getString(id))?.packageName
    }

    /** True if a show was written and no hide since. */
    fun isShown(): Boolean = readColors() != MomentsProtocol.COLORS_HIDDEN

    /** The wallpaper's current packed colors ([MomentsProtocol.COLORS_HIDDEN] if hidden). */
    private fun readColors(): Int =
        callProvider(MomentsProtocol.METHOD_GET_COLORS)?.getInt(MomentsProtocol.EXTRA_VALUE)
            ?: MomentsProtocol.COLORS_HIDDEN

    /** Emits the wallpaper's state on each change, on the main thread; may repeat. */
    fun observeState(): Flow<MomentsWallpaperState> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(currentState())
            }
        }
        val registered = try {
            resolver.registerContentObserver(MomentsProtocol.STATE_URI, false, observer)
            true
        } catch (e: SecurityException) {
            // Also thrown for a missing provider.
            Log.w(TAG, "can't observe the Moments wallpaper state, provider missing or refused: ${e.message}")
            false
        }
        awaitClose { if (registered) resolver.unregisterContentObserver(observer) }
    }

    /** Shows the gradient in the active profile's colors, unless [hide] runs meanwhile. */
    fun showActiveProfile() {
        val generation = synchronized(visibilityLock) { hideGeneration }
        scope.launch {
            try {
                show(getActiveProfileUseCase.execute(Unit).first().colors(), generation)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "failed to load the profile colors, gradient not shown", e)
            }
        }
    }

    private fun show(colors: LauncherColors, generation: Long) = synchronized(visibilityLock) {
        if (generation != hideGeneration) {
            return@synchronized
        }
        if (!isMomentsWallpaperActive()) {
            return@synchronized
        }
        writeColors(colors)
    }

    fun hide() = synchronized(visibilityLock) {
        hideGeneration++
        lastWritten = null
        callProvider(MomentsProtocol.METHOD_SET_COLORS, MomentsProtocol.COLORS_HIDDEN)
    }

    /** Recolors the gradient; no-op while hidden, as a write would show it. */
    fun updateColors(colors: LauncherColors) = synchronized(visibilityLock) {
        if (!isShown()) {
            return@synchronized
        }
        writeColors(colors)
    }

    /** Tells the wallpaper to load its image now, ahead of a transition. */
    fun sendPrewarmHint() {
        callProvider(MomentsProtocol.METHOD_PREWARM)
    }

    /** Keeps the wallpaper image loaded until cancelled. */
    suspend fun keepImageLoaded() {
        withContext(Dispatchers.IO) {
            while (true) {
                sendPrewarmHint()
                delay(MomentsProtocol.PREWARM_REFRESH_MS)
            }
        }
    }

    private fun writeColors(colors: LauncherColors) {
        val isLightTheme = colors.getMomentsBackgroundColor(appContext) != MomentsProtocol.BACKGROUND_DARK
        val packed = MomentsProtocol.packColors(
            leftColor = colors.leftColor,
            rightColor = colors.rightColor,
            isStatic = colors.areStaticColors(),
            isLightTheme = isLightTheme,
        )
        val written = WrittenColors(
            packed,
            colors.getMomentsTextColor(appContext),
            colors.leftColor.toInt() to colors.rightColor.toInt(),
        )
        // Skip repeated colors, unless the wallpaper hid the gradient itself meanwhile.
        if (written == lastWritten && readColors() == packed) return
        callProvider(
            MomentsProtocol.METHOD_SET_COLORS,
            packed,
            textColor = written.textColor,
            fullColors = written.full,
        )
        lastWritten = written
    }

    /** Calls [method] on the wallpaper's provider; null if it is missing or refused. */
    private fun callProvider(
        method: String,
        value: Int? = null,
        textColor: Int? = null,
        fullColors: Pair<Int, Int>? = null,
    ): Bundle? =
        try {
            resolver.call(
                MomentsProtocol.AUTHORITY_URI,
                method,
                null,
                Bundle().apply {
                    value?.let { putInt(MomentsProtocol.EXTRA_VALUE, it) }
                    textColor?.let { putInt(MomentsProtocol.EXTRA_TEXT_COLOR, it) }
                    fullColors?.let { (left, right) ->
                        putInt(MomentsProtocol.EXTRA_LEFT_COLOR, left)
                        putInt(MomentsProtocol.EXTRA_RIGHT_COLOR, right)
                    }
                    putBinder(MomentsProtocol.EXTRA_LAUNCHER_TOKEN, processToken)
                },
            )
        } catch (e: IllegalArgumentException) {
            null
        } catch (e: Exception) {
            Log.w(TAG, "$method failed", e)
            null
        }
}
