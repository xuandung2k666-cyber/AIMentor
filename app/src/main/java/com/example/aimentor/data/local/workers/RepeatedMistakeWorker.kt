/**
 * RepeatedMistakeWorker.kt — Tầng Data / WorkManager
 *
 * Mục đích: Phát hiện khi học sinh hỏi lặp lại nhiều lần cùng một môn học hoặc
 * có bài quiz dưới 60% gần đây, từ đó gửi thông báo cảnh báo nhẹ để tập trung ôn lại.
 *
 * Liên quan tới: `AppDatabase.kt`, `NotificationHelper.kt`, `NotificationRepository.kt`.
 */
package com.example.aimentor.data.local.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.aimentor.data.local.NotificationHelper
import com.example.aimentor.data.local.db.AppDatabase
import kotlinx.coroutines.flow.first

class RepeatedMistakeWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uid = inputData.getString(BookmarkReminderWorker.KEY_UID).orEmpty()
        if (uid.isBlank()) return Result.success()

        val db = AppDatabase.getInstance(applicationContext)
        val topSubjectCount = db.qaDao().countBySubject(uid).firstOrNull()
        val lowQuiz = db.quizResultDao().getAllByUid(uid).first()
            .firstOrNull { it.scorePercent < 60 }

        if (lowQuiz != null) {
            NotificationHelper.showNotification(
                context = applicationContext,
                notificationId = 1002,
                title = "Lưu ý ôn tập môn ${lowQuiz.subject}",
                body = "Bài quiz gần đây đạt ${lowQuiz.scorePercent}%. Hãy vào Luyện tập hoặc Thư viện để củng cố lại nhé!"
            )
        } else if (topSubjectCount != null && topSubjectCount.count >= 3 && !topSubjectCount.subject.isNullOrBlank()) {
            NotificationHelper.showNotification(
                context = applicationContext,
                notificationId = 1002,
                title = "Chủ đề bạn hay hỏi: ${topSubjectCount.subject}",
                body = "Bạn đã hỏi ${topSubjectCount.count} câu về ${topSubjectCount.subject}. Hãy làm 1 bài quiz ngắn để chắc kiến thức!"
            )
        }
        return Result.success()
    }
}
