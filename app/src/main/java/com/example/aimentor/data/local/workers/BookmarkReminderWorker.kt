/**
 * BookmarkReminderWorker.kt — Tầng Data / WorkManager
 *
 * Mục đích: Định kỳ kiểm tra các câu hỏi đã được bookmark trong Room
 * (lâu hơn 3 ngày chưa xem) để gửi thông báo nhắc học sinh ôn tập lại.
 *
 * Liên quan tới: `AppDatabase.kt`, `NotificationHelper.kt`, `NotificationRepository.kt`.
 */
package com.example.aimentor.data.local.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.aimentor.data.local.NotificationHelper
import com.example.aimentor.data.local.db.AppDatabase

class BookmarkReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uid = inputData.getString(KEY_UID).orEmpty()
        if (uid.isBlank()) return Result.success()

        val cutoff = System.currentTimeMillis() - THREE_DAYS_MS
        val oldBookmarks = AppDatabase.getInstance(applicationContext)
            .qaDao()
            .getOldBookmarks(uid, cutoff)

        if (oldBookmarks.isNotEmpty()) {
            val sample = oldBookmarks.first().questionText.take(60)
            NotificationHelper.showNotification(
                context = applicationContext,
                notificationId = 1001,
                title = "Ôn lại câu đã lưu (${oldBookmarks.size} câu)",
                body = "Đừng quên xem lại: \"$sample...\""
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_UID = "uid"
        private const val THREE_DAYS_MS = 3L * 24L * 3600L * 1000L
    }
}
