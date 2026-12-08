package com.example.aimentor.repository

import android.content.Context
import com.example.aimentor.data.model.AppThemeStyle
import com.example.aimentor.data.model.DarkModeOption
import com.example.aimentor.data.model.ThemeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * File: SettingsRepository.kt
 * Tầng: Repository — thư mục `repository` là cầu nối trung gian giữa tầng Data (SharedPreferences,
 * Room, Firebase, API) và tầng ViewModel.
 * Liên quan tới: `ThemeConfig.kt`, `MainViewModel.kt`, `MainActivity.kt`.
 *
 * Giải thích thuật ngữ (Repository):
 * Trong kiến trúc MVVM, ViewModel không nên gọi thẳng SharedPreferences hay database vì sẽ khó
 * sửa và khó viết unit test. Thay vào đó, ViewModel chỉ nói chuyện với Repository. Sau này nếu
 * ta đổi nơi lưu từ SharedPreferences sang DataStore hoặc Firestore, ta chỉ sửa Repository mà
 * không cần đụng vào UI hay ViewModel.
 */
interface SettingsRepository {

    /**
     * Luồng dữ liệu (Flow) phát ra cấu hình theme mới nhất mỗi khi có thay đổi.
     *
     * Giải thích khái niệm Flow:
     * Flow giống như một "đường ống phát dữ liệu liên tục theo thời gian". Bất cứ khi nào người dùng
     * đổi màu hoặc bật Dark Mode, Flow tự động đẩy `ThemeConfig` mới ra cho UI vẽ lại.
     */
    val themeConfig: Flow<ThemeConfig>

    /**
     * Cập nhật bảng màu chủ đạo mới và lưu xuống bộ nhớ máy.
     *
     * @param style Bảng màu người dùng vừa chọn.
     */
    fun updateThemeStyle(style: AppThemeStyle)

    /**
     * Cập nhật chế độ Sáng / Tối / Theo hệ thống và lưu xuống bộ nhớ máy.
     *
     * @param darkMode Chế độ hiển thị mới.
     */
    fun updateDarkMode(darkMode: DarkModeOption)
}

/**
 * Triển khai `SettingsRepository` lưu cấu hình giao diện cục bộ bằng `SharedPreferences`.
 *
 * Lý do thiết kế: Cấu hình giao diện cần đọc ngay lập tức khi app khởi động để tránh nháy màn hình,
 * nên `SharedPreferences` là lựa chọn đơn giản và nhanh gọn ở Giai đoạn 1.
 *
 * @param context Context của ứng dụng (nên truyền `applicationContext` để tránh rò rỉ bộ nhớ).
 */
class LocalSettingsRepository(context: Context) : SettingsRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // MutableStateFlow giữ giá trị hiện tại trong RAM và cho phép cập nhật bằng `.value = ...`
    private val _themeConfig = MutableStateFlow(loadThemeConfig())

    // Ép kiểu sang StateFlow/Flow chỉ đọc để bên ngoài không thể tự ý sửa dữ liệu trái quy trình
    override val themeConfig: Flow<ThemeConfig> = _themeConfig.asStateFlow()

    /**
     * Đọc cấu hình theme đã lưu trước đó từ `SharedPreferences`.
     * Nếu tên lưu trữ bị sai hoặc chưa từng lưu, tự động quay về giá trị mặc định an toàn.
     *
     * @return Đối tượng [ThemeConfig] đọc được từ máy.
     */
    private fun loadThemeConfig(): ThemeConfig {
        val styleName = prefs.getString(KEY_THEME_STYLE, AppThemeStyle.INDIGO.name)
        val darkModeName = prefs.getString(KEY_DARK_MODE, DarkModeOption.SYSTEM.name)

        // Dùng runCatching để phòng trường hợp tên enum cũ bị xóa ở phiên bản sau không làm crash app
        val style = runCatching {
            AppThemeStyle.valueOf(styleName ?: AppThemeStyle.INDIGO.name)
        }.getOrDefault(AppThemeStyle.INDIGO)

        val darkMode = runCatching {
            DarkModeOption.valueOf(darkModeName ?: DarkModeOption.SYSTEM.name)
        }.getOrDefault(DarkModeOption.SYSTEM)

        return ThemeConfig(style = style, darkMode = darkMode)
    }

    /**
     * Lưu bảng màu mới vào `SharedPreferences` và phát lại qua `_themeConfig`.
     *
     * @param style Bảng màu mới cần lưu.
     */
    override fun updateThemeStyle(style: AppThemeStyle) {
        prefs.edit().putString(KEY_THEME_STYLE, style.name).apply()
        _themeConfig.value = _themeConfig.value.copy(style = style)
    }

    /**
     * Lưu chế độ Sáng / Tối mới vào `SharedPreferences` và phát lại qua `_themeConfig`.
     *
     * @param darkMode Chế độ sáng/tối mới cần lưu.
     */
    override fun updateDarkMode(darkMode: DarkModeOption) {
        prefs.edit().putString(KEY_DARK_MODE, darkMode.name).apply()
        _themeConfig.value = _themeConfig.value.copy(darkMode = darkMode)
    }

    private companion object {
        const val PREFS_NAME = "ai_mentor_settings"
        const val KEY_THEME_STYLE = "theme_style"
        const val KEY_DARK_MODE = "dark_mode"
    }
}
