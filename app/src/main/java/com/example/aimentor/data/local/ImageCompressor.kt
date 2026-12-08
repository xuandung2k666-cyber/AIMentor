package com.example.aimentor.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.aimentor.data.model.CompressedImagePayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * File: ImageCompressor.kt
 * Tầng: Data (Local) — tạo file tạm cho Camera qua `FileProvider` và nén ảnh từ Camera/Thư viện
 * trước khi gửi lên Gemini API.
 * Liên quan tới: `AndroidManifest.xml`, `file_paths.xml`, `AskAiModels.kt`, `AskAiViewModel.kt`.
 *
 * Lý do thiết kế:
 * Ảnh chụp từ điện thoại ngày nay thường nặng 5MB–12MB (4000x3000 px). Nếu gửi trực tiếp lên
 * API sẽ rất chậm, tốn 4G và dễ gây lỗi hết bộ nhớ (`OutOfMemoryError`). Ta giảm kích thước
 * tối đa xuống 1024px và nén JPEG chất lượng 80% để ảnh nhẹ (~100-250KB) mà chữ vẫn rõ nét.
 */
object ImageCompressor {

    private const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 80

    /**
     * Tạo một `Uri` an toàn trỏ tới file tạm trong `cacheDir/camera/` để ứng dụng Camera ghi ảnh vào.
     *
     * @param context Context ứng dụng.
     * @return `Uri` dạng `content://...` được cấp phép bởi `FileProvider`.
     */
    fun createTempCameraImageUri(context: Context): Uri {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val imageFile = File(cameraDir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )
    }

    /**
     * Đọc ảnh từ `Uri`, thu nhỏ kích thước an toàn rồi nén thành JPEG Base64 trên luồng IO.
     *
     * @param context Context để mở `ContentResolver`.
     * @param uri Đường dẫn ảnh từ Camera hoặc Thư viện.
     * @return [CompressedImagePayload] hoặc `null` nếu không đọc được file ảnh.
     */
    suspend fun compressUri(context: Context, uri: Uri): CompressedImagePayload? =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver

            // Bước 1: Chỉ đọc kích thước gốc (inJustDecodeBounds = true) chưa nạp pixel vào RAM
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@withContext null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            // Bước 2: Tính hệ số thu nhỏ theo lũy thừa của 2 để tránh tràn RAM khi giải mã
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }

            val sampledBitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            // Bước 3: Thu nhỏ chính xác cạnh dài nhất về <= MAX_DIMENSION_PX
            val scaledBitmap = scaleDownIfNeeded(sampledBitmap, MAX_DIMENSION_PX)
            if (scaledBitmap !== sampledBitmap) {
                sampledBitmap.recycle()
            }

            // Bước 4: Nén ra mảng byte JPEG và mã hóa Base64 (NO_WRAP để không chèn xuống dòng thừa)
            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
            scaledBitmap.recycle()

            val compressedBytes = outputStream.toByteArray()
            val base64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
            CompressedImagePayload(
                base64Jpeg = base64,
                mimeType = "image/jpeg",
                sizeKb = (compressedBytes.size / 1024).coerceAtLeast(1)
            )
        }

    /**
     * Giải mã một `Uri` thành ảnh thu nhỏ vừa đủ để hiển thị preview trên giao diện Compose.
     */
    suspend fun loadPreviewBitmap(context: Context, uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 720)
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
        }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while (width / inSampleSize > maxDim * 2 || height / inSampleSize > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxCurrent = maxOf(bitmap.width, bitmap.height)
        if (maxCurrent <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxCurrent.toFloat()
        val targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}
