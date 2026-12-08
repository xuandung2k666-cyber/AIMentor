/**
 * ProgressModels.kt — Tầng Data (Model)
 *
 * Mục đích: Định nghĩa mô hình dữ liệu thống kê tiến độ học tập cho Tab Tiến độ (Giai đoạn 8).
 *
 * Liên quan tới: `ProgressRepository.kt`, `ProgressViewModel.kt`, `ProgressScreen.kt`.
 */
package com.example.aimentor.data.model

import com.example.aimentor.data.local.db.SubjectCount

/**
 * Dữ liệu tổng hợp tiến độ học tập của một học sinh.
 *
 * @property totalQuestions Tổng số câu hỏi đã hỏi trong Room.
 * @property topSubject Môn học được hỏi nhiều nhất (null nếu chưa có dữ liệu).
 * @property quizCount Số bài quiz đã hoàn thành.
 * @property quizAccuracyPercent Tỷ lệ trả lời đúng trung bình khi làm quiz (0..100).
 * @property totalReviewSeconds Tổng thời gian (giây) đã xem lại đáp án trong Thư viện.
 * @property subjectBreakdown Danh sách số câu hỏi theo từng môn để vẽ biểu đồ.
 * @property aiInsight 1-2 nhận xét cá nhân hóa do AI tạo dựa trên số liệu.
 */
data class ProgressStats(
    val totalQuestions: Int = 0,
    val topSubject: String? = null,
    val quizCount: Int = 0,
    val quizAccuracyPercent: Int = 0,
    val totalReviewSeconds: Long = 0L,
    val subjectBreakdown: List<SubjectCount> = emptyList(),
    val aiInsight: String = ""
)
