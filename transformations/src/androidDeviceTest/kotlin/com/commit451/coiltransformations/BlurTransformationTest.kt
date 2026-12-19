package com.commit451.coiltransformations

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import coil3.size.Size
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurTransformationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test(expected = IllegalArgumentException::class)
    fun oversizedOutputIsRejectedBeforeAllocation() {
        val input = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        runBlocking { BlurTransformation(sampling = Float.MIN_VALUE).transform(input, Size.ORIGINAL) }
    }

    @Test
    fun cacheKeyDependsOnBlurParametersOnly() {
        assertEquals(BlurTransformation(context).cacheKey, BlurTransformation().cacheKey)
        assertEquals(BlurTransformation(context, 2.5f, 2f).cacheKey, BlurTransformation(2.5f, 2f).cacheKey)
        assertNotEquals(BlurTransformation(2.5f).cacheKey, BlurTransformation(2f).cacheKey)
        assertNotEquals(BlurTransformation(2f, 2f).cacheKey, BlurTransformation(2f).cacheKey)
    }

    @Test
    fun opaqueImpulseUsesGaussianWeightsInBothDirections() = runBlocking {
        val input = Bitmap.createBitmap(5, 5, Bitmap.Config.ARGB_8888)
        input.eraseColor(Color.BLACK)
        input.setPixel(2, 2, Color.WHITE)
        val result = BlurTransformation(radius = 1f).transform(input, Size.ORIGINAL)
        // At radius 1 the normalized kernel is approximately [0.274, 0.452, 0.274].
        assertEquals(Color.rgb(52, 52, 52), result.getPixel(2, 2))
        assertEquals(Color.rgb(32, 32, 32), result.getPixel(1, 2))
        assertEquals(Color.rgb(19, 19, 19), result.getPixel(1, 1))
        assertEquals(Color.BLACK, result.getPixel(0, 0))
    }

    @Test
    fun zeroRadiusPreservesPixelsAndInput() = runBlocking {
        val input = Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888)
        input.setPixel(1, 1, Color.RED)
        val result = BlurTransformation(context, 0f).transform(input, Size.ORIGINAL)
        assertNotSame(input, result)
        assertTrue(input.sameAs(result))
    }

    @Test
    fun samplingKeepsAtLeastOnePixelAndPreservesSolidColor() = runBlocking {
        val input = Bitmap.createBitmap(1, 8, Bitmap.Config.ARGB_8888)
        input.eraseColor(Color.BLUE)
        val result = BlurTransformation(context, 25f, 4f).transform(input, Size.ORIGINAL)
        assertEquals(1, result.width)
        assertEquals(2, result.height)
        assertEquals(Color.BLUE, result.getPixel(0, 1))
    }

    @Test
    fun blurSpreadsAlphaSymmetricallyWithoutDarkeningRed() = runBlocking {
        val input = Bitmap.createBitmap(9, 9, Bitmap.Config.ARGB_8888)
        input.setPixel(4, 4, Color.RED)
        val result = BlurTransformation(radius = 1.5f).transform(input, Size.ORIGINAL)
        val neighbor = result.getPixel(3, 4)
        assertTrue(Color.alpha(neighbor) in 1 until Color.alpha(result.getPixel(4, 4)))
        assertEquals(255, Color.red(neighbor))
        assertEquals(neighbor, result.getPixel(4, 3))
        assertEquals(neighbor, result.getPixel(5, 4))
        assertEquals(Color.TRANSPARENT, input.getPixel(3, 4))
        assertEquals(Color.RED, input.getPixel(4, 4))
    }
}
