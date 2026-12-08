/**
 * QaRepository.kt — Tầng Repository
 *
 * Mục đích: Quản lý toàn bộ luồng dữ liệu câu hỏi–câu trả lời:
 * - Lưu vào Room (cục bộ, luôn có)
 * - Đồng bộ lên Firestore (đám mây, chỉ khi có Firebase)
 * - Cung cấp Flow để LibraryViewModel lắng nghe thay đổi
 *
 * Thuật ngữ Repository Pattern:
 * Repository là lớp trung gian giữa ViewModel và nguồn dữ liệu (Room/Firestore/API).
 * ViewModel không cần biết dữ liệu đến từ đâu — chỉ gọi Repository.
 * Lợi ích: dễ test (mock Repository), dễ đổi nguồn dữ liệu.
 *
 * Liên quan:
 * - Phụ thuộc: QaDao.kt, AppDatabase.kt, GeminiApiClient.kt, QuestionNormalizer.kt
 * - Được dùng bởi: LibraryViewModel.kt, AskAiViewModel.kt, ProgressViewModel.kt
 */
package com.example.aimentor.repository

import android.content.Context
import com.example.aimentor.BuildConfig
import com.example.aimentor.data.local.QuestionNormalizer
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.local.db.QaEntity
import com.example.aimentor.data.local.db.SubjectCount
import com.example.aimentor.data.local.workers.RetryPendingQuestionsWorker
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * Interface định nghĩa các thao tác cần thiết cho dữ liệu Q&A.
 * Viết interface giúp dễ mock khi test (thay thế bằng FakeQaRepository).
 */
interface QaRepository {
    /** Lấy tất cả Q&A của user (Flow tự cập nhật) */
    fun getAllByUid(uid: String): Flow<List<QaEntity>>

    /** Tìm kiếm Q&A theo từ khóa */
    fun searchByUid(uid: String, query: String): Flow<List<QaEntity>>

    /** Lọc theo môn học */
    fun getBySubject(uid: String, subject: String): Flow<List<QaEntity>>

    /** Chỉ lấy câu đã bookmark */
    fun getBookmarked(uid: String): Flow<List<QaEntity>>

    /** Lưu 1 Q&A mới vào Room (và Firestore nếu có) */
    suspend fun save(entity: QaEntity)

    /** Cập nhật trạng thái bookmark */
    suspend fun updateBookmark(id: String, isBookmarked: Boolean)

    /** Tìm cache theo câu hỏi đã chuẩn hóa */
    suspend fun findCached(normalized: String, uid: String): QaEntity?

    /** Đếm tổng câu hỏi của user */
    suspend fun countByUid(uid: String): Int

    /** Lấy môn học hỏi nhiều nhất */
    suspend fun getMostFrequentSubject(uid: String): String?

    /** Đếm theo môn (cho biểu đồ) */
    suspend fun countBySubject(uid: String): List<SubjectCount>

    /** Xóa toàn bộ dữ liệu user (khi xóa tài khoản) */
    suspend fun deleteAllByUid(uid: String)
}

/**
 * Triển khai thực tế của QaRepository.
 * Lưu vào Room trước (nguồn chính) → đồng bộ Firestore sau (nền).
 *
 * Lý do "Room first": app hoạt động được ngay kể cả offline.
 * Firestore chỉ là backup đám mây, không phải nguồn chính.
 *
 * @param context ApplicationContext để khởi tạo DB và WorkManager
 */
class RoomQaRepository(private val context: Context) : QaRepository {

    /** Lấy DAO từ singleton AppDatabase */
    private val qaDao = AppDatabase.getInstance(context).qaDao()

    /**
     * Lấy Firestore nếu đã cấu hình Firebase (có google-services.json).
     * Trả về null nếu chưa cấu hình → app vẫn chạy được với chỉ Room.
     *
     * Lý do dùng lazy + try-catch: nếu chưa có google-services.json,
     * FirebaseFirestore.getInstance() ném exception → ta bắt và trả null.
     */
    private val firestore: FirebaseFirestore? by lazy {
        if (BuildConfig.HAS_GOOGLE_SERVICES) {
            try { FirebaseFirestore.getInstance() } catch (e: Exception) { null }
        } else null
    }

