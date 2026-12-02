package com.v2ray.ang.ui.mobile.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.v2ray.ang.AppConfig
import com.v2ray.ang.util.LogUtil
import java.io.File
import java.io.IOException

/** The photo behind the app: a copy of the picked picture, scaled to the size of a screen. */
internal object BackdropPhoto {
    private const val FILE_NAME = "backdrop.jpg"
    private const val LONG_SIDE = 1600

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    /** Reads and writes files, so it runs off the main thread. */
    fun load(context: Context): Bitmap? = try {
        BitmapFactory.decodeFile(file(context).path)
    } catch (error: OutOfMemoryError) {
        LogUtil.e(AppConfig.TAG, "Backdrop photo is too large to show", error)
        null
    }

    /** Copies [uri] into the app; false when the picture cannot be read. Runs off the main thread. */
    fun save(context: Context, uri: Uri): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return false
            var sample = 1
            while (longest / (sample * 2) >= LONG_SIDE) sample *= 2
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return false
            // Written beside the final name first, so a failure keeps the previous photo.
            val temporary = File(context.filesDir, "$FILE_NAME.tmp")
            temporary.outputStream().use { decoded.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            decoded.recycle()
            temporary.renameTo(file(context))
        } catch (error: IOException) {
            LogUtil.e(AppConfig.TAG, "Cannot copy the backdrop photo", error)
            false
        } catch (error: SecurityException) {
            LogUtil.e(AppConfig.TAG, "No access to the picked backdrop photo", error)
            false
        } catch (error: OutOfMemoryError) {
            LogUtil.e(AppConfig.TAG, "Backdrop photo is too large", error)
            false
        }
    }
}
