/**
 * ReviewTimeTracker.kt — Tầng Data / Local
 *
 * Mục đích: Ghi nhận tổng thời gian (giây) mà học sinh đã dành để xem lại đáp án
 * trong Tab Thư viện, phục vụ hiển thị trong Tab Tiến độ (Giai đoạn 8).
 *
 * Lý do dùng SharedPreferences theo `uid`:
 * - Chỉ cần lưu một con số tổng thời gian tích lũy cho mỗi user, không cần tạo bảng Room riêng.
 *
 * Liên quan tới: `LibraryScreen.kt` (ghi nhận khi đóng dialog xem lại),
 *               `ProgressRepository.kt` (đọc tổng thời gian), `ProgressScreen.kt`.
 */
package com.example.aimentor.data.local

import android.content.Context

/**
 * Helper singleton lưu và đọc thời gian xem lại đáp án theo từng tài khoản.
 */
object ReviewTimeTracker {

    private const val PREFS_NAME = "review_time_prefs"
    private const val KEY_PREFIX = "total_review_seconds_"

    /**
     * Cộng thêm số giây vừa xem lại đáp án cho user.
     * Bỏ qua nếu thời gian <= 0 hoặc quá lớn (> 1 giờ cho 1 lần mở do quên tắt màn hình).
     */
    fun addReviewSeconds(context: Context, uid: String, seconds: Long) {
        if (uid.isBlank() || seconds <= 0L) return
        val boundedSeconds = seconds.coerceAtMost(3600L)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getLong(KEY_PREFIX + uid, 0L)
        prefs.edit().putLong(KEY_PREFIX + uid, current + boundedSeconds).apply()
    }

    /**
     * Lấy tổng số giây đã xem lại đáp án của user.
     */
    fun getTotalReviewSeconds(context: Context, uid: String): Long {
        if (uid.isBlank()) return 0L
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_PREFIX + uid, 0L)
    }

    /**
     * Xóa dữ liệu thời gian xem lại của user (dùng khi xóa tài khoản ở Giai đoạn 11).
     */
    fun clearForUser(context: Context, uid: String) {
        if (uid.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PREFIX + uid)
            .apply()
    }
}
