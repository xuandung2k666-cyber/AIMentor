/**
 * QuizResultDao.kt — Tầng Data / Room
 *
 * Mục đích: Truy vấn bảng "quiz_results" — lưu kết quả làm quiz.
 * Dùng trong tab Tiến độ để thống kê tỷ lệ đúng và lịch sử luyện tập.
 *
 * Liên quan: QuizResultEntity.kt, AppDatabase.kt, ProgressViewModel.kt
 */
package com.example.aimentor.data.local.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * DAO cho bảng quiz_results.
 */
@Dao
interface QuizResultDao {

    /**
     * Lưu kết quả 1 lần làm quiz.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(result: QuizResultEntity)

    /**
     * Lấy toàn bộ kết quả quiz của user, mới nhất trước.
     * Flow tự động cập nhật khi có quiz mới.
     */
    @Query("SELECT * FROM quiz_results WHERE uid = :uid ORDER BY completed_at DESC")
    fun getAllByUid(uid: String): Flow<List<QuizResultEntity>>

    /**
     * Tính điểm trung bình (phần trăm đúng) trên tất cả quiz của user.
     * AVG() trả về Double? (nullable vì có thể chưa có quiz nào).
     */
    @Query("SELECT AVG(score_percent) FROM quiz_results WHERE uid = :uid")
    suspend fun getAverageScore(uid: String): Double?

    /**
     * Đếm tổng số quiz đã hoàn thành của user.
     */
    @Query("SELECT COUNT(*) FROM quiz_results WHERE uid = :uid")
    suspend fun countByUid(uid: String): Int

    /**
     * Xóa toàn bộ quiz của user (khi xóa tài khoản).
     */
    @Query("DELETE FROM quiz_results WHERE uid = :uid")
    suspend fun deleteAllByUid(uid: String)
}
