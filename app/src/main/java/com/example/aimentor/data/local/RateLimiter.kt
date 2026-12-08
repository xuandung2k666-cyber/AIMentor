/**
 * RateLimiter.kt — Tầng Data / Local
 *
 * Mục đích: Giới hạn tần suất gọi AI để kiểm soát chi phí API (Giai đoạn 6).
 * Lưu danh sách timestamp mỗi lần hỏi, kiểm tra không vượt giới hạn.
 *
 * Giới hạn mặc định:
 * - 5 câu/phút (tránh spam nhanh)
 * - 50 câu/ngày (kiểm soát chi phí hàng ngày)
 *
 * Lý do dùng SharedPreferences (không dùng Room):
 * RateLimiter cần đọc/ghi nhanh, không cần cấu trúc bảng phức tạp.
 * SharedPreferences phù hợp cho dữ liệu nhỏ dạng key-value.
 *
 * Liên quan: GeminiAskAiRepository.kt (kiểm tra trước khi gọi AI)
 *            SettingsScreen.kt (hiển thị số lần còn lại)
 */
package com.example.aimentor.data.local

import android.content.Context
import android.content.SharedPreferences

/**
 * Singleton quản lý rate limiting cho API calls.
 * Dùng "object" (Kotlin singleton) để tránh tạo nhiều instance.
 */
object RateLimiter {

    private const val PREFS_NAME = "rate_limiter_prefs"
    private const val KEY_TIMESTAMPS = "ask_timestamps"

    /** Giới hạn số lần hỏi mỗi phút */
    private const val MAX_PER_MINUTE = 5

    /** Giới hạn số lần hỏi mỗi ngày */
    const val MAX_PER_DAY = 50

    private const val ONE_MINUTE_MS = 60_000L
    private const val ONE_DAY_MS = 86_400_000L

    /**
     * Lấy SharedPreferences.
     * Dùng MODE_PRIVATE: chỉ app này đọc được file prefs.
     */
    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Đọc danh sách timestamp các lần hỏi trước từ SharedPreferences.
     * Lưu dạng "1234567890,1234567900,..." (chuỗi ngăn cách bằng dấu phẩy).
     *
     * @param context ApplicationContext
     * @return danh sách timestamp (ms) đã lọc bỏ những timestamp quá 24h
     */
    private fun getTimestamps(context: Context): MutableList<Long> {
        val prefs = getPrefs(context)
        val raw = prefs.getString(KEY_TIMESTAMPS, "") ?: ""
        if (raw.isBlank()) return mutableListOf()

        val now = System.currentTimeMillis()
        // Lọc bỏ timestamp cũ hơn 24h để tránh list phình to
        return raw.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { now - it < ONE_DAY_MS }
            .toMutableList()
    }

    /**
     * Lưu danh sách timestamp vào SharedPreferences.
     */
    private fun saveTimestamps(context: Context, timestamps: List<Long>) {
        getPrefs(context).edit()
            .putString(KEY_TIMESTAMPS, timestamps.joinToString(","))
            .apply()
    }

    /**
     * Kiểm tra xem có thể hỏi AI không (không vi phạm rate limit).
     *
     * Logic:
     * 1. Lọc các timestamp trong 1 phút gần nhất → kiểm tra < MAX_PER_MINUTE
     * 2. Đếm tổng timestamp trong 24h → kiểm tra < MAX_PER_DAY
     *
     * @param context ApplicationContext
     * @return RateLimitResult mô tả trạng thái (OK / vượt phút / vượt ngày)
     */
    fun checkLimit(context: Context): RateLimitResult {
        val now = System.currentTimeMillis()
        val timestamps = getTimestamps(context)

        // Đếm trong 1 phút gần nhất
        val lastMinuteCount = timestamps.count { now - it < ONE_MINUTE_MS }
        if (lastMinuteCount >= MAX_PER_MINUTE) {
            return RateLimitResult.ExceededPerMinute(lastMinuteCount, MAX_PER_MINUTE)
        }

        // Đếm trong 24h gần nhất
        if (timestamps.size >= MAX_PER_DAY) {
            return RateLimitResult.ExceededPerDay(timestamps.size, MAX_PER_DAY)
        }

        return RateLimitResult.OK
    }

    /**
     * Ghi nhận 1 lần hỏi AI thành công.
     * Gọi sau khi hỏi AI, không phải trước.
     *
     * @param context ApplicationContext
     */
    fun recordRequest(context: Context) {
        val timestamps = getTimestamps(context)
        timestamps.add(System.currentTimeMillis())
        saveTimestamps(context, timestamps)
    }

    /**
     * Lấy số lần còn lại trong ngày.
     * @param context ApplicationContext
     * @return số lần hỏi còn lại (>= 0)
     */
    fun remainingToday(context: Context): Int {
        return maxOf(0, MAX_PER_DAY - getTimestamps(context).size)
    }
}

/**
 * Kết quả kiểm tra rate limit — sealed class để xử lý toàn diện (exhaustive when).
 *
 * Thuật ngữ sealed class: lớp có số lượng con class cố định,
 * khi dùng "when" expression bắt buộc xử lý tất cả trường hợp.
 */
sealed class RateLimitResult {
    /** Được phép hỏi */
    object OK : RateLimitResult()

    /**
     * Đã vượt giới hạn mỗi phút.
     * @param current số lần đã hỏi trong phút này
     * @param max giới hạn tối đa mỗi phút
     */
    data class ExceededPerMinute(val current: Int, val max: Int) : RateLimitResult()

    /**
     * Đã vượt giới hạn mỗi ngày.
     * @param current số lần đã hỏi hôm nay
     * @param max giới hạn tối đa mỗi ngày
     */
    data class ExceededPerDay(val current: Int, val max: Int) : RateLimitResult()
}
