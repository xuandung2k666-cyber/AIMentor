package com.example.aimentor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aimentor.data.model.AppThemeStyle
import com.example.aimentor.data.model.DarkModeOption
import com.example.aimentor.data.model.ThemeConfig
import com.example.aimentor.repository.LocalSettingsRepository
import com.example.aimentor.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * File: MainViewModel.kt
 * Tầng: ViewModel — thư mục `viewmodel` lưu giữ trạng thái màn hình (UI State) và xử lý các
 * hành động từ người dùng gửi xuống Repository.
 * Liên quan tới: `SettingsRepository.kt`, `MainActivity.kt`, `SettingsScreen.kt`.
 *
 * Giải thích thuật ngữ (ViewModel):
 * Khi người dùng xoay màn hình điện thoại, Activity bị hủy và tạo lại. Nếu giữ dữ liệu trực tiếp
 * trong Activity hoặc Composable thì dữ liệu sẽ mất. `ViewModel` sống sót qua lần xoay màn hình
 * đó, giúp giao diện luôn giữ đúng trạng thái hiện tại.
 *
 * Lý do dùng `AndroidViewModel`:
 * Ở Giai đoạn 1 ta chưa dùng thư viện Dependency Injection (như Hilt) để giữ cấu trúc đơn giản
 * cho sinh viên dễ đọc, nên dùng `AndroidViewModel` để nhận `Application` và khởi tạo Repository.
 *
 * @param application Đối tượng Application do hệ thống Android cung cấp.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    // Khởi tạo Repository gắn với vòng đời Application (an toàn, không giữ reference tới Activity)
    private val settingsRepository: SettingsRepository = LocalSettingsRepository(application)

    /**
     * Trạng thái cấu hình theme toàn ứng dụng dạng `StateFlow`.
     *
     * Giải thích khái niệm StateFlow & stateIn:
     * - `StateFlow` là một `Flow` đặc biệt LUÔN có một giá trị hiện tại (rất hợp cho Jetpack Compose).
     * - `stateIn(viewModelScope, ...)` chuyển `Flow` từ Repository thành `StateFlow` chạy trong
     *   `viewModelScope` (phạm vi coroutine tự động hủy khi ViewModel bị dọn dẹp để không tốn pin/RAM).
     * - `SharingStarted.WhileSubscribed(5_000)` giữ kết nối thêm 5 giây sau khi màn hình ẩn đi,
     *   tránh phải đọc lại dữ liệu khi người dùng vừa xoay màn hình xong.
     */
    val themeConfig: StateFlow<ThemeConfig> = settingsRepository.themeConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeConfig()
    )

    /**
     * Xử lý sự kiện người dùng chọn bảng màu mới trong màn hình Cài đặt.
     *
     * @param style Bảng màu muốn áp dụng.
     */
    fun onSelectThemeStyle(style: AppThemeStyle) {
        settingsRepository.updateThemeStyle(style)
    }

    /**
     * Xử lý sự kiện người dùng đổi chế độ Sáng / Tối / Theo hệ thống.
     *
     * @param darkMode Chế độ hiển thị muốn áp dụng.
     */
    fun onSelectDarkMode(darkMode: DarkModeOption) {
        settingsRepository.updateDarkMode(darkMode)
    }
}
