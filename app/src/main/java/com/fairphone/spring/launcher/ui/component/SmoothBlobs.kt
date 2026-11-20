/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.ui.component

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.util.Half
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.nio.ByteBuffer
import java.nio.ShortBuffer
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** Where a blob is drawn: the top left of its unblurred shape, in px. */
internal class BlobPlacement(val x: Float, val y: Float)

/** Draws the background blobs blurred in float, so without bands; [release] frees them. */
internal class SmoothBlobs {

    private data class Key(
        val width: Int,
        val height: Int,
        val density: Float,
        val isDarkMode: Boolean,
        val leftColor: Int,
        val rightColor: Int,
    )

    /** A blob blurred at rest, rendered at [scale] with [pad] around the shape. */
    private class BlurredBlob(val bitmap: Bitmap, val scale: Float, val pad: Float) {
        /** Transparent outside the bitmap, as when only the blurred area is drawn. */
        val shader = BitmapShader(bitmap, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
    }

    private var key: Key? = null
    private var blobs: List<BlurredBlob> = emptyList()
    private val composite = RuntimeShader(COMPOSITE_SHADER)
    /** No paint dither: the composite shader adds its own noise. */
    private val paint = Paint()
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()

    /** Fills [width] x [height] with [background] and the blobs at [left] and [right]. */
    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        density: Float,
        isDarkMode: Boolean,
        background: Int,
        leftColor: Int,
        rightColor: Int,
        left: BlobPlacement,
        right: BlobPlacement,
    ) {
        if (width <= 0 || height <= 0) return
        val newKey = Key(width, height, density, isDarkMode, leftColor, rightColor)
        if (key != newKey || blobs.any { it.bitmap.isRecycled }) {
            release()
            blobs = listOf(leftColor, rightColor).map { buildBlob(newKey, it) }
            key = newKey
        }
        composite.setColorUniform("background", background)
        composite.setInputShader("left", place(blobs[0], left))
        composite.setInputShader("right", place(blobs[1], right))
        paint.shader = composite
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }

    fun release() {
        blobs.forEach { it.bitmap.recycle() }
        blobs = emptyList()
        key = null
    }

    /** [blob]'s shader at [placement]. */
    private fun place(blob: BlurredBlob, placement: BlobPlacement): Shader {
        matrix.setScale(1f / blob.scale, 1f / blob.scale)
        matrix.postTranslate(placement.x - blob.pad, placement.y - blob.pad)
        blob.shader.setLocalMatrix(matrix)
        return blob.shader
    }

    private fun buildBlob(key: Key, color: Int): BlurredBlob {
        val density = key.density
        // Clamped to the screen, like Modifier.width(392.dp).height(676.dp).
        val blobWidth = min(BLOB_WIDTH_DP * density, key.width.toFloat())
        val blobHeight = min(BLOB_HEIGHT_DP * density, key.height.toFloat())
        val outline = Blob().createOutline(
            Size(blobWidth, blobHeight), LayoutDirection.Ltr, Density(density),
        )
        val path = (outline as Outline.Generic).path.asAndroidPath()

        val blurRadius = (if (key.isDarkMode) DARK_BLUR_RADIUS_DP else LIGHT_BLUR_RADIUS_DP) *
            density
        val alpha = if (key.isDarkMode) DARK_BLOB_ALPHA else 1f
        val sigma = BLUR_SIGMA_SCALE * blurRadius + 0.5f
        val pad = BLUR_EXTENT_SIGMAS * sigma
        val scale = min(1f, BLURRED_SIGMA_PX / sigma)
        val width = ceil((blobWidth + 2 * pad) * scale).toInt().coerceAtLeast(1)
        val height = ceil((blobHeight + 2 * pad) * scale).toInt().coerceAtLeast(1)

        val coverage = renderCoverage(path, scale, pad * scale, width, height)
        gaussianBlur(coverage, width, height, sigma * scale)
        val bitmap = toHalfFloatBitmap(coverage, width, height, color, alpha)
        return BlurredBlob(bitmap, scale, pad)
    }

