package com.campusconnect.app.util.image

import java.util.Base64
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Size and quality limits for photos, which are stored as Base64 text inside Firestore
 * documents (the free Spark plan has no Cloud Storage; production would use Cloud Storage
 * and keep only a URL in the document, see README "Decisions").
 *
 * A Firestore document can hold at most 1 MiB, so:
 * - the list thumbnail (320 px, JPEG quality 60) stays small enough to live in the main document;
 * - each full photo (1024 px, JPEG quality 70) gets its own document in a "photos"
 *   subcollection and must stay under 300 KB.
 */
object ImageLimits {
    const val MAX_PHOTOS = 3

    const val THUMB_MAX_PX = 320
    const val THUMB_QUALITY = 60
    /** Largest thumbnail kept inside a list document (Base64 characters ≈ bytes). */
    const val THUMB_MAX_BASE64_CHARS = 60_000

    /** The item picture copied into a chat (inbox rows and the chat header are small). */
    const val CHAT_THUMB_MAX_PX = 96
    const val CHAT_THUMB_MAX_BASE64_CHARS = 12_000

    const val PHOTO_MAX_PX = 1024
    const val PHOTO_QUALITY = 70
    /** Largest photo string; leaves a few KB for the other fields, so each photo document is < 300 KB. */
    const val PHOTO_MAX_BASE64_CHARS = 300_000

    /** Lowest JPEG quality tried before shrinking the picture instead. */
    const val MIN_QUALITY = 30
    const val QUALITY_STEP = 10
    /** Each shrink step keeps this share of the width and height. */
    const val SHRINK_FACTOR = 0.8
    /** Pictures are never shrunk below this size; an image that still does not fit is rejected. */
    const val MIN_EDGE_PX = 64
}

/** A JPEG that fits its budget, already Base64-encoded for Firestore. */
class EncodedImage(val base64: String, val maxEdgePx: Int, val quality: Int)

/** Thrown when even the smallest allowed version of a picture does not fit its budget. */
class ImageTooLargeException : Exception("Image does not fit the size budget")

/**
 * The parts of image handling that do not need Android, so they are unit-tested
 * (see ImageMathTest). [ImageCodec] does the Android decoding and JPEG compression.
 */
object ImageMath {

    /**
     * Width and height after scaling the longer edge down to [maxEdge], keeping the
     * aspect ratio. Small images are never enlarged.
     */
    fun scaledSize(width: Int, height: Int, maxEdge: Int): Pair<Int, Int> {
        require(width > 0 && height > 0 && maxEdge > 0) { "sizes must be positive" }
        val longer = max(width, height)
        if (longer <= maxEdge) return width to height
        val scale = maxEdge.toDouble() / longer
        return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
    }

    /**
     * The BitmapFactory "inSampleSize" (a power of two) that decodes a picture as small as
     * possible while its longer edge is still at least [targetEdge]. Saves memory when a
     * 12-megapixel camera photo only needs to become 1024 px.
     */
    fun sampleSizeFor(width: Int, height: Int, targetEdge: Int): Int {
        require(width > 0 && height > 0 && targetEdge > 0) { "sizes must be positive" }
        var sample = 1
        val longer = max(width, height)
        while (longer / (sample * 2) >= targetEdge) sample *= 2
        return sample
    }

    /** Length of the Base64 text for [byteCount] bytes (with padding). */
    fun base64Length(byteCount: Int): Int = 4 * ceil(byteCount / 3.0).toInt()

    fun toBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    /** Decodes Base64 text, or returns null when it is not valid Base64. */
    fun fromBase64(text: String): ByteArray? = try {
        Base64.getDecoder().decode(text)
    } catch (_: IllegalArgumentException) {
        null
    }

    /**
     * Encodes a picture so that its Base64 text has at most [budgetChars] characters.
     *
     * Starts at [maxEdge] px and [startQuality]. When the result is too big, the JPEG
     * quality is lowered in steps down to [ImageLimits.MIN_QUALITY]; if that is still too
     * big, the picture is shrunk by [ImageLimits.SHRINK_FACTOR] and the qualities are tried
     * again. [encode] (edge, quality) returns the JPEG bytes.
     *
     * @throws ImageTooLargeException if even [ImageLimits.MIN_EDGE_PX] at the lowest quality is too big.
     */
    fun encodeWithinBudget(
        maxEdge: Int,
        startQuality: Int,
        budgetChars: Int,
        encode: (edge: Int, quality: Int) -> ByteArray
    ): EncodedImage {
        var edge = maxEdge
        while (edge >= ImageLimits.MIN_EDGE_PX) {
            var quality = startQuality
            while (quality >= ImageLimits.MIN_QUALITY) {
                val bytes = encode(edge, quality)
                if (base64Length(bytes.size) <= budgetChars) {
                    return EncodedImage(toBase64(bytes), edge, quality)
                }
                quality -= ImageLimits.QUALITY_STEP
            }
            edge = (edge * ImageLimits.SHRINK_FACTOR).toInt()
        }
        throw ImageTooLargeException()
    }
}
