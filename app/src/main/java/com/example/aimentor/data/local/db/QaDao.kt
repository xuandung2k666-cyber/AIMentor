/**
 * QaDao.kt — Tầng Data / Room
 *
 * Mục đích: Định nghĩa các truy vấn SQL cho bảng "qa_history".
 * DAO (Data Access Object) là interface trung gian giữa code Kotlin và SQLite.
 *
 * Lý do dùng @Dao thay vì viết SQL thủ công:
 * - Room kiểm tra cú pháp SQL lúc compile — phát hiện lỗi trước khi chạy
 * - Tự động chạy trên coroutine nếu hàm có suspend
 * - Flow<List<...>> tự động emit dữ liệu mới khi DB thay đổi → UI cập nhật tự động
 *
 * Liên quan: QaEntity.kt, AppDatabase.kt, QaRepository.kt, LibraryViewModel.kt
 */
package com.example.aimentor.data.local.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * DAO interface cho bảng qa_history.
 * Room sẽ tự sinh class implement interface này khi compile (nhờ KSP).
 */
@Dao
interface QaDao {

    /**
     * Chèn 1 bản ghi câu hỏi vào DB.
     * OnConflictStrategy.REPLACE: nếu id đã tồn tại thì ghi đè (dùng khi sync).
     * suspend = hàm bất đồng bộ, phải gọi từ coroutine hoặc viewModelScope.
     *
     * Thuật ngữ coroutine: hàm có thể tạm dừng (suspend) và tiếp tục sau
     * mà không block main thread — tránh app bị đơ khi ghi DB.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: QaEntity)

    /**
     * Lấy tất cả câu hỏi của 1 user, sắp xếp mới nhất trước.
     * Flow<List<...>>: luồng dữ liệu — tự emit lại mỗi khi DB có thay đổi.
     * collect() trong ViewModel để nhận cập nhật liên tục.
     *
     * @param uid ID người dùng hiện tại
     */
    @Query("SELECT * FROM qa_history WHERE uid = :uid ORDER BY created_at DESC")
    fun getAllByUid(uid: String): Flow<List<QaEntity>>

    /**
     * Tìm kiếm câu hỏi theo từ khóa trong nội dung câu hỏi hoặc câu trả lời.
     * LIKE '%:query%' — tìm chuỗi con bất kỳ vị trí.
     *
     * @param uid ID người dùng
     * @param query từ khóa tìm kiếm
     */
    @Query("""
        SELECT * FROM qa_history 
        WHERE uid = :uid 
        AND (question_text LIKE '%' || :query || '%' OR answer_body LIKE '%' || :query || '%')
        ORDER BY created_at DESC
    """)
    fun searchByUid(uid: String, query: String): Flow<List<QaEntity>>

    /**
     * Lọc câu hỏi theo môn học.
     * @param uid ID người dùng
     * @param subject môn học (ví dụ "Toán", "Lý")
     */
    @Query("SELECT * FROM qa_history WHERE uid = :uid AND subject = :subject ORDER BY created_at DESC")
    fun getBySubject(uid: String, subject: String): Flow<List<QaEntity>>

    /**
     * Lấy danh sách câu đã bookmark để hiển thị trong tab Thư viện.
     * @param uid ID người dùng
     */
    @Query("SELECT * FROM qa_history WHERE uid = :uid AND is_bookmarked = 1 ORDER BY created_at DESC")
    fun getBookmarked(uid: String): Flow<List<QaEntity>>

    /**
     * Cập nhật trạng thái bookmark của 1 câu.
     * Chỉ cập nhật 1 cột thay vì replace toàn bộ dòng — hiệu quả hơn.
     *
     * @param id UUID của QaEntity
     * @param isBookmarked trạng thái bookmark mới
     */
    @Query("UPDATE qa_history SET is_bookmarked = :isBookmarked WHERE id = :id")
    suspend fun updateBookmark(id: String, isBookmarked: Boolean)

