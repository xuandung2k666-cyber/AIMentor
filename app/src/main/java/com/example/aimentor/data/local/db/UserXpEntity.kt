/**
 * UserXpEntity.kt — Tầng Data / Room
 *
 * Mục đích: Lưu điểm kinh nghiệm (XP) của người dùng vào SQLite cục bộ.
 * Mỗi dòng = 1 sự kiện cộng XP (hỏi câu, xem lại, làm quiz).
 *
 * Lý do lưu local: cho phép tính tổng XP offline, đồng bộ Firestore sau (Giai đoạn 9).
 *
 * Liên quan: UserXpDao.kt, AppDatabase.kt, GamificationRepository.kt
 */
package com.example.aimentor.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entity Room cho bảng "user_xp".
 * Lưu từng sự kiện cộng XP để có lịch sử chi tiết và tránh mất dữ liệu.
 */
@Entity(
    tableName = "user_xp",
    indices = [Index(value = ["uid"])]
)
data class UserXpEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "uid")
    val uid: String,

    /**
     * Loại sự kiện: "ask" (hỏi câu), "review" (xem lại), "quiz" (làm quiz).
     * Dùng string thay enum để tránh phức tạp hóa TypeConverter.
     */
    @ColumnInfo(name = "event_type")
    val eventType: String,

    /** Số XP cộng thêm cho sự kiện này */
    @ColumnInfo(name = "xp_earned")
    val xpEarned: Int,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
