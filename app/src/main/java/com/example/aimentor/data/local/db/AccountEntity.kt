package com.example.aimentor.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * AccountEntity.kt — Tầng Data / Room
 *
 * Mục đích: Lưu thông tin mọi tài khoản đã được tạo vào cơ sở dữ liệu hệ thống (`system_accounts`).
 * Không lưu mật khẩu plaintext; chỉ lưu siêu dữ liệu tài khoản để quản lý, thống kê và đồng bộ.
 *
 * Liên quan tới: `AccountDao.kt`, `AppDatabase.kt`, `AuthRepository.kt`, `SettingsScreen.kt`.
 */
@Entity(tableName = "system_accounts")
data class AccountEntity(
    /** Mã định danh duy nhất của tài khoản (Firebase UID hoặc `local_...`). */
    @PrimaryKey
    val uid: String,
    /** Email đăng ký tài khoản (chuẩn hóa chữ thường). */
    val email: String,
    /** Nguồn xác thực: `"LOCAL"` hoặc `"FIREBASE"`. */
    val authProvider: String,
    /** Thời điểm tạo tài khoản (epoch millis). */
    val createdAt: Long = System.currentTimeMillis(),
    /** Thời điểm đăng nhập gần nhất (epoch millis). */
    val lastLoginAt: Long = System.currentTimeMillis()
)
