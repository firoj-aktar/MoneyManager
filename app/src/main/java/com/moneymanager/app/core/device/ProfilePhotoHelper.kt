package com.moneymanager.app.core.device

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Offline profile photo encoder/decoder.
 * Resizes user-picked images to a crisp 200x200 JPEG and stores them as Base64
 * inside the user's AES-256-GCM encrypted vault (zero extra storage permissions,
 * automatically included in encrypted backups).
 */
object ProfilePhotoHelper {

    private const val AVATAR_PX = 200
    private const val JPEG_QUALITY = 76

    suspend fun loadAndEncodeAvatar(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                } ?: error("Could not read selected image.")

                val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while (maxDim / (sampleSize * 2) >= AVATAR_PX) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: error("Unsupported or corrupted image file.")

                val side = minOf(raw.width, raw.height).coerceAtLeast(1)
                val x = (raw.width - side) / 2
                val y = (raw.height - side) / 2
                val square = Bitmap.createBitmap(raw, x, y, side, side)
                val scaled = Bitmap.createScaledBitmap(square, AVATAR_PX, AVATAR_PX, true)

                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                if (square !== raw) square.recycle()
                if (scaled !== square) scaled.recycle()
                raw.recycle()

                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
        }

    fun decodeAvatarBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    fun initialsOf(displayName: String): String =
        displayName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "MM" }
}

@Composable
fun UserProfileAvatar(
    displayName: String,
    photoBase64: String?,
    size: Dp = 36.dp,
    backgroundColor: Color = Color.White,
    contentColor: Color = Color(0xFF5F259F),
    borderColor: Color = Color(0xFFD8B4FE),
    borderWidth: Dp = 1.5.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(photoBase64) { ProfilePhotoHelper.decodeAvatarBitmap(photoBase64) }
    val initials = remember(displayName) { ProfilePhotoHelper.initialsOf(displayName) }
    val baseMod = modifier
        .size(size)
        .clip(CircleShape)
        .background(backgroundColor)
        .border(borderWidth, borderColor, CircleShape)
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)

    Box(modifier = baseMod, contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = (size.value * 0.36f).sp
                ),
                fontWeight = FontWeight.ExtraBold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
