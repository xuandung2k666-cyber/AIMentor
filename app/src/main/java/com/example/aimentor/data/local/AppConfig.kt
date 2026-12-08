package com.example.aimentor.data.local

import com.example.aimentor.BuildConfig

/**
 * File: AppConfig.kt
 * Tầng: Data (Local) — thư mục `data/local` chứa các cấu hình và nguồn dữ liệu lưu trên máy
 * (SharedPreferences, Room, BuildConfig).
 * Liên quan tới: `app/build.gradle.kts`, `SettingsRepository.kt`, `SettingsScreen.kt` và sau này
 * là các dịch vụ gọi Gemini API và Firebase.
 *
 * Mục đích: Tập trung các cờ cấu hình đọc từ `BuildConfig` vào một nơi duy nhất để toàn bộ app
 * dễ kiểm tra xem người dùng đã nạp `GEMINI_API_KEY` và `google-services.json` hay chưa.
 */
object AppConfig {

    /**
     * Trả về chuỗi API key của Gemini được Gradle đọc từ `local.properties`.
     * Mục đích bảo mật: Không bao giờ gõ trực tiếp API key vào mã nguồn Kotlin để tránh lộ key
     * khi đẩy code lên GitHub. File `local.properties` đã được chặn trong `.gitignore`.
     */
    val geminiApiKey: String
        get() = BuildConfig.GEMINI_API_KEY

    /**
     * Cờ cho biết dự án đã có `GEMINI_API_KEY` hợp lệ trong `local.properties` hay chưa.
     * Nếu `false`, app tự chuyển sang chế độ giả lập (mock) để vẫn chạy và kiểm thử được.
     */
    val hasGeminiApiKey: Boolean
        get() = BuildConfig.HAS_GEMINI_API_KEY

    /**
     * Cờ cho biết dự án đã có file `app/google-services.json` của Firebase hay chưa.
     * Nếu `false`, phần xác thực và đồng bộ sẽ chạy bằng bộ nhớ cục bộ thay vì làm app bị crash.
     */
    val hasGoogleServices: Boolean
        get() = BuildConfig.HAS_GOOGLE_SERVICES
}
