/**
 * CacheLogDao.kt — Tầng Data / Room
 *
 * Mục đích: Truy vấn bảng "cache_log" — ghi lại lịch sử tra cache câu hỏi.
 * Dùng để thống kê "cache hit rate" trong màn hình Cài đặt (Giai đoạn 6).
 *
 * Liên quan: CacheLogEntity.kt, AppDatabase.kt, GeminiAskAiRepository.kt, SettingsScreen.kt
 */
package com.example.aimentor.data.local.db

import androidx.room.*

/**
 * DAO cho bảng cache_log.
 */
@Dao
interface CacheLogDao {

    /**
     * Chèn 1 bản ghi log cache (hit hoặc miss).
     */
    @Insert
    suspend fun insert(log: CacheLogEntity)

    /**
     * Đếm số lần cache HIT trong 24 giờ qua.
     * @param since timestamp của 24 giờ trước (System.currentTimeMillis() - 86400000)
     */
    @Query("SELECT COUNT(*) FROM cache_log WHERE is_hit = 1 AND timestamp >= :since")
    suspend fun countHits(since: Long): Int

    /**
     * Đếm số lần cache MISS (phải gọi AI) trong 24 giờ qua.
     */
    @Query("SELECT COUNT(*) FROM cache_log WHERE is_hit = 0 AND timestamp >= :since")
    suspend fun countMisses(since: Long): Int

    /**
     * Xóa log cũ hơn 7 ngày để tránh DB phình to theo thời gian.
     * Nên gọi định kỳ (ví dụ: mỗi lần mở app).
     */
    @Query("DELETE FROM cache_log WHERE timestamp < :cutoff")
    suspend fun deleteOldLogs(cutoff: Long)
}
