package com.campusconnect.app.util.image

import android.content.Context
import android.net.Uri

/** Turns the photos on a form into [PreparedImages]. An interface so ViewModel tests can fake it. */
interface ImagePreparer {
    /** [kept] = photos already saved (Base64), then the newly [picked] ones. */
    suspend fun prepare(kept: List<String>, picked: List<Uri>): PreparedImages

    /** A small copy of an item's thumbnail for a chat, or "" (see [ImageCodec.chatThumb]). */
    suspend fun chatThumb(base64: String): String
}

/** The real [ImagePreparer]: reads picked photos through the app's ContentResolver. */
class AndroidImagePreparer(context: Context) : ImagePreparer {
    private val resolver = context.applicationContext.contentResolver

    override suspend fun prepare(kept: List<String>, picked: List<Uri>): PreparedImages =
        ImageCodec.prepare(resolver, kept, picked)

    override suspend fun chatThumb(base64: String): String = ImageCodec.chatThumb(base64)
}
