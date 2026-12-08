package com.example.aimentor.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * File: Type.kt
 * Tầng: UI (Theme) — định nghĩa kích thước, độ đậm và giãn dòng chữ cho toàn ứng dụng.
 * Liên quan tới: `Theme.kt`.
 *
 * Mục đích: Tăng nhẹ giãn dòng (`lineHeight`) cho văn bản nội dung để học sinh đọc các lời giải
 * dài trên màn hình nhỏ đỡ mỏi mắt.
 */
val AiMentorTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp
    )
)
