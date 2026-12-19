package com.commit451.coiltransformations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import coil3.size.Size
import coil3.transform.Transformation
import java.nio.IntBuffer
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * A [Transformation] that applies a Gaussian blur to an image.
 *
 * @param radius Blur radius in sampled pixels, from 0 (no blur) to 25.
 * @param sampling Values above 1 downscale the image, values below 1 upscale it.
 */
class BlurTransformation @JvmOverloads constructor(
    private val radius: Float = DEFAULT_RADIUS,
    private val sampling: Float = DEFAULT_SAMPLING
) : Transformation() {

    /** Kept for callers using the original Android constructor. */
    @JvmOverloads
    constructor(
        @Suppress("UNUSED_PARAMETER") context: Context,
        radius: Float = DEFAULT_RADIUS,
        sampling: Float = DEFAULT_SAMPLING
    ) : this(radius, sampling)

    init {
        require(radius in 0f..25f) { "radius must be in [0, 25]." }
        require(sampling.isFinite() && sampling > 0) { "sampling must be positive and finite." }
    }

    @Suppress("NullableToStringCall")
    override val cacheKey = "${BlurTransformation::class.java.name}-gaussian-$radius-$sampling"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = (input.width / sampling).toInt().coerceAtLeast(1)
        val height = (input.height / sampling).toInt().coerceAtLeast(1)
        require(width.toLong() * height <= Int.MAX_VALUE / Int.SIZE_BYTES) {
            "Sampled image is too large for an ARGB_8888 bitmap."
        }
        val output = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.applyCanvas {
            drawBitmap(input, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        if (radius > 0f) output.blur()
        return output
    }

    private fun Bitmap.blur() {
        // Match the radius-to-sigma mapping of ScriptIntrinsicBlur.
        val sigma = 0.4f * radius + 0.6f
        val half = ceil(radius).toInt()
        val kernel = FloatArray(2 * half + 1) { i ->
            val x = i - half
            exp(-x * x / (2f * sigma * sigma))
        }
        val sum = kernel.sum()
        for (i in kernel.indices) kernel[i] /= sum

        // Keep the bitmap's premultiplied channels so transparent edges retain their color.
        val pixels = IntArray(byteCount / Int.SIZE_BYTES)
        copyPixelsToBuffer(IntBuffer.wrap(pixels))
        val stride = rowBytes / Int.SIZE_BYTES
        val line = IntArray(maxOf(width, height) + 2 * half)

        // A Gaussian is separable. Snapshot one row or column and extend its edge pixels.
        fun blurLine(start: Int, step: Int, length: Int) {
            for (i in 0 until length) line[half + i] = pixels[start + i * step]
            line.fill(line[half], 0, half)
            line.fill(line[half + length - 1], half + length, 2 * half + length)
            for (i in 0 until length) {
                var a = 0f
                var b = 0f
                var g = 0f
                var r = 0f
                for (j in kernel.indices) {
                    val color = line[i + j]
                    val weight = kernel[j]
                    a += (color ushr 24) * weight
                    b += ((color ushr 16) and 255) * weight
                    g += ((color ushr 8) and 255) * weight
                    r += (color and 255) * weight
                }
                pixels[start + i * step] = (a.roundToInt() shl 24) or (b.roundToInt() shl 16) or
                    (g.roundToInt() shl 8) or r.roundToInt()
            }
        }

        for (y in 0 until height) blurLine(y * stride, 1, width)
        for (x in 0 until width) blurLine(x, stride, height)
        copyPixelsFromBuffer(IntBuffer.wrap(pixels))
    }

    private companion object {
        private const val DEFAULT_RADIUS = 10f
        private const val DEFAULT_SAMPLING = 1f
    }
}
