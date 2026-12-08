/**
 * QuizScoreTest.kt — Unit Test (JUnit 4)
 *
 * Mục đích: Kiểm tra chấm điểm các dạng câu hỏi luyện tập và tính tỷ lệ phần trăm đúng
 * trong [QuizAnswerEvaluator].
 */
package com.example.aimentor

import com.example.aimentor.data.model.QuizAnswerEvaluator
import com.example.aimentor.data.model.QuizQuestion
import com.example.aimentor.data.model.QuizQuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizScoreTest {

    @Test
    fun calculateScorePercent_variousInputs_returnsExpectedPercentage() {
        // Tình huống: 2/3 câu đúng (66%), 3/3 câu đúng (100%), và 0 tổng câu (tránh chia 0 -> 0%)
        // Kết quả mong đợi: 66, 100, 0
        assertEquals(66, QuizAnswerEvaluator.calculateScorePercent(2, 3))
        assertEquals(100, QuizAnswerEvaluator.calculateScorePercent(3, 3))
        assertEquals(0, QuizAnswerEvaluator.calculateScorePercent(0, 0))
    }

    @Test
    fun isCorrect_shortAnswerWithWhitespaceAndCase_returnsTrue() {
        // Tình huống: Câu trả lời ngắn có đáp án chuẩn "Phương trình", học sinh gõ "  phương trình. "
        // Kết quả mong đợi: Chấm đúng (true) nhờ chuẩn hóa chữ thường và bỏ dấu câu thừa
        val question = QuizQuestion(
            id = "q1",
            type = QuizQuestionType.SHORT_ANSWER,
            questionText = "Điền từ thích hợp",
            correctAnswer = "Phương trình",
            explanation = "Giải thích",
            subject = "Toán"
        )
        assertTrue(QuizAnswerEvaluator.isCorrect(question, "  phương trình. "))
        assertFalse(QuizAnswerEvaluator.isCorrect(question, "bất đẳng thức"))
    }
}
