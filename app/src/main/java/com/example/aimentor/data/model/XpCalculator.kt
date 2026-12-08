/**
 * XpCalculator.kt — Tầng Data / Local
 *
 * Mục đích: Tập trung toàn bộ công thức tính XP, cấp độ (Level), huy hiệu và mở khóa theme/avatar.
 * Tách thành `object` thuần túy (pure Kotlin) để dễ bảo trì và kiểm thử bằng Unit Test ở Giai đoạn 12.
 *
 * Quy tắc tính điểm:
 * - Hỏi 1 câu mới: +10 XP
 * - Xem lại đáp án trong Thư viện: +5 XP
 * - Hoàn thành Quiz: +10 XP cho mỗi câu trả lời đúng (tối thiểu +5 XP hoàn thành)
 * - Mỗi 100 XP tăng 1 cấp (Level 1..10)
 *
 * Liên quan tới: `GamificationModels.kt`, `GamificationRepository.kt`, `SettingsScreen.kt`.
 */
package com.example.aimentor.data.model

/**
 * Bộ tính toán XP và điều kiện mở khóa thành tích.
 */
object XpCalculator {

    const val XP_ASK_QUESTION = 10
    const val XP_REVIEW_ANSWER = 5
    const val XP_PER_CORRECT_QUIZ = 10
    const val XP_PER_LEVEL = 100
    const val MAX_LEVEL = 10

    /**
     * Tính số XP thưởng khi hoàn thành một bài quiz.
     */
    fun xpForQuiz(correctAnswers: Int): Int {
        val safeCorrect = correctAnswers.coerceAtLeast(0)
        return maxOf(5, safeCorrect * XP_PER_CORRECT_QUIZ)
    }

    /**
     * Tính cấp độ hiện tại từ tổng XP (Cấp 1: 0..99 XP, Cấp 2: 100..199 XP, ..., tối đa Cấp 10).
     */
    fun calculateLevel(totalXp: Long): Int {
        val safeXp = totalXp.coerceAtLeast(0L)
        return ((safeXp / XP_PER_LEVEL) + 1).toInt().coerceIn(1, MAX_LEVEL)
    }

    /**
     * Số XP đã tích lũy trong cấp độ hiện tại (0..99) để vẽ thanh tiến trình lên cấp.
     */
    fun xpInCurrentLevel(totalXp: Long): Int {
        val safeXp = totalXp.coerceAtLeast(0L)
        if (calculateLevel(safeXp) >= MAX_LEVEL) return XP_PER_LEVEL
        return (safeXp % XP_PER_LEVEL).toInt()
    }

    /**
     * Xác định danh sách huy hiệu thành tích đã mở khóa.
     */
    fun unlockedBadges(
        totalXp: Long,
        totalQuestions: Int,
        quizCount: Int
    ): List<StudyBadge> {
        val level = calculateLevel(totalXp)
        return buildList {
            if (totalQuestions >= 1) add(StudyBadge.FIRST_QUESTION)
            if (totalQuestions >= 10) add(StudyBadge.CURIOUS_LEARNER)
            if (quizCount >= 1) add(StudyBadge.QUIZ_CHALLENGER)
            if (level >= 3) add(StudyBadge.LEVEL_3_SCHOLAR)
            if (level >= 5) add(StudyBadge.LEVEL_5_MASTER)
        }
    }

    /**
     * Trả về danh sách Avatar đã mở khóa theo cấp độ hiện tại.
     */
    fun unlockedAvatars(level: Int): List<StudyAvatar> {
        return StudyAvatar.entries.filter { level >= it.requiredLevel }
    }

    /**
     * Kiểm tra một bảng màu theme có được mở khóa ở cấp độ hiện tại hay chưa.
     * - INDIGO, OCEAN: mở sẵn từ Cấp 1
     * - FOREST: mở từ Cấp 2
     * - SUNSET: mở từ Cấp 3
     */
    fun requiredLevelForTheme(style: AppThemeStyle): Int {
        return when (style) {
            AppThemeStyle.INDIGO, AppThemeStyle.OCEAN -> 1
            AppThemeStyle.FOREST -> 2
            AppThemeStyle.SUNSET -> 3
        }
    }

    fun isThemeUnlocked(style: AppThemeStyle, level: Int): Boolean {
        return level >= requiredLevelForTheme(style)
    }
}
