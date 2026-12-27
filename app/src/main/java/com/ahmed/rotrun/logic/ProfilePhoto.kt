package com.ahmed.rotrun.logic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** Name and photo helpers matching iOS ProfileIdentity. Storage path stays `{user_id}.jpg` in `avatars`. */
object ProfilePhoto {
    const val maxJPEGBytes = 2 * 1024 * 1024

    fun publicAvatarURL(projectURL: String, userID: String): String =
        "${projectURL.trimEnd('/')}/storage/v1/object/public/avatars/$userID.jpg"

    /** Board name is first name and last initial, matching iOS AccountDisplayName. */
    fun composedName(given: String, family: String): String? {
        val first = clean(given) ?: return null
        val last = clean(family) ?: return null
        val initial = last.firstOrNull() ?: return null
        val name = "$first ${initial.uppercaseChar()}.".take(40).trim()
        if (name.isEmpty() || name.equals("You", ignoreCase = true)) return null
        return name
    }

    fun boardName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains("@") || trimmed.equals("You", ignoreCase = true)) return null
        return trimmed.take(40)
    }

    private fun clean(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty() || value.contains("@")) return null
        return value
    }

    fun jpegBytes(bytes: ByteArray): ByteArray? {
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        var edge = 512
        while (edge >= 128) {
            val scaled = scale(decoded, edge)
            var quality = 82
            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val data = out.toByteArray()
                if (data.size <= maxJPEGBytes) {
                    if (scaled !== decoded) scaled.recycle()
                    decoded.recycle()
                    return data
                }
                quality -= 12
            }
            if (scaled !== decoded) scaled.recycle()
            edge /= 2
        }
        decoded.recycle()
        return null
    }

    private fun scale(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxEdge) return source
        val scale = maxEdge.toFloat() / longest.toFloat()
        val width = max(1, (source.width * scale).toInt())
        val height = max(1, (source.height * scale).toInt())
        return Bitmap.createScaledBitmap(source, width, height, true)
    }
}
