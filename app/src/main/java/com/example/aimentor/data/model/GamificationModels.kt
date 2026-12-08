/**
 * GamificationModels.kt — Tầng Data (Model)
 *
 * Mục đích: Định nghĩa các mô hình cho hệ thống XP và Gamification:
 * cấp độ, huy hiệu thành tích, avatar mở khóa theo cấp, và bảng xếp hạng ẩn danh.
 *
 * Bảo mật & Quyền riêng tư:
 * Bảng xếp hạng (`LeaderboardEntry`) chỉ chứa `displayName` (biệt danh ẩn danh),
 * tuyệt đối không lưu hoặc hiển thị email người dùng.
 *
 * Liên quan tới: `XpCalculator.kt`, `GamificationRepository.kt`, `ProgressScreen.kt`, `SettingsScreen.kt`.
 */
package com.example.aimentor.data.model

/**
 * Huy hiệu thành tích học sinh đạt được khi tích lũy câu hỏi, quiz hoặc XP.
 */
enum class StudyBadge(
    val title: String,
    val description: String
) {
    FIRST_QUESTION("Khởi đầu", "Đặt câu hỏi đầu tiên cho AI"),
    CURIOUS_LEARNER("Ham học hỏi", "Đạt từ 10 câu hỏi trở lên"),
    QUIZ_CHALLENGER("Thử thách Quiz", "Hoàn thành ít nhất 1 bài luyện tập"),
    LEVEL_3_SCHOLAR("Học giả Cấp 3", "Đạt cấp độ 3 (200+ XP)"),
    LEVEL_5_MASTER("Bậc thầy AI Mentor", "Đạt cấp độ 5 (400+ XP)")
}

/**
 * Avatar học tập có thể mở khóa dần theo cấp độ.
 */
enum class StudyAvatar(
    val displayName: String,
    val emoji: String,
    val requiredLevel: Int
) {
    OWL("Cú Thông Thái", "🦉", 1),
    ROCKET("Tên Lửa Tri Thức", "🚀", 2),
    SCIENTIST("Nhà Khoa Học", "🔬", 3),
    CROWN("Vương Miện Học Bá", "👑", 5)
}

/**
 * Một dòng trong bảng xếp hạng toàn cầu (lấy từ Firestore `leaderboard/` hoặc dữ liệu mẫu).
 */
data class LeaderboardEntry(
    val uid: String,
    val nickname: String,
    val totalXp: Long,
    val level: Int,
    val avatarEmoji: String
)

/**
 * Tổng hợp trạng thái Gamification của học sinh hiện tại.
 */
data class GamificationSummary(
    val totalXp: Long = 0L,
    val level: Int = 1,
    val xpInCurrentLevel: Int = 0,
    val xpForNextLevel: Int = 100,
    val nickname: String = "Học sinh ẩn danh",
    val selectedAvatar: StudyAvatar = StudyAvatar.OWL,
    val unlockedBadges: List<StudyBadge> = emptyList(),
    val unlockedAvatars: List<StudyAvatar> = listOf(StudyAvatar.OWL)
)
