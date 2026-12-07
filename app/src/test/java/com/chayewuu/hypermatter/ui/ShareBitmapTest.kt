package com.chayewuu.hypermatter.ui

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShareBitmapTest {
    @Test
    fun exportKeepsViewportAndPixelsWhenNoResizeIsNeeded() {
        val source = Bitmap.createBitmap(240, 530, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(80, 120, 160))
        source.setPixel(10, 20, Color.RED)
        val output = createShareBitmap(source, Color.TRANSPARENT, 16f, 48f)
        try {
            assertEquals(240, output.width)
            assertEquals(530, output.height)
            assertEquals(source.getPixel(10, 20), output.getPixel(10, 20))
            assertEquals(source.getPixel(120, 250), output.getPixel(120, 250))
            assertEquals(255, Color.alpha(output.getPixel(0, 0)))
            assertFalse(source.isRecycled)
        } finally {
            output.recycle()
            source.recycle()
        }
    }

    @Test
    fun exportScalesWholeSceneInsteadOfCroppingToTwoByThree() {
        val source = Bitmap.createBitmap(1440, 3200, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(60, 100, 140))
        val output = createShareBitmap(source, Color.TRANSPARENT, 24f, 72f)
        try {
            assertEquals(1080, output.width)
            assertEquals(2400, output.height)
            assertEquals(source.getPixel(720, 1600), output.getPixel(540, 1200))
            assertFalse(source.isRecycled)
        } finally {
            output.recycle()
            source.recycle()
        }
    }
}