    /** The shape's antialiased coverage (0 to 1) at [scale], offset by [offset] for the blur. */
    private fun renderCoverage(
        path: Path,
        scale: Float,
        offset: Float,
        width: Int,
        height: Int,
    ): FloatArray {
        val mask = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
        try {
            shapePaint.color = android.graphics.Color.WHITE
            Canvas(mask).apply {
                translate(offset, offset)
                scale(scale, scale)
                drawPath(path, shapePaint)
            }
            val pixels = ByteBuffer.allocate(mask.byteCount)
            mask.copyPixelsToBuffer(pixels)
            val rowBytes = mask.rowBytes
            return FloatArray(width * height) { i ->
                val value = pixels.get((i / width) * rowBytes + i % width).toInt() and 0xFF
                value / 255f
            }
        } finally {
            mask.recycle()
        }
    }

    /** Blurs [data] in place with a Gaussian of [sigma] pixels, zero outside (like DECAL). */
    private fun gaussianBlur(data: FloatArray, width: Int, height: Int, sigma: Float) {
        val radius = ceil(BLUR_EXTENT_SIGMAS * sigma).toInt()
        val kernel = FloatArray(2 * radius + 1) { i ->
            val d = (i - radius).toFloat()
            exp(-d * d / (2f * sigma * sigma))
        }
        val sum = kernel.sum()
        for (i in kernel.indices) kernel[i] /= sum

        val temp = FloatArray(data.size)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                var acc = 0f
                for (k in max(-radius, -x)..min(radius, width - 1 - x)) {
                    acc += kernel[k + radius] * data[row + x + k]
                }
                temp[row + x] = acc
            }
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                var acc = 0f
                for (k in max(-radius, -y)..min(radius, height - 1 - y)) {
                    acc += kernel[k + radius] * temp[(y + k) * width + x]
                }
                data[y * width + x] = acc
            }
        }
    }

    /** [color] at [alpha] times [coverage], premultiplied, as a half float bitmap. */
    private fun toHalfFloatBitmap(
        coverage: FloatArray,
        width: Int,
        height: Int,
        color: Int,
        alpha: Float,
    ): Bitmap {
        val red = android.graphics.Color.red(color) / 255f
        val green = android.graphics.Color.green(color) / 255f
        val blue = android.graphics.Color.blue(color) / 255f
        // The color's own alpha too, as when the shape is filled with it.
        val opacity = alpha * android.graphics.Color.alpha(color) / 255f
        val halves = ShortBuffer.allocate(coverage.size * 4)
        for (value in coverage) {
            val a = value.coerceIn(0f, 1f) * opacity
            halves.put(toHalf(red * a)).put(toHalf(green * a)).put(toHalf(blue * a)).put(toHalf(a))
        }
        halves.rewind()
        val bitmap = Bitmap.createBitmap(
            width, height, Bitmap.Config.RGBA_F16, true, ColorSpace.get(ColorSpace.Named.SRGB),
        )
        bitmap.copyPixelsFromBuffer(halves)
        return bitmap
    }

    /** [value] as half float bits, for the F16 bitmap's pixels. */
    private fun toHalf(value: Float): Short = Half.toHalf(value)

    private companion object {
        /** Blends background and blobs in float and dithers once, as the Moments wallpaper does. */
        const val COMPOSITE_SHADER = """
            uniform shader left;
            uniform shader right;
            layout(color) uniform half4 background;

            float hash(float2 p) {
                float3 p3 = fract(float3(p.xyx) * 0.1031);
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.x + p3.y) * p3.z);
            }

            half4 main(float2 xy) {
                float4 color = float4(background);
                float4 blob = float4(left.eval(xy));
                color = blob + color * (1.0 - blob.a);
                blob = float4(right.eval(xy));
                color = blob + color * (1.0 - blob.a);
                float noise = hash(xy) + hash(xy + float2(47.0, 113.0)) - 1.0;
                return half4(color.rgb + noise / 255.0, color.a);
            }
        """

        /** The blob's size before clamping (Blob path units are dp). */
        const val BLOB_WIDTH_DP = 392f
        const val BLOB_HEIGHT_DP = 676f

        /** The blob's blur radius and dark mode alpha. */
        const val DARK_BLUR_RADIUS_DP = 200f
        const val LIGHT_BLUR_RADIUS_DP = 100f
        const val DARK_BLOB_ALPHA = 0.7f

        /** RenderEffect's radius to sigma factor, 1/sqrt(3), as HWUI's. */
        const val BLUR_SIGMA_SCALE = 0.57735f

        /** The blur fades out within this many sigma of the shape. */
        const val BLUR_EXTENT_SIGMAS = 3f

        /** Blur sigma at the rendered resolution; plenty for a linear stretch to stay smooth. */
        const val BLURRED_SIGMA_PX = 8f
    }
}
