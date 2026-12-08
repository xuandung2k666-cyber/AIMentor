/**
 * QuestionNormalizerTest.kt — Unit Test (JUnit 4)
 *
 * Mục đích: Kiểm tra hàm chuẩn hóa câu hỏi và so khớp độ tương đồng trong [QuestionNormalizer]
 * phục vụ tính năng Cache tiết kiệm chi phí AI ở Giai đoạn 6.
 */
package com.example.aimentor

import com.example.aimentor.data.local.QuestionNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionNormalizerTest {

    @Test
    fun normalize_uppercaseAndPunctuation_returnsCleanLowercase() {
        // Tình huống: Câu hỏi có chữ hoa, khoảng trắng thừa và dấu chấm hỏi ("  Phương trình Bậc 2 là gì??? ")
        // Kết quả mong đợi: Chuyển thường, bỏ dấu câu và gộp khoảng trắng thành "phương trình bậc 2 là gì"
        val normalized = QuestionNormalizer.normalize("  Phương trình Bậc 2 là gì??? ")
        assertEquals("phương trình bậc 2 là gì", normalized)
    }

    @Test
    fun isSimilarEnough_identicalAfterNormalization_returnsTrue() {
        // Tình huống: Hai câu hỏi chỉ khác chữ hoa/thường và dấu câu
        // Kết quả mong đợi: Trả về true (trúng cache)
        val a = QuestionNormalizer.normalize("Định luật Ôm là gì?")
        val b = QuestionNormalizer.normalize("định luật ôm là gì")
        assertTrue(QuestionNormalizer.isSimilarEnough(a, b))
    }

    @Test
    fun isSimilarEnough_completelyDifferentQuestions_returnsFalse() {
        // Tình huống: Hai câu hỏi thuộc 2 chủ đề khác hẳn nhau
        // Kết quả mong đợi: Trả về false (trượt cache, cần gọi AI mới)
        val a = QuestionNormalizer.normalize("Giải phương trình bậc hai")
        val b = QuestionNormalizer.normalize("Chiến thắng Bạch Đằng năm 938")
        assertFalse(QuestionNormalizer.isSimilarEnough(a, b))
    }
}
