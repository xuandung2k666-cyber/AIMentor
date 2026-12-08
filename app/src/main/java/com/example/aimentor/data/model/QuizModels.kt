/**
 * QuizModels.kt — Tầng Data (Model)
 *
 * Mục đích: Định nghĩa các cấu trúc dữ liệu và hàm chấm điểm cho tính năng Luyện tập (Quiz AI).
 * Hỗ trợ 3 dạng bài tập: trắc nghiệm (Multiple Choice), trả lời ngắn (Short Answer),
 * và điền vào chỗ trống (Fill in the Blank).
 *
 * Lý do thiết kế tách riêng QuizAnswerEvaluator:
 * - Tách logic chấm điểm và tính phần trăm thành hàm thuần túy (pure function) không phụ thuộc Android,
 *   giúp dễ viết Unit Test bằng JUnit ở Giai đoạn 12.
 *
 * Liên quan tới: `GeminiApiClient.kt`, `PracticeRepository.kt`, `PracticeViewModel.kt`, `PracticeScreen.kt`.
 */
package com.example.aimentor.data.model

/**
 * Ba dạng câu hỏi luyện tập do AI tạo ra từ lịch sử đã hỏi.
 */
enum class QuizQuestionType {
    /** Trắc nghiệm 4 lựa chọn A, B, C, D. */
    MULTIPLE_CHOICE,
    /** Trả lời ngắn bằng từ khóa hoặc kết quả số. */
    SHORT_ANSWER,
    /** Điền từ/cụm từ còn thiếu vào chỗ trống `___`. */
    FILL_BLANK
}

/**
 * Một câu hỏi luyện tập hoàn chỉnh.
 *
 * @property id Mã định danh câu hỏi trong phiên làm bài.
 * @property type Dạng câu hỏi (`MULTIPLE_CHOICE`, `SHORT_ANSWER`, `FILL_BLANK`).
 * @property questionText Nội dung đề bài hiển thị cho học sinh.
 * @property options Danh sách 4 phương án (chỉ dùng cho `MULTIPLE_CHOICE`, rỗng với 2 dạng còn lại).
 * @property correctAnswer Đáp án đúng chuẩn (với trắc nghiệm là nội dung phương án đúng).
 * @property explanation Giải thích ngắn lý do đúng để phản hồi ngay sau khi trả lời.
 * @property subject Tên môn học của câu hỏi.
 */
data class QuizQuestion(
    val id: String,
    val type: QuizQuestionType,
    val questionText: String,
    val options: List<String> = emptyList(),
    val correctAnswer: String,
    val explanation: String,
    val subject: String
)

/**
 * Bộ công cụ chấm điểm và tính tỷ lệ đúng cho Quiz.
 * Viết dạng `object` (hàm thuần túy) để tái dùng ở ViewModel và kiểm thử trực tiếp bằng JUnit.
 */
object QuizAnswerEvaluator {

    /**
     * Kiểm tra câu trả lời của học sinh có đúng với đáp án chuẩn hay không.
     * Chuẩn hóa chữ thường, bỏ khoảng trắng thừa và dấu câu ở hai đầu để tránh chấm sai oan.
     *
     * @param question Câu hỏi cần chấm.
     * @param userAnswer Đáp án học sinh đã chọn hoặc nhập.
     * @return `true` nếu khớp đáp án đúng.
     */
    fun isCorrect(question: QuizQuestion, userAnswer: String): Boolean {
        val cleanUser = normalizeAnswer(userAnswer)
        val cleanExpected = normalizeAnswer(question.correctAnswer)
        if (cleanUser.isEmpty() || cleanExpected.isEmpty()) return false
        return cleanUser == cleanExpected
    }

    /**
     * Tính tỷ lệ phần trăm câu trả lời đúng (0..100).
     * Bảo vệ trường hợp chia cho 0 nếu tổng số câu <= 0.
     *
     * @param correctCount Số câu trả lời đúng.
     * @param totalCount Tổng số câu hỏi.
     * @return Phần trăm làm tròn xuống trong khoảng 0..100.
     */
    fun calculateScorePercent(correctCount: Int, totalCount: Int): Int {
        if (totalCount <= 0) return 0
        val clampedCorrect = correctCount.coerceIn(0, totalCount)
        return (clampedCorrect * 100) / totalCount
    }

    /**
     * Chuẩn hóa chuỗi đáp án để so sánh linh hoạt (không phân biệt hoa/thường, khoảng trắng thừa).
     */
    fun normalizeAnswer(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim('.', ',', ';', '!', '?')
    }
}
