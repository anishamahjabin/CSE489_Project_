// minSdk 26: the platform ExifInterface reads from a stream; androidx.exifinterface would be
// an extra dependency for no gain here.
@file:Suppress("ExifInterface")

package com.campusconnect.app.util.image

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Photos ready to save: one thumbnail for the main document and up to 3 full photos. */
class PreparedImages(val thumbBase64: String, val photosBase64: List<String>) {
    val photoCount: Int get() = photosBase64.size

    companion object {
        val NONE = PreparedImages("", emptyList())
    }
}

/**
 * Turns photos picked with the system Photo Picker into small JPEGs stored as Base64
 * (limits in [ImageLimits]). Runs off the main thread. The size maths lives in [ImageMath].
 */
object ImageCodec {

    /**
     * Decodes, rotates upright, shrinks and compresses the pictures at [uris] (at most
     * [ImageLimits.MAX_PHOTOS] are used). The thumbnail is made from the first picture.
     *
     * @throws IOException if a picture cannot be read.
     * @throws ImageTooLargeException if a picture cannot be made small enough.
     */
    suspend fun prepare(resolver: ContentResolver, uris: List<Uri>): PreparedImages =
        prepare(resolver, kept = emptyList(), picked = uris)

    /**
     * Like [prepare], for the edit screen: [kept] are photos already saved (Base64, used as they
     * are), followed by newly [picked] ones. The thumbnail is made from the first photo.
     */
    suspend fun prepare(resolver: ContentResolver, kept: List<String>, picked: List<Uri>): PreparedImages =
        withContext(Dispatchers.Default) {
            val keptPhotos = kept.take(ImageLimits.MAX_PHOTOS)
            val pickedUris = picked.take(ImageLimits.MAX_PHOTOS - keptPhotos.size)
            if (keptPhotos.isEmpty() && pickedUris.isEmpty()) return@withContext PreparedImages.NONE
            var thumb = keptPhotos.firstOrNull()?.let { first ->
                val bitmap = decodeBase64(first) ?: throw IOException("Saved photo is damaged")
                try { encodeThumb(bitmap) } finally { bitmap.recycle() }
            }
            val newPhotos = pickedUris.map { uri ->
                val bitmap = decode(resolver, uri, ImageLimits.PHOTO_MAX_PX)
                try {
                    if (thumb == null) thumb = encodeThumb(bitmap)
                    encodeJpeg(bitmap, ImageLimits.PHOTO_MAX_PX, ImageLimits.PHOTO_QUALITY,
                        ImageLimits.PHOTO_MAX_BASE64_CHARS).base64
                } finally {
                    bitmap.recycle()
                }
            }
            PreparedImages(thumb.orEmpty(), keptPhotos + newPhotos)
        }

    /** A small, upright preview of a picked photo for the form (not saved anywhere). */
    fun preview(resolver: ContentResolver, uri: Uri, maxEdge: Int): Bitmap = decode(resolver, uri, maxEdge)

    private fun encodeThumb(bitmap: Bitmap): String =
        encodeJpeg(bitmap, ImageLimits.THUMB_MAX_PX, ImageLimits.THUMB_QUALITY, ImageLimits.THUMB_MAX_BASE64_CHARS).base64

    /** Encodes an in-memory picture (used for generated demo images). */
    fun encodeJpeg(bitmap: Bitmap, maxEdge: Int, quality: Int, budgetChars: Int): EncodedImage =
        ImageMath.encodeWithinBudget(maxEdge, quality, budgetChars) { edge, q ->
            val (w, h) = ImageMath.scaledSize(bitmap.width, bitmap.height, edge)
            val scaled = if (w == bitmap.width && h == bitmap.height) bitmap
            else bitmap.scale(w, h)
            try {
                ByteArrayOutputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                    out.toByteArray()
                }
            } finally {
                if (scaled !== bitmap) scaled.recycle()
            }
        }

    /**
     * A smaller copy of a Base64 thumbnail for chats ([ImageLimits.CHAT_THUMB_MAX_PX]).
     * Returns "" when there is no picture or it cannot be read (the chat then shows an icon).
     */
    suspend fun chatThumb(base64: String): String = withContext(Dispatchers.Default) {
        val bitmap = decodeBase64(base64) ?: return@withContext ""
        try {
            encodeJpeg(bitmap, ImageLimits.CHAT_THUMB_MAX_PX, ImageLimits.THUMB_QUALITY,
                ImageLimits.CHAT_THUMB_MAX_BASE64_CHARS).base64
        } catch (_: ImageTooLargeException) {
            ""
        } finally {
            bitmap.recycle()
        }
    }

    /** Decodes Base64 JPEG text into a bitmap, or null if it is empty or broken. */
    fun decodeBase64(base64: String): Bitmap? {
        if (base64.isEmpty()) return null
        val bytes = ImageMath.fromBase64(base64) ?: return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    /** Decodes [uri] with its longer edge at most [maxEdge], upright, on an opaque background. */
    private fun decode(resolver: ContentResolver, uri: Uri, maxEdge: Int): Bitmap {
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies the EXIF rotation itself.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val (w, h) = ImageMath.scaledSize(info.size.width, info.size.height, maxEdge)
                decoder.setTargetSize(w, h)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // needed for compress()
            }
        } else {
            decodeLegacy(resolver, uri, maxEdge)
        }
        return withOpaqueBackground(decoded)
    }

    /** Android 8.0–8.1: BitmapFactory with sampling, then EXIF rotation and exact scaling. */
    private fun decodeLegacy(resolver: ContentResolver, uri: Uri, maxEdge: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IOException("Cannot open image")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not an image")

        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageMath.sampleSizeFor(bounds.outWidth, bounds.outHeight, maxEdge)
        }
        val sampled = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Cannot decode image")

        val rotation = resolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        val (w, h) = ImageMath.scaledSize(sampled.width, sampled.height, maxEdge)
        val matrix = Matrix().apply {
            postScale(w.toFloat() / sampled.width, h.toFloat() / sampled.height)
            postRotate(rotation)
        }
        val result = Bitmap.createBitmap(sampled, 0, 0, sampled.width, sampled.height, matrix, true)
        if (result !== sampled) sampled.recycle()
        return result
    }

    /** JPEG has no transparency: draw see-through pictures (PNG, WebP) on white, not black. */
    private fun withOpaqueBackground(bitmap: Bitmap): Bitmap {
        if (!bitmap.hasAlpha()) return bitmap
        val opaque = createBitmap(bitmap.width, bitmap.height)
        Canvas(opaque).apply {
            drawColor(Color.WHITE)
            drawBitmap(bitmap, 0f, 0f, null)
        }
        bitmap.recycle()
        return opaque
    }
}
