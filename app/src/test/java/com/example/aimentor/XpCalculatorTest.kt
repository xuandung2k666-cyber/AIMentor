/**
 * XpCalculatorTest.kt — Unit Test (JUnit 4)
 *
 * Mục đích: Kiểm tra công thức cộng XP, tính cấp độ, mở khóa huy hiệu và theme trong [XpCalculator].
 */
package com.example.aimentor

import com.example.aimentor.data.model.AppThemeStyle
import com.example.aimentor.data.model.StudyBadge
import com.example.aimentor.data.model.XpCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XpCalculatorTest {

    @Test
    fun calculateLevel_xpThresholds_returnsExpectedLevels() {
        // Tình huống: Kiểm tra ngưỡng 0 XP (Cấp 1), 100 XP (Cấp 2) và 450 XP (Cấp 5)
        // Kết quả mong đợi: Cấp độ tăng đúng mỗi 100 XP và không vượt quá MAX_LEVEL (10)
        assertEquals(1, XpCalculator.calculateLevel(0L))
        assertEquals(2, XpCalculator.calculateLevel(100L))
        assertEquals(5, XpCalculator.calculateLevel(450L))
        assertEquals(10, XpCalculator.calculateLevel(2500L))
    }

    @Test
    fun xpForQuiz_zeroAndMultipleCorrect_returnsExpectedXp() {
        // Tình huống: Làm quiz đúng 0 câu (nhận tối thiểu 5 XP hoàn thành) và đúng 3 câu (30 XP)
        // Kết quả mong đợi: 5 XP cho 0 câu đúng, 30 XP cho 3 câu đúng
        assertEquals(5, XpCalculator.xpForQuiz(0))
        assertEquals(30, XpCalculator.xpForQuiz(3))
    }

    @Test
    fun unlockedBadges_andThemeUnlock_respectThresholds() {
        // Tình huống: Học sinh có 250 XP (Cấp 3), 10 câu hỏi và 1 bài quiz
        // Kết quả mong đợi: Mở khóa đủ các huy hiệu tới Cấp 3 và mở khóa theme SUNSET (yêu cầu Cấp 3)
        val badges = XpCalculator.unlockedBadges(totalXp = 250L, totalQuestions = 10, quizCount = 1)
        assertTrue(badges.contains(StudyBadge.FIRST_QUESTION))
        assertTrue(badges.contains(StudyBadge.CURIOUS_LEARNER))
        assertTrue(badges.contains(StudyBadge.QUIZ_CHALLENGER))
        assertTrue(badges.contains(StudyBadge.LEVEL_3_SCHOLAR))
        assertFalse(badges.contains(StudyBadge.LEVEL_5_MASTER))

        assertTrue(XpCalculator.isThemeUnlocked(AppThemeStyle.SUNSET, level = 3))
        assertFalse(XpCalculator.isThemeUnlocked(AppThemeStyle.SUNSET, level = 2))
    }
}
