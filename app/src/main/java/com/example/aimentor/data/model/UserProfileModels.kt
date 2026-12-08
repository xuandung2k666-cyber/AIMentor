package com.example.aimentor.data.model

/**
 * File: UserProfileModels.kt
 * Tầng: Data (Model) — định nghĩa cấp học, môn quan tâm, kiểu giải thích và trạng thái tải
 * hồ sơ học tập của từng người dùng.
 * Liên quan tới: `UserProfileRepository.kt`, `OnboardingViewModel.kt`, `OnboardingScreen.kt`,
 * `SettingsScreen.kt` và Giai đoạn 4 (cá nhân hóa prompt Gemini).
 */

/**
 * Cấp học của học sinh / sinh viên để AI điều chỉnh độ khó và cách dùng từ.
 */
enum class EducationLevel {
    /** Học sinh THCS (lớp 6-9). */
    MIDDLE_SCHOOL,
    /** Học sinh THPT (lớp 10-12). */
    HIGH_SCHOOL,
    /** Sinh viên Cao đẳng / Đại học. */
    UNIVERSITY
}

/**
 * Các môn học đa dạng được hỗ trợ cho cả 3 cấp học (Cấp 2, Cấp 3, Đại học).
 */
enum class StudySubject {
    MATH,
    SCIENCE,
    PHYSICS,
    CHEMISTRY,
    BIOLOGY,
    LITERATURE,
    ENGLISH,
    PROGRAMMING,
    HISTORY,
    GEOGRAPHY,
    CIVICS,
    ECONOMICS,
    ENGINEERING,
    LANGUAGE;

    companion object {
        /**
         * Trả về danh sách môn học phù hợp với từng cấp học để học sinh dễ chọn,
         * đồng thời giữ lại các môn đã chọn trước đó nếu đổi cấp học.
         */
        fun forEducationLevel(level: EducationLevel): List<StudySubject> {
            return when (level) {
                EducationLevel.MIDDLE_SCHOOL -> listOf(
                    MATH, SCIENCE, LITERATURE, ENGLISH, HISTORY, GEOGRAPHY,
                    CIVICS, PROGRAMMING, PHYSICS, CHEMISTRY, BIOLOGY
                )
                EducationLevel.HIGH_SCHOOL -> listOf(
                    MATH, PHYSICS, CHEMISTRY, BIOLOGY, LITERATURE, ENGLISH,
                    HISTORY, GEOGRAPHY, CIVICS, PROGRAMMING, LANGUAGE
                )
                EducationLevel.UNIVERSITY -> listOf(
                    MATH, PROGRAMMING, ECONOMICS, ENGINEERING, ENGLISH,
                    PHYSICS, CHEMISTRY, BIOLOGY, HISTORY, LANGUAGE
                )
            }
        }
    }
}

/**
 * Phong cách AI trình bày lời giải.
 */
enum class ExplanationStyle {
    /** Trả lời súc tích, đi thẳng vào trọng tâm. */
    CONCISE,
    /** Giải thích kỹ bối cảnh, công thức và ví dụ minh họa. */
    DETAILED,
    /** Chia nhỏ thành từng bước đánh số tuần tự 1, 2, 3... */
    STEP_BY_STEP
}

/**
 * Hồ sơ học tập cá nhân của một user, được đồng bộ lên Firestore theo `uid`.
 *
 * @property uid Mã định danh duy nhất của user.
 * @property educationLevel Cấp học đã chọn.
 * @property subjects Danh sách các môn học quan tâm (có thể chọn nhiều).
 * @property explanationStyle Kiểu giải thích mong muốn.
 * @property onboardingCompleted Cờ đánh dấu user đã hoàn tất thiết lập lần đầu chưa.
 */
data class UserStudyProfile(
    val uid: String = "",
    val educationLevel: EducationLevel = EducationLevel.HIGH_SCHOOL,
    val subjects: List<StudySubject> = listOf(StudySubject.MATH),
    val explanationStyle: ExplanationStyle = ExplanationStyle.STEP_BY_STEP,
    val onboardingCompleted: Boolean = false
)

/**
 * Trạng thái tải hồ sơ học tập sau khi user đã đăng nhập.
 */
sealed interface ProfileLoadState {
    /** Đang đọc hồ sơ từ máy hoặc Firestore. */
    data object Loading : ProfileLoadState

    /** Người dùng mới, chưa từng hoàn tất bước thiết lập lần đầu. */
    data object NeedsOnboarding : ProfileLoadState

    /** Đã có hồ sơ hoàn chỉnh; các lần mở app sau sẽ bỏ qua màn hình thiết lập. */
    data class Completed(val profile: UserStudyProfile) : ProfileLoadState
}
