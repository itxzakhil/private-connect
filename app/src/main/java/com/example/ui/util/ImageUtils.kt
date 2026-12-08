package com.example.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream

object ImageUtils {
    fun compressUriToBase64(context: Context, uri: Uri, maxDim: Int = 180, quality: Int = 65): String? {
        return runCatching {
            val stream = context.contentResolver.openInputStream(uri) ?: return null
            val original = stream.use { BitmapFactory.decodeStream(it) } ?: return null
            val scale = minOf(
                maxDim.toFloat() / original.width.coerceAtLeast(1),
                maxDim.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val w = (original.width * scale).toInt().coerceAtLeast(1)
            val h = (original.height * scale).toInt().coerceAtLeast(1)
            val resized = if (w != original.width || h != original.height) {
                Bitmap.createScaledBitmap(original, w, h, true)
            } else original
            val out = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val bytes = out.toByteArray()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun readFileSummary(context: Context, uri: Uri): Pair<String, String> {
        var name = "Document"
        var sizeLabel = "Encrypted file"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) {
                    val bytes = cursor.getLong(sizeIdx)
                    sizeLabel = when {
                        bytes >= 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
                        bytes >= 1024 -> "${bytes / 1024} KB"
                        else -> "$bytes B"
                    }
                }
            }
        }
        return name to sizeLabel
    }
}
