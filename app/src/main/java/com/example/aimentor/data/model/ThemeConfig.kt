package com.example.aimentor.data.model

/**
 * File: ThemeConfig.kt
 * Tầng: Data (Model) — thư mục `data/model` chứa các lớp dữ liệu thuần (data class, enum)
 * mô tả đối tượng trong ứng dụng, không phụ thuộc vào Android View hay Compose UI.
 * Liên quan tới: `SettingsRepository.kt`, `MainViewModel.kt`, `Theme.kt`, `SettingsScreen.kt`.
 *
 * Mục đích: Định nghĩa cấu hình giao diện Material 3 hỗ trợ đổi bảng màu và chế độ Sáng/Tối
 * linh hoạt ngay từ Giai đoạn 1 và mở khóa thêm theme theo XP ở Giai đoạn 9.
 */

/**
 * Các bộ bảng màu (theme) được hỗ trợ trong ứng dụng.
 * Thiết kế dạng enum để dễ lưu xuống SharedPreferences dưới dạng tên chuỗi và dễ mở rộng.
 */
enum class AppThemeStyle {
    /** Bảng màu xanh học thuật mặc định, mở khóa sẵn cho mọi học sinh. */
    INDIGO,
    /** Bảng màu xanh đại dương dịu mắt khi đọc bài lâu. */
    OCEAN,
    /** Bảng màu xanh lá cây tạo cảm giác tập trung. */
    FOREST,
    /** Bảng màu cam ấm, dự kiến có thể làm phần thưởng mở khóa ở Giai đoạn 9. */
    SUNSET
}

/**
 * Chế độ hiển thị Sáng / Tối của giao diện.
 */
enum class DarkModeOption {
    /** Tự động theo cài đặt của điện thoại Android. */
    SYSTEM,
    /** Luôn dùng nền sáng. */
    LIGHT,
    /** Luôn dùng nền tối. */
    DARK
}

/**
 * Trạng thái cấu hình giao diện hiện tại của người dùng.
 *
 * @property style Bảng màu đang được chọn.
 * @property darkMode Chế độ sáng/tối đang áp dụng.
 */
data class ThemeConfig(
    val style: AppThemeStyle = AppThemeStyle.INDIGO,
    val darkMode: DarkModeOption = DarkModeOption.SYSTEM
)
