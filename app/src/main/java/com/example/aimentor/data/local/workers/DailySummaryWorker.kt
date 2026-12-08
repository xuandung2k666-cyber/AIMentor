/**
 * DailySummaryWorker.kt — Tầng Data / WorkManager
 *
 * Mục đích: Tổng hợp số câu đã hỏi và tổng XP hiện có để gửi bản tóm tắt học tập hàng ngày/tuần.
 *
 * Liên quan tới: `AppDatabase.kt`, `NotificationHelper.kt`, `NotificationRepository.kt`.
 */
package com.example.aimentor.data.local.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.aimentor.data.local.NotificationHelper
import com.example.aimentor.data.local.db.AppDatabase

class DailySummaryWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uid = inputData.getString(BookmarkReminderWorker.KEY_UID).orEmpty()
        if (uid.isBlank()) return Result.success()

        val db = AppDatabase.getInstance(applicationContext)
        val totalQuestions = db.qaDao().countByUid(uid)
        val totalXp = db.userXpDao().getTotalXp(uid) ?: 0L

        NotificationHelper.showNotification(
            context = applicationContext,
            notificationId = 1004,
            title = "Tóm tắt học tập của bạn",
            body = "Bạn đã hỏi tổng cộng $totalQuestions câu và tích lũy được $totalXp XP. Tiếp tục phát huy nhé!"
        )
        return Result.success()
    }
}
