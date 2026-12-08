package com.example.aimentor.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * AccountDao.kt — Tầng Data / Room
 *
 * Mục đích: Truy vấn danh sách tất cả tài khoản đã tạo và lưu trong hệ thống.
 *
 * Liên quan tới: `AccountEntity.kt`, `AppDatabase.kt`, `AuthRepository.kt`.
 */
@Dao
interface AccountDao {

    /**
     * Lưu hoặc cập nhật thông tin tài khoản vào hệ thống khi đăng ký hoặc đăng nhập.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    /**
     * Theo dõi danh sách toàn bộ tài khoản đã tạo trong hệ thống, sắp xếp mới nhất lên đầu.
     */
    @Query("SELECT * FROM system_accounts ORDER BY createdAt DESC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    /**
     * Cập nhật thời điểm đăng nhập gần nhất cho tài khoản.
     */
    @Query("UPDATE system_accounts SET lastLoginAt = :timestamp WHERE uid = :uid")
    suspend fun updateLastLogin(uid: String, timestamp: Long)

    /**
     * Xóa tài khoản khỏi hệ thống khi người dùng yêu cầu xóa dữ liệu tài khoản.
     */
    @Query("DELETE FROM system_accounts WHERE uid = :uid")
    suspend fun deleteAccountByUid(uid: String)
}
