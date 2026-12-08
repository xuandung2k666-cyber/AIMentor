/**
 * UserXpDao.kt — Tầng Data / Room
 *
 * Mục đích: Truy vấn bảng "user_xp" — sự kiện cộng XP của người dùng.
 * Dùng trong tab Tiến độ để hiển thị tổng XP, cấp độ, huy hiệu (Giai đoạn 9).
 *
 * Liên quan: UserXpEntity.kt, AppDatabase.kt, GamificationRepository.kt
 */
package com.example.aimentor.data.local.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * DAO cho bảng user_xp.
 */
@Dao
interface UserXpDao {

    /**
     * Chèn 1 sự kiện cộng XP.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: UserXpEntity)

    /**
     * Tính tổng XP của user — dùng để xác định cấp độ hiện tại.
     * SUM() trả về Long? (nullable nếu chưa có sự kiện nào).
     */
    @Query("SELECT SUM(xp_earned) FROM user_xp WHERE uid = :uid")
    suspend fun getTotalXp(uid: String): Long?

    /**
     * Lấy lịch sử XP theo thời gian (Flow tự cập nhật khi có XP mới).
     */
    @Query("SELECT * FROM user_xp WHERE uid = :uid ORDER BY created_at DESC LIMIT 50")
    fun getRecentXp(uid: String): Flow<List<UserXpEntity>>

    /**
     * Xóa toàn bộ XP của user (khi xóa tài khoản).
     */
    @Query("DELETE FROM user_xp WHERE uid = :uid")
    suspend fun deleteAllByUid(uid: String)
}