    /**
     * Tìm cache: lấy câu trả lời cũ cho câu hỏi đã chuẩn hóa giống hệt.
     * Dùng trong Giai đoạn 6 để tránh gọi AI trùng lặp.
     *
     * @param normalized câu hỏi đã chuẩn hóa (lowercase, bỏ dấu câu)
     * @param uid ID người dùng (cache riêng mỗi user)
     * @return QaEntity đầu tiên khớp, hoặc null nếu chưa có
     */
    @Query("""
        SELECT * FROM qa_history 
        WHERE uid = :uid 
        AND question_normalized = :normalized 
        AND is_offline_pending = 0
        LIMIT 1
    """)
    suspend fun findByNormalized(normalized: String, uid: String): QaEntity?

    /**
     * Lấy danh sách câu hỏi gần nhất đã trả lời xong của user để so khớp độ tương đồng (cache mờ).
     */
    @Query("""
        SELECT * FROM qa_history
        WHERE uid = :uid AND is_offline_pending = 0 AND has_image = 0
        ORDER BY created_at DESC
        LIMIT :limit
    """)
    suspend fun getRecentCompletedTextByUid(uid: String, limit: Int = 50): List<QaEntity>

    /**
     * Đếm tổng số câu hỏi của user — dùng trong tab Tiến độ.
     * @param uid ID người dùng
     */
    @Query("SELECT COUNT(*) FROM qa_history WHERE uid = :uid")
    suspend fun countByUid(uid: String): Int

    /**
     * Tìm môn học được hỏi nhiều nhất — dùng để gợi ý ôn lại.
     * GROUP BY subject + ORDER BY count DESC + LIMIT 1 → môn đứng đầu.
     *
     * @param uid ID người dùng
     * @return tên môn học hoặc null nếu chưa có dữ liệu
     */
    @Query("""
        SELECT subject FROM qa_history 
        WHERE uid = :uid AND subject IS NOT NULL 
        GROUP BY subject 
        ORDER BY COUNT(*) DESC 
        LIMIT 1
    """)
    suspend fun getMostFrequentSubject(uid: String): String?

    /**
     * Đếm số câu hỏi theo từng môn — dùng để vẽ biểu đồ bar chart trong Tiến độ.
     * @param uid ID người dùng
     */
    @Query("""
        SELECT subject, COUNT(*) as count FROM qa_history 
        WHERE uid = :uid AND subject IS NOT NULL 
        GROUP BY subject 
        ORDER BY count DESC
    """)
    suspend fun countBySubject(uid: String): List<SubjectCount>

    /**
     * Lấy các câu hỏi đang chờ gửi lại khi có mạng (offline pending).
     * WorkManager sẽ dùng để retry (Giai đoạn 5).
     */
    @Query("SELECT * FROM qa_history WHERE is_offline_pending = 1 ORDER BY created_at ASC")
    suspend fun getPendingOffline(): List<QaEntity>

    /**
     * Cập nhật câu trả lời và xóa cờ offline pending sau khi retry thành công.
     * @param id UUID của QaEntity
     * @param answerBody câu trả lời nhận được từ AI
     * @param subject môn học AI nhận diện
     * @param difficulty độ khó AI đánh giá
     */
    @Query("""
        UPDATE qa_history 
        SET answer_body = :answerBody, subject = :subject, difficulty = :difficulty, is_offline_pending = 0
        WHERE id = :id
    """)
    suspend fun updateAnswer(id: String, answerBody: String, subject: String?, difficulty: String?)

    /**
     * Lấy câu hỏi đã bookmark và chưa xem lại trong X ngày (dùng cho WorkManager nhắc nhở).
     * @param uid ID người dùng
     * @param cutoffTime timestamp giới hạn (3 ngày trước = System.currentTimeMillis() - 3*24*3600*1000)
     */
    @Query("""
        SELECT * FROM qa_history 
        WHERE uid = :uid AND is_bookmarked = 1 AND created_at < :cutoffTime 
        ORDER BY created_at ASC 
        LIMIT 5
    """)
    suspend fun getOldBookmarks(uid: String, cutoffTime: Long): List<QaEntity>

    /**
     * Xóa toàn bộ dữ liệu của user (khi xóa tài khoản - Giai đoạn 11).
     */
    @Query("DELETE FROM qa_history WHERE uid = :uid")
    suspend fun deleteAllByUid(uid: String)
}

/**
 * Lớp kết quả trung gian (data class) cho truy vấn countBySubject.
 * Room tự ánh xạ kết quả SQL vào data class này (giống ResultSet trong JDBC).
 */
data class SubjectCount(
    val subject: String?,
    val count: Int
)
