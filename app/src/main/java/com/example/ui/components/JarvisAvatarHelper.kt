package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.data.model.JarvisCharacters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object JarvisAvatarStorage {
    private const val AVATAR_FILE_NAME = "custom_jarvis_avatar.jpg"
    private val bitmapCache = LruCache<String, ImageBitmap>(4)

    fun getCachedBitmap(cacheKey: String): ImageBitmap? = bitmapCache.get(cacheKey)

    fun putCachedBitmap(cacheKey: String, bitmap: ImageBitmap) {
        bitmapCache.put(cacheKey, bitmap)
    }

    suspend fun saveAvatarFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null

            val maxDim = 640
            val scale = minOf(
                maxDim.toFloat() / rawBitmap.width.coerceAtLeast(1),
                maxDim.toFloat() / rawBitmap.height.coerceAtLeast(1),
                1f
            )
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * scale).toInt().coerceAtLeast(1),
                    (rawBitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                rawBitmap
            }

            val destFile = File(context.filesDir, AVATAR_FILE_NAME)
            FileOutputStream(destFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (scaled !== rawBitmap) {
                scaled.recycle()
            }
            rawBitmap.recycle()
            bitmapCache.evictAll()
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun clearAvatar(context: Context, path: String?) {
        try {
            bitmapCache.evictAll()
            if (!path.isNullOrBlank()) {
                File(path).delete()
            }
            File(context.filesDir, AVATAR_FILE_NAME).delete()
        } catch (_: Exception) {
        }
    }
}

@Composable
fun JarvisAvatarImage(
    customAvatarPath: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    characterId: String = "aria",
    contentScale: ContentScale = ContentScale.Crop
) {
    val customBitmapState = produceState<ImageBitmap?>(
        initialValue = customAvatarPath?.let { JarvisAvatarStorage.getCachedBitmap(it) },
        customAvatarPath
    ) {
        value = if (!customAvatarPath.isNullOrBlank()) {
            val cached = JarvisAvatarStorage.getCachedBitmap(customAvatarPath)
            if (cached != null) {
                cached
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        val file = File(customAvatarPath)
                        if (file.exists()) {
                            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()?.also { bmp ->
                                JarvisAvatarStorage.putCachedBitmap(customAvatarPath, bmp)
                            }
                        } else {
                            null
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        } else {
            null
        }
    }

    val bitmap = customBitmapState.value
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        val character = JarvisCharacters.findById(characterId)
        Image(
            painter = painterResource(id = character.avatarRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}
