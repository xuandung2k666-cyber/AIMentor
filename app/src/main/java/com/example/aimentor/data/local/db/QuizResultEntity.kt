/**
 * QuizResultEntity.kt — Tầng Data / Room
 *
 * Mục đích: Lưu kết quả mỗi lần làm quiz (Giai đoạn 7) vào SQLite cục bộ.
 * Mỗi dòng = 1 lần chơi quiz, bao gồm điểm số, số câu đúng, môn học.
 *
 * Lý do lưu local: cho phép xem thống kê tiến độ dù offline (Giai đoạn 8).
 *
 * Liên quan: QuizResultDao.kt, AppDatabase.kt, PracticeViewModel.kt, ProgressViewModel.kt
 */
package com.example.aimentor.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entity Room cho bảng "quiz_results".
 *
 * Thiết kế: lưu tổng hợp (tổng câu, câu đúng, môn) thay vì từng câu
 * để đơn giản hoá truy vấn thống kê trong tab Tiến độ.
 */
@Entity(
    tableName = "quiz_results",
    indices = [Index(value = ["uid"])]
)
data class QuizResultEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    /** ID người dùng */
    @ColumnInfo(name = "uid")
    val uid: String,

    /** Môn học của bài quiz (lấy từ QaEntity subject) */
    @ColumnInfo(name = "subject")
    val subject: String,

    /** Tổng số câu hỏi trong bài quiz */
    @ColumnInfo(name = "total_questions")
    val totalQuestions: Int,

    /** Số câu trả lời đúng */
    @ColumnInfo(name = "correct_answers")
    val correctAnswers: Int,

    /** Điểm phần trăm: correctAnswers * 100 / totalQuestions */
    @ColumnInfo(name = "score_percent")
    val scorePercent: Int,

    /** Thời điểm làm quiz (ms từ epoch) */
    @ColumnInfo(name = "completed_at")
    val completedAt: Long = System.currentTimeMillis()
)
