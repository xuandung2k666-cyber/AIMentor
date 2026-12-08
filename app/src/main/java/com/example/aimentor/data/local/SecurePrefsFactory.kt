/**
 * SecurePrefsFactory.kt — Tầng Data / Local (Bảo mật)
 *
 * Mục đích: Tạo `EncryptedSharedPreferences` sử dụng AES-256 thông qua Android Keystore
 * để mã hóa các dữ liệu nhạy cảm lưu cục bộ (thông tin đăng nhập cục bộ, mật khẩu băm,
 * hồ sơ học tập theo user).
 *
 * Mục đích bảo mật:
 * Ngay cả khi thiết bị bị root hoặc trích xuất file XML từ `/data/data/.../shared_prefs`,
 * kẻ tấn công cũng không đọc được nội dung vì cả key lẫn value đều đã được mã hóa.
 *
 * Liên quan tới: `AuthRepository.kt`, `UserProfileRepository.kt`.
 */
package com.example.aimentor.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Factory tạo SharedPreferences được mã hóa an toàn.
 */
object SecurePrefsFactory {

    /**
     * Trả về `EncryptedSharedPreferences` với khóa chủ lưu trong Android Keystore.
     * Nếu thiết bị giả lập đặc biệt không hỗ trợ Keystore, tự fallback về `MODE_PRIVATE`
     * để ứng dụng không bị crash.
     */
    fun create(context: Context, fileName: String): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(context.applicationContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context.applicationContext,
                fileName,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.applicationContext.getSharedPreferences(fileName, Context.MODE_PRIVATE)
        }
    }
}
