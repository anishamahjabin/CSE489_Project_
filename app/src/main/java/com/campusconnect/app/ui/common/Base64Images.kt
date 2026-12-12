package com.campusconnect.app.ui.common

import android.graphics.Bitmap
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
 * Shows Base64 JPEGs (thumbnails and photos stored in Firestore) in ImageViews.
 * Decoding runs off the main thread and recent pictures are kept in a small memory cache,
 * so scrolling a list does not decode the same thumbnail again and again.
 */
object Base64Images {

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
    fun load(view: ImageView, key: String, base64: String?, @DrawableRes placeholder: Int) {
        (view.getTag(R.id.tag_image_job) as? Job)?.cancel()
        if (base64.isNullOrEmpty()) {
            view.setTag(R.id.tag_image_key, null)
            view.setImageResource(placeholder)
            return
        }
        val cacheKey = "$key/${base64.length}/${base64.hashCode()}"
        cache.get(cacheKey)?.let {
            view.setTag(R.id.tag_image_key, cacheKey)
            view.setImageBitmap(it)
            return
        }
        view.setTag(R.id.tag_image_key, cacheKey)
        view.setImageResource(placeholder)
        val job = scope.launch {
            val bitmap = withContext(Dispatchers.Default) { ImageCodec.decodeBase64(base64) } ?: return@launch
            cache.put(cacheKey, bitmap)
            // The view may have been recycled for another item meanwhile.
            if (view.getTag(R.id.tag_image_key) == cacheKey) view.setImageBitmap(bitmap)
        }
        view.setTag(R.id.tag_image_job, job)
    }
}
