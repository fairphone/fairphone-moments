/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.net.Uri
import androidx.core.net.toUri

/** Content provider protocol with FairphoneMomentsWallpaper; keep in sync with its copy. */
object MomentsProtocol {
    /** The wallpaper's provider (MomentsProvider). */
    const val AUTHORITY = "com.fairphone.moments.wallpaper.state"

    /** This user's provider instance (one wallpaper process per user). */
    val AUTHORITY_URI: Uri = "content://$AUTHORITY".toUri()

    /** Notified when the wallpaper's state changes ([METHOD_GET_STATE]). */
    val STATE_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "state")

    /** [EXTRA_VALUE]: 0 hides the gradient, else shows it ([packColors]). */
    const val METHOD_SET_COLORS = "set_colors"

    /** The last [METHOD_SET_COLORS] value, in [EXTRA_VALUE]. */
    const val METHOD_GET_COLORS = "get_colors"

    /** Asks the wallpaper to load its image now; it holds it for 2 s. */
    const val METHOD_PREWARM = "prewarm"

    /** Resend interval of [METHOD_PREWARM], below the wallpaper's 2 s. */
    const val PREWARM_REFRESH_MS = 1_500L

    /** The wallpaper's [MomentsWallpaperState] value, in [EXTRA_VALUE]. */
    const val METHOD_GET_STATE = "get_state"

    /** Int argument or result of a method. */
    const val EXTRA_VALUE = "value"

    /** Binder sent with every call; the wallpaper hides the gradient if this process dies. */
    const val EXTRA_LAUNCHER_TOKEN = "launcher_token"

    /** Lock screen clock color (ARGB) while the gradient is shown. */
    const val EXTRA_TEXT_COLOR = "text_color"

    /** Exact left and right colors (ARGB) sent with a show, drawn instead of the packed ones. */
    const val EXTRA_LEFT_COLOR = "left_color"
    const val EXTRA_RIGHT_COLOR = "right_color"

    const val COLORS_HIDDEN = 0

    /** Package of the Moments wallpaper. */
    const val WALLPAPER_PACKAGE = "com.fairphone.moments.wallpaper"

    /** Dark theme background, also drawn by the wallpaper. */
    const val BACKGROUND_DARK = 0xFF000000L

    /** Light theme background, also drawn by the wallpaper. */
    const val BACKGROUND_LIGHT = 0xFFCED3DCL

    private const val STATIC_FLAG = Int.MIN_VALUE // bit 31
    private const val LIGHT_THEME_FLAG = 0x8000 // bit 15

    /** Packs bit 31 static, 16-30 left RGB555, 15 light theme, 0-14 right RGB555. */
    fun packColors(leftColor: Long, rightColor: Long, isStatic: Boolean, isLightTheme: Boolean): Int {
        val staticBit = if (isStatic) STATIC_FLAG else 0
        val themeBit = if (isLightTheme) LIGHT_THEME_FLAG else 0
        return staticBit or (toRgb555(leftColor) shl 16) or themeBit or toRgb555(rightColor)
    }

    private fun toRgb555(argb: Long): Int {
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
    }
}

/** Values of [MomentsProtocol.METHOD_GET_STATE], set by the wallpaper. */
enum class MomentsWallpaperState(val value: Int) {
    /** The exit started: the gradient is sliding out. */
    DISABLED(0),

    /** The enter animation ended: the gradient is shown. */
    CHANGED(1),

    /** The enter animation ended, but the gradient could not be drawn. */
    FAILED(2),

    /** The exit animation ended: the wallpaper no longer shows the gradient. */
    HIDDEN(3);

    companion object {
        /** Unknown values map to [DISABLED]. */
        fun fromValue(value: Int): MomentsWallpaperState =
            entries.firstOrNull { it.value == value } ?: DISABLED
    }
}
