package com.campusconnect.app.ui.common

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import android.widget.ImageView
import androidx.annotation.DrawableRes
import com.campusconnect.app.R
import com.campusconnect.app.util.image.ImageCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shows pictures in ImageViews: Base64 JPEGs (thumbnails and photos stored in Firestore) and
 * small previews of photos just picked with the Photo Picker.
 * Decoding runs off the main thread and recent pictures are kept in a small memory cache,
 * so scrolling a list does not decode the same thumbnail again and again.
 */
object ImageLoader {

    /** About 1/16 of the app's memory, in KB. */
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 16).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * Shows [base64] in [view], or [placeholder] while it decodes and when there is no picture.
     * [key] identifies the picture (e.g. "thumb/<docId>"); it is combined with the data's
     * length and hash so an edited photo is not served from the cache.
     */
    fun loadBase64(view: ImageView, key: String, base64: String?, @DrawableRes placeholder: Int) {
        if (base64.isNullOrEmpty()) {
            show(view, null, placeholder) { null }
            return
        }
        show(view, "$key/${base64.length}/${base64.hashCode()}", placeholder) { ImageCodec.decodeBase64(base64) }
    }

    /** Shows a small preview of a picked photo (decoded at [PREVIEW_EDGE_PX], never full size). */
    fun loadUri(view: ImageView, resolver: ContentResolver, uri: Uri, @DrawableRes placeholder: Int) {
        show(view, "uri/$uri", placeholder) {
            runCatching { ImageCodec.preview(resolver, uri, PREVIEW_EDGE_PX) }.getOrNull()
        }
    }

    private fun show(view: ImageView, cacheKey: String?, @DrawableRes placeholder: Int, decode: () -> Bitmap?) {
        (view.getTag(R.id.tag_image_job) as? Job)?.cancel()
        view.setTag(R.id.tag_image_key, cacheKey)
        if (cacheKey == null) {
            view.setImageResource(placeholder)
            return
        }
        cache.get(cacheKey)?.let {
            view.setImageBitmap(it)
            return
        }
        view.setImageResource(placeholder)
        val job = scope.launch {
            val bitmap = withContext(Dispatchers.Default) { decode() } ?: return@launch
            cache.put(cacheKey, bitmap)
            // The view may have been recycled for another item meanwhile.
            if (view.getTag(R.id.tag_image_key) == cacheKey) view.setImageBitmap(bitmap)
        }
        view.setTag(R.id.tag_image_job, job)
    }

    private const val PREVIEW_EDGE_PX = 320
}
