package com.example.aimentor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.example.aimentor.data.model.AppThemeStyle
import com.example.aimentor.data.model.DarkModeOption
import com.example.aimentor.data.model.ThemeConfig

/**
 * File: Theme.kt
 * Tầng: UI (Theme) — áp dụng hệ thống thiết kế Material 3 (màu sắc, chữ viết) cho toàn bộ
 * cây giao diện Compose.
 * Liên quan tới: `Color.kt`, `Type.kt`, `ThemeConfig.kt`, `MainActivity.kt`.
 */

/**
 * Tạo bảng màu `ColorScheme` của Material 3 dựa theo bộ màu và chế độ Sáng/Tối được chọn.
 *
 * Lý do thiết kế: Tách hàm ánh xạ màu riêng giúp việc thêm bảng màu mới ở Giai đoạn 9 (mở khóa
 * theme theo XP) chỉ cần thêm 1 nhánh `when` mà không phải sửa cấu trúc UI.
 *
 * @param style Bảng màu chủ đạo đang chọn.
 * @param isDark `true` nếu đang dùng nền tối, `false` nếu dùng nền sáng.
 * @return Bảng màu Material 3 hoàn chỉnh.
 */
private fun colorSchemeFor(style: AppThemeStyle, isDark: Boolean): ColorScheme {
    return when (style) {
        AppThemeStyle.INDIGO -> if (isDark) {
            darkColorScheme(
                primary = IndigoPrimaryDark,
                onPrimary = IndigoOnPrimaryDark,
                primaryContainer = IndigoPrimaryContainerDark
            )
        } else {
            lightColorScheme(
                primary = IndigoPrimaryLight,
                onPrimary = IndigoOnPrimaryLight,
                primaryContainer = IndigoPrimaryContainerLight,
                onPrimaryContainer = IndigoOnPrimaryContainerLight,
                secondary = IndigoSecondaryLight,
                background = BrightBackground,
                onBackground = BrightOnText,
                surface = BrightSurface,
                onSurface = BrightOnText,
                surfaceVariant = IndigoSurfaceVariantLight,
                onSurfaceVariant = BrightOnTextMuted,
                outline = BrightOutline
            )
        }

        AppThemeStyle.OCEAN -> if (isDark) {
            darkColorScheme(
                primary = OceanPrimaryDark,
                onPrimary = OceanOnPrimaryDark,
                primaryContainer = OceanPrimaryContainerDark
            )
        } else {
            lightColorScheme(
                primary = OceanPrimaryLight,
                onPrimary = OceanOnPrimaryLight,
                primaryContainer = OceanPrimaryContainerLight,
                onPrimaryContainer = OceanOnPrimaryContainerLight,
                secondary = OceanSecondaryLight,
                background = BrightBackground,
                onBackground = BrightOnText,
                surface = BrightSurface,
                onSurface = BrightOnText,
                surfaceVariant = OceanSurfaceVariantLight,
                onSurfaceVariant = BrightOnTextMuted,
                outline = BrightOutline
            )
        }

        AppThemeStyle.FOREST -> if (isDark) {
            darkColorScheme(
                primary = ForestPrimaryDark,
                onPrimary = ForestOnPrimaryDark,
                primaryContainer = ForestPrimaryContainerDark
            )
        } else {
            lightColorScheme(
                primary = ForestPrimaryLight,
                onPrimary = ForestOnPrimaryLight,
                primaryContainer = ForestPrimaryContainerLight,
                onPrimaryContainer = ForestOnPrimaryContainerLight,
                secondary = ForestSecondaryLight,
                background = BrightBackground,
                onBackground = BrightOnText,
                surface = BrightSurface,
                onSurface = BrightOnText,
                surfaceVariant = ForestSurfaceVariantLight,
                onSurfaceVariant = BrightOnTextMuted,
                outline = BrightOutline
            )
        }

        AppThemeStyle.SUNSET -> if (isDark) {
            darkColorScheme(
                primary = SunsetPrimaryDark,
                onPrimary = SunsetOnPrimaryDark,
                primaryContainer = SunsetPrimaryContainerDark
            )
        } else {
            lightColorScheme(
                primary = SunsetPrimaryLight,
                onPrimary = SunsetOnPrimaryLight,
                primaryContainer = SunsetPrimaryContainerLight,
                onPrimaryContainer = SunsetOnPrimaryContainerLight,
                secondary = SunsetSecondaryLight,
                background = BrightBackground,
                onBackground = BrightOnText,
                surface = BrightSurface,
                onSurface = BrightOnText,
                surfaceVariant = SunsetSurfaceVariantLight,
                onSurfaceVariant = BrightOnTextMuted,
                outline = BrightOutline
            )
        }
    }
}

/**
 * Composable bọc gốc giao diện để cung cấp Material 3 Theme cho mọi màn hình con bên trong.
 *
 * Hiển thị gì: Không tự vẽ giao diện riêng mà truyền màu sắc và kiểu chữ vào `content`.
 * State nằm ở đâu: Nhận `themeConfig` từ ngoài vào (stateless), state gốc nằm trong `MainViewModel`.
 *
 * @param themeConfig Cấu hình bảng màu và chế độ Sáng/Tối hiện tại.
 * @param content Nội dung Compose bên trong được hưởng theme này.
 */
@Composable
fun AiMentorTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit
) {
    // Quyết định có bật chế độ tối hay không dựa trên lựa chọn của người dùng hoặc hệ thống
    val useDarkTheme = when (themeConfig.darkMode) {
        DarkModeOption.SYSTEM -> isSystemInDarkTheme()
        DarkModeOption.LIGHT -> false
        DarkModeOption.DARK -> true
    }

    MaterialTheme(
        colorScheme = colorSchemeFor(style = themeConfig.style, isDark = useDarkTheme),
        typography = AiMentorTypography,
        content = content
    )
}
