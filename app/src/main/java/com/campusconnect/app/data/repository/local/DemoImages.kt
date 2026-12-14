package com.campusconnect.app.data.repository.local

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import com.campusconnect.app.util.image.ImageCodec
import com.campusconnect.app.util.image.ImageLimits

/**
 * Simple generated pictures for the demo posts (a colour gradient with a soft spot in the
 * middle), so the demo shows real image cards without shipping photos in the app.
 * firebase/seed/seed.mjs draws the same pattern for the emulator data.
 */
internal object DemoImages {

    /** The thumbnail and one full photo, as the app would store them. [square] for listings (1:1 cards). */
    fun encode(top: Int, bottom: Int, square: Boolean = false): Pair<String, String> {
        val photo = draw(top, bottom, PHOTO_WIDTH, if (square) PHOTO_WIDTH else PHOTO_HEIGHT)
        return try {
            val thumb = ImageCodec.encodeJpeg(photo, ImageLimits.THUMB_MAX_PX, ImageLimits.THUMB_QUALITY,
                ImageLimits.THUMB_MAX_BASE64_CHARS).base64
            val full = ImageCodec.encodeJpeg(photo, ImageLimits.PHOTO_MAX_PX, ImageLimits.PHOTO_QUALITY,
                ImageLimits.PHOTO_MAX_BASE64_CHARS).base64
            thumb to full
        } finally {
            photo.recycle()
        }
    }

    /** The small picture a demo conversation shows of its item (as a new chat would store it). */
    fun chatThumb(top: Int, bottom: Int, square: Boolean): String {
        val size = ImageLimits.CHAT_THUMB_MAX_PX
        val picture = draw(top, bottom, size, if (square) size else size * 3 / 4)
        return try {
            ImageCodec.encodeJpeg(picture, size, ImageLimits.THUMB_QUALITY, ImageLimits.CHAT_THUMB_MAX_BASE64_CHARS).base64
        } finally {
            picture.recycle()
        }
    }

    private fun draw(top: Int, bottom: Int, width: Int, height: Int): Bitmap {
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        val cx = width / 2f
        val cy = height / 2f
        val unit = minOf(width, height).toFloat()
        paint.color = Color.argb(OUTER_ALPHA, 255, 255, 255)
        canvas.drawCircle(cx, cy, unit * OUTER_RADIUS, paint)
        paint.color = Color.argb(INNER_ALPHA, 255, 255, 255)
        canvas.drawCircle(cx, cy, unit * INNER_RADIUS, paint)
        return bitmap
    }

    private const val PHOTO_WIDTH = 1024
    private const val PHOTO_HEIGHT = 768
    private const val OUTER_RADIUS = 0.34f
    private const val INNER_RADIUS = 0.14f
    private const val OUTER_ALPHA = 46   // 18 %
    private const val INNER_ALPHA = 217  // 85 %
}
