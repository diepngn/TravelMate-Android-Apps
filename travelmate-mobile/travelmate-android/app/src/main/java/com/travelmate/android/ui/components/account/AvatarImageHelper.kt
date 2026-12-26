package com.travelmate.android.ui.components.account

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import kotlin.math.min

data class PreparedAvatarUpload(
    val previewBitmap: Bitmap,
    val multipartPart: MultipartBody.Part
)

/**
 * Chuẩn hóa ảnh đại diện được chọn từ Android Photo Picker:
 * - Cắt vuông trung tâm và thu nhỏ về 512×512px.
 * - Nén thành JPEG thuần không mang EXIF/GPS trước khi upload lên Backend.
 */
object AvatarImageHelper {

    private const val TARGET_SIZE_PX = 512

    fun prepareSquareAvatar(context: Context, uri: Uri): Result<PreparedAvatarUpload> = runCatching {
        val rawBitmap = decodeScaledBitmap(context, uri)
            ?: throw IllegalStateException("Không thể đọc ảnh đã chọn.")

        val squareSize = min(rawBitmap.width, rawBitmap.height)
        val xOffset = (rawBitmap.width - squareSize) / 2
        val yOffset = (rawBitmap.height - squareSize) / 2
        val cropped = Bitmap.createBitmap(rawBitmap, xOffset, yOffset, squareSize, squareSize)
        if (cropped != rawBitmap) {
            rawBitmap.recycle()
        }

        val finalSize = min(TARGET_SIZE_PX, squareSize.coerceAtLeast(128))
        val scaled = if (cropped.width != finalSize || cropped.height != finalSize) {
            Bitmap.createScaledBitmap(cropped, finalSize, finalSize, true).also {
                if (it != cropped) cropped.recycle()
            }
        } else {
            cropped
        }

        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, baos)
        val jpegBytes = baos.toByteArray()
        val requestBody = jpegBytes.toRequestBody("image/jpeg".toMediaType())
        val part = MultipartBody.Part.createFormData("avatarFile", "avatar.jpg", requestBody)
        PreparedAvatarUpload(previewBitmap = scaled, multipartPart = part)
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > 1024) {
                    val sample = (maxSide / 1024).coerceAtLeast(1)
                    decoder.setTargetSampleSize(sample)
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            var inSample = 1
            while (maxSide / inSample > 1024) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    }
}
