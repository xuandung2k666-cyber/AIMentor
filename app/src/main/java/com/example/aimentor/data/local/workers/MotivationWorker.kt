/**
 * MotivationWorker.kt — Tầng Data / WorkManager
 *
 * Mục đích: Gửi tin nhắn động viên tinh thần học tập định kỳ cho học sinh.
 *
 * Liên quan tới: `NotificationHelper.kt`, `NotificationRepository.kt`.
 */
package com.example.aimentor.data.local.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.aimentor.data.local.NotificationHelper

class MotivationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val messages = listOf(
            "Mỗi ngày hiểu thêm 1 bài toán là bạn đã tiến bộ hơn hôm qua rồi!",
            "Đừng ngại hỏi những câu cơ bản — nền tảng vững sẽ giúp bạn giải bài khó dễ dàng.",
            "Dành 10 phút làm quiz hôm nay để giữ vững chuỗi XP nhé!"
        )
        val selected = messages.random()
        NotificationHelper.showNotification(
            context = applicationContext,
            notificationId = 1003,
            title = "AI Study Mentor cổ vũ bạn!",
            body = selected
        )
        return Result.success()
    }
}
