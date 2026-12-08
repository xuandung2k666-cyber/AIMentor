/**
 * CacheLogEntity.kt — Tầng Data / Room
 *
 * Mục đích: Ghi lại mỗi lần tra cache câu hỏi (hit = tìm thấy, miss = phải gọi AI).
 * Dữ liệu này dùng để thống kê "tỷ lệ tiết kiệm AI" trong tab Cài đặt (Giai đoạn 6).
 *
 * Lý do thiết kế: ghi log riêng (không gộp vào QaEntity) để tránh làm phức tạp
 * bảng chính và dễ truy vấn COUNT trong khoảng thời gian 24h.
 *
 * Liên quan: CacheLogDao.kt, AppDatabase.kt, GeminiAskAiRepository.kt, SettingsScreen.kt
 */
package com.example.aimentor.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity Room cho bảng "cache_log".
 * Mỗi dòng = 1 lần tra cache (thành công hoặc thất bại).
 */
@Entity(tableName = "cache_log")
data class CacheLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    /** true = cache hit (trả kết quả cũ), false = cache miss (phải gọi Gemini) */
    @ColumnInfo(name = "is_hit")
    val isHit: Boolean,

    /** Câu hỏi đã chuẩn hóa — để debug, không dùng để quyết định logic */
    @ColumnInfo(name = "normalized_question")
    val normalizedQuestion: String,

    /** Thời điểm tra cache (ms từ epoch) — dùng để lọc theo 24h */
    @ColumnInfo(name = "timestamp")
    val timestamp: Long = System.currentTimeMillis()
)