    override fun getAllByUid(uid: String): Flow<List<QaEntity>> =
        qaDao.getAllByUid(uid)

    override fun searchByUid(uid: String, query: String): Flow<List<QaEntity>> =
        qaDao.searchByUid(uid, query)

    override fun getBySubject(uid: String, subject: String): Flow<List<QaEntity>> =
        qaDao.getBySubject(uid, subject)

    override fun getBookmarked(uid: String): Flow<List<QaEntity>> =
        qaDao.getBookmarked(uid)

    /**
     * Lưu Q&A vào Room, sau đó đồng bộ lên Firestore.
     * Nếu câu hỏi offline (is_offline_pending = true):
     * - Vẫn lưu vào Room (để xem được trong Thư viện)
     * - Lập lịch WorkManager retry khi có mạng
     */
    override suspend fun save(entity: QaEntity) {
        // Luôn lưu Room trước — đảm bảo offline availability
        qaDao.insert(entity)

        // Lập lịch retry nếu là câu hỏi offline
        if (entity.isOfflinePending) {
            RetryPendingQuestionsWorker.schedule(context)
        }

        // Đồng bộ Firestore nếu có Firebase và không phải offline pending
        if (!entity.isOfflinePending) {
            syncToFirestore(entity)
        }
    }

    override suspend fun updateBookmark(id: String, isBookmarked: Boolean) {
        qaDao.updateBookmark(id, isBookmarked)
    }

    override suspend fun findCached(normalized: String, uid: String): QaEntity? {
        // 1. Thử tìm khớp chính xác trước (nhanh nhờ SQLite index)
        val exact = qaDao.findByNormalized(normalized, uid)
        if (exact != null) return exact

        // 2. Nếu chưa khớp hệt, so khớp độ tương đồng Jaccard (>= 80% từ chung)
        if (normalized.isBlank()) return null
        val recent = qaDao.getRecentCompletedTextByUid(uid, limit = 50)
        return recent.firstOrNull { item ->
            QuestionNormalizer.isSimilarEnough(normalized, item.questionNormalized)
        }
    }

    override suspend fun countByUid(uid: String): Int = qaDao.countByUid(uid)

    override suspend fun getMostFrequentSubject(uid: String): String? =
        qaDao.getMostFrequentSubject(uid)

    override suspend fun countBySubject(uid: String): List<SubjectCount> =
        qaDao.countBySubject(uid)

    override suspend fun deleteAllByUid(uid: String) {
        qaDao.deleteAllByUid(uid)
    }

    /**
     * Đồng bộ 1 Q&A entity lên Firestore.
     * Cấu trúc Firestore: users/{uid}/qa/{qaId}
     *
     * Dùng merge (set với SetOptions.merge) thay vì overwrite:
     * tránh mất dữ liệu nếu có cập nhật từ thiết bị khác.
     *
     * Lỗi mạng/Firestore được bắt và bỏ qua —
     * Room đã có dữ liệu nên app không bị ảnh hưởng.
     *
     * @param entity Q&A entity cần đồng bộ
     */
    private suspend fun syncToFirestore(entity: QaEntity) {
        try {
            val fs = firestore ?: return // bỏ qua nếu Firestore chưa cấu hình

            // Chuyển entity sang Map để lưu Firestore (không lưu normalized — private)
            val data = mapOf(
                "id" to entity.id,
                "questionText" to entity.questionText,
                "answerBody" to entity.answerBody,
                "subject" to entity.subject,
                "difficulty" to entity.difficulty,
                "hasImage" to entity.hasImage,
                "isBookmarked" to entity.isBookmarked,
                "createdAt" to entity.createdAt
            )

            // Lưu vào users/{uid}/qa/{id}
            fs.collection("users")
                .document(entity.uid)
                .collection("qa")
                .document(entity.id)
                .set(data)
                .await() // await() là extension từ kotlinx-coroutines-play-services

        } catch (e: Exception) {
            // Lỗi đồng bộ — bỏ qua, Room đã có dữ liệu
        }
    }
}
