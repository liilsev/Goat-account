package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.DrawableRes
import com.example.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

enum class GoatAvatar(
    val key: String,
    val label: String,
    @DrawableRes val drawableRes: Int,
) {
    EMERALD("goat_avatar:emerald", "Emerald", R.drawable.goat_avatar_emerald_1798309197561),
    GOLD("goat_avatar:gold", "Royal Gold", R.drawable.goat_avatar_gold_1798309198156),
    SKY("goat_avatar:sky", "Cyber Sky", R.drawable.goat_avatar_sky_1798309201089),
    CRIMSON("goat_avatar:crimson", "Crimson", R.drawable.goat_avatar_crimson_1798309199213);

    companion object {
        fun fromKey(raw: String?): GoatAvatar? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) }
        }

        fun isBuiltIn(raw: String?): Boolean = fromKey(raw) != null
    }
}

/**
 * Copies a user-picked image from the Android Photo Picker into the app's private
 * internal storage directory, downscaled to a crisp avatar size so no storage
 * permissions are needed and the image remains readable across restarts.
 */
fun savePickedAvatarToInternalStorage(
    context: Context,
    userId: String,
    uri: Uri,
): String? = runCatching {
    val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(32).ifBlank { "user" }
    val avatarDir = File(context.applicationContext.filesDir, "avatars").apply { mkdirs() }

    // Decode bounds first to avoid OOM on high-resolution gallery photos
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOpts)
    } ?: return null

    val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
    var sampleSize = 1
    while (maxDim / sampleSize > 768) {
        sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: return null

    // Clean up older custom avatar files for this user
    avatarDir.listFiles { file -> file.name.startsWith("avatar_${safeUid}_") }?.forEach {
        it.delete()
    }

    val targetFile = File(avatarDir, "avatar_${safeUid}_${System.currentTimeMillis()}.jpg")
    FileOutputStream(targetFile).use { out ->
        decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
    }
    decoded.recycle()
    targetFile.absolutePath
}.getOrNull()
