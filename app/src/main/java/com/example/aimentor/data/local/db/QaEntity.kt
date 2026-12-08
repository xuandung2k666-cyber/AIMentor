/**
 * QaEntity.kt — Tầng Data / Room
 *
 * Mục đích: Định nghĩa bảng (table) "qa_history" trong SQLite cục bộ.
 * Mỗi đối tượng QaEntity = 1 dòng trong bảng = 1 cặp câu hỏi–câu trả lời.
 *
 * Lý do dùng Room thay vì SQLite thuần:
 * - Type-safe: truy vấn SQL được kiểm tra lúc compile, không bị crash runtime
 * - Tích hợp coroutines và Flow: tự động cập nhật UI khi DB thay đổi
 * - Migration tự động khi thêm cột mới
 *
 * Liên quan: QaDao.kt (truy vấn), AppDatabase.kt (đăng ký), QaRepository.kt (sử dụng)
 */
package com.example.aimentor.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entity Room — ánh xạ tới bảng "qa_history" trong SQLite.
 *
 * @Entity(tableName = "qa_history") → Room tạo bảng tên "qa_history"
 * @Index(value = ["uid"]) → tạo index trên cột uid để truy vấn theo user nhanh hơn
 * @Index(value = ["question_normalized"]) → index cho cache lookup (Giai đoạn 6)
 *
 * Thuật ngữ:
 * - Primary Key: khóa chính, mỗi dòng có giá trị duy nhất (UUID ở đây)
 * - UUID: chuỗi ngẫu nhiên 36 ký tự đảm bảo không trùng kể cả khi offline
 * - Nullable: cột có thể null (ảnh, môn học có thể chưa xác định)
 */
@Entity(
    tableName = "qa_history",
    indices = [
        Index(value = ["uid"]),
        Index(value = ["question_normalized"])
    ]
)
data class QaEntity(
    /** Khóa chính — UUID tạo khi insert, đảm bảo unique kể cả offline */
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    /** ID người dùng từ Firebase Auth (hoặc local fallback) — để lọc theo user */
    @ColumnInfo(name = "uid")
    val uid: String,

    /** Câu hỏi gốc người dùng nhập (giữ nguyên định dạng để hiển thị) */
    @ColumnInfo(name = "question_text")
    val questionText: String,

    /**
     * Câu hỏi đã chuẩn hóa: chữ thường, bỏ dấu câu, bỏ khoảng trắng thừa.
     * Dùng để so khớp cache — tránh hỏi AI lại câu giống hệt nhau (Giai đoạn 6).
     * Ví dụ: "Phương trình bậc 2 là gì?" → "phuong trinh bac 2 la gi"
     */
    @ColumnInfo(name = "question_normalized")
    val questionNormalized: String,

    /** Toàn bộ câu trả lời AI dạng văn bản (Markdown) */
    @ColumnInfo(name = "answer_body")
    val answerBody: String,

    /** Môn học AI nhận diện: "Toán", "Lý", "Hóa", ... (nullable nếu chưa xác định) */
    @ColumnInfo(name = "subject")
    val subject: String? = null,

    /** Độ khó AI đánh giá: "Cơ bản", "Trung bình", "Nâng cao" */
    @ColumnInfo(name = "difficulty")
    val difficulty: String? = null,

    /** true nếu câu hỏi có kèm ảnh */
    @ColumnInfo(name = "has_image")
    val hasImage: Boolean = false,

    /** true nếu người dùng đã đánh dấu bookmark để xem lại */
    @ColumnInfo(name = "is_bookmarked")
    val isBookmarked: Boolean = false,

    /**
     * true nếu câu hỏi được hỏi khi offline — chưa gọi AI thành công.
     * WorkManager sẽ retry khi có mạng (Giai đoạn 5).
     */
    @ColumnInfo(name = "is_offline_pending")
    val isOfflinePending: Boolean = false,

    /** Thời gian tạo (milliseconds từ epoch) — dùng để sắp xếp theo thời gian */
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    /**
     * Danh sách các FollowUp outputs đã tải (JSON list).
     * Ví dụ: ["Giải thích đơn giản: ...", "Cách giải khác: ..."]
     * Dùng TypeConverter để lưu List<String> vào SQLite.
     */
    @ColumnInfo(name = "follow_up_outputs")
    val followUpOutputs: List<String> = emptyList()
)
