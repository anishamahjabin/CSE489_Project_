package com.campusconnect.app.util.image

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageMathTest {

    @Test
    fun scaledSize_landscape_scalesLongerEdgeToMax() {
        assertEquals(1024 to 768, ImageMath.scaledSize(4000, 3000, 1024))
    }

    @Test
    fun scaledSize_portrait_keepsAspectRatio() {
        assertEquals(240 to 320, ImageMath.scaledSize(3000, 4000, 320))
    }

    @Test
    fun scaledSize_smallImage_isNeverEnlarged() {
        assertEquals(200 to 100, ImageMath.scaledSize(200, 100, 1024))
    }

    @Test
    fun scaledSize_veryThinImage_keepsAtLeastOnePixel() {
        assertEquals(1024 to 1, ImageMath.scaledSize(10_000, 2, 1024))
    }

    @Test(expected = IllegalArgumentException::class)
    fun scaledSize_zeroSize_isRejected() {
        ImageMath.scaledSize(0, 100, 1024)
    }

    @Test
    fun sampleSize_isLargestPowerOfTwoThatStaysAboveTarget() {
        assertEquals(2, ImageMath.sampleSizeFor(4000, 3000, 1024)) // 4000/2=2000 ok, /4=1000 too small
        assertEquals(1, ImageMath.sampleSizeFor(1500, 1000, 1024))
        assertEquals(8, ImageMath.sampleSizeFor(9000, 9000, 1024))
    }

    @Test
    fun base64Length_includesPadding() {
        assertEquals(0, ImageMath.base64Length(0))
        assertEquals(4, ImageMath.base64Length(1))
        assertEquals(4, ImageMath.base64Length(3))
        assertEquals(8, ImageMath.base64Length(4))
        assertEquals(ImageMath.toBase64(ByteArray(1000)).length, ImageMath.base64Length(1000))
    }

    @Test
    fun base64_roundTrips_andRejectsGarbage() {
        val bytes = byteArrayOf(-1, 0, 1, 2, 3, 127)
        assertArrayEquals(bytes, ImageMath.fromBase64(ImageMath.toBase64(bytes)))
        assertNull(ImageMath.fromBase64("not base64 !!"))
    }

    @Test
    fun encodeWithinBudget_firstTryFits_usesStartValues() {
        val result = ImageMath.encodeWithinBudget(1024, 70, budgetChars = 1000) { _, _ -> ByteArray(100) }
        assertEquals(1024, result.maxEdgePx)
        assertEquals(70, result.quality)
    }

    @Test
    fun encodeWithinBudget_lowersQualityBeforeShrinking() {
        // Fake encoder: size proportional to quality. Fits once quality <= 40.
        val result = ImageMath.encodeWithinBudget(1024, 70, budgetChars = ImageMath.base64Length(400)) { _, q ->
            ByteArray(q * 10)
        }
        assertEquals(1024, result.maxEdgePx)
        assertEquals(40, result.quality)
    }

    @Test
    fun encodeWithinBudget_shrinksWhenLowestQualityIsStillTooBig() {
        // Size depends only on the edge: fits once the edge is 819 or less (1024 * 0.8 = 819).
        val tries = mutableListOf<Pair<Int, Int>>()
        val result = ImageMath.encodeWithinBudget(1024, 70, budgetChars = ImageMath.base64Length(820)) { edge, q ->
            tries += edge to q
            ByteArray(edge)
        }
        assertEquals(819, result.maxEdgePx)
        assertEquals(70, result.quality) // qualities start again from the top after shrinking
        assertEquals(listOf(70, 60, 50, 40, 30), tries.filter { it.first == 1024 }.map { it.second })
    }

    @Test(expected = ImageTooLargeException::class)
    fun encodeWithinBudget_impossibleBudget_throws() {
        ImageMath.encodeWithinBudget(1024, 70, budgetChars = 10) { _, _ -> ByteArray(1000) }
    }

    @Test
    fun limits_keepEveryDocumentFarBelowFirestoreMaximum() {
        val firestoreMaxDocBytes = 1_048_576
        assertTrue(ImageLimits.PHOTO_MAX_BASE64_CHARS < 300 * 1024)
        assertTrue(ImageLimits.THUMB_MAX_BASE64_CHARS * 2 < firestoreMaxDocBytes / 8)
        assertEquals(3, ImageLimits.MAX_PHOTOS)
    }
}
