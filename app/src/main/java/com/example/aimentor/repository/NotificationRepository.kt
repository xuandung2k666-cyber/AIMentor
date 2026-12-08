/**
 * NotificationRepository.kt — Tầng Repository
 *
 * Mục đích: Quản lý trạng thái bật/tắt 4 loại thông báo học tập trong Cài đặt
 * và lập lịch/hủy lịch các `PeriodicWorkRequest` tương ứng qua WorkManager.
 *
 * Liên quan tới: `BookmarkReminderWorker.kt`, `RepeatedMistakeWorker.kt`,
 *               `MotivationWorker.kt`, `DailySummaryWorker.kt`, `SettingsScreen.kt`.
 */
package com.example.aimentor.repository

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.example.aimentor.data.local.workers.BookmarkReminderWorker
import com.example.aimentor.data.local.workers.DailySummaryWorker
import com.example.aimentor.data.local.workers.MotivationWorker
import com.example.aimentor.data.local.workers.RepeatedMistakeWorker
import java.util.concurrent.TimeUnit

/**
 * Bốn loại thông báo hỗ trợ trong app.
 */
enum class StudyNotificationType(
    val prefKey: String,
    val workName: String,
    val intervalHours: Long
) {
    BOOKMARK_REMINDER("notif_bookmark", "work_notif_bookmark", 24L),
    REPEATED_MISTAKE("notif_mistake", "work_notif_mistake", 24L),
    MOTIVATION("notif_motivation", "work_notif_motivation", 24L),
    DAILY_SUMMARY("notif_daily_summary", "work_notif_daily_summary", 24L)
}

/**
 * Repository cấu hình và điều phối WorkManager cho thông báo.
 */
class NotificationRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val workManager = WorkManager.getInstance(appContext)

    fun isEnabled(type: StudyNotificationType): Boolean {
        return prefs.getBoolean(type.prefKey, false)
    }

    /**
     * Bật hoặc tắt một loại thông báo; nếu bật thì lập lịch chạy định kỳ bằng WorkManager,
     * nếu tắt thì hủy lịch tương ứng.
     */
    fun setEnabled(type: StudyNotificationType, enabled: Boolean, uid: String) {
        prefs.edit().putBoolean(type.prefKey, enabled).apply()
        if (enabled) {
            scheduleWorker(type, uid)
        } else {
            workManager.cancelUniqueWork(type.workName)
        }
    }

    private fun scheduleWorker(type: StudyNotificationType, uid: String) {
        val inputData = Data.Builder()
            .putString(BookmarkReminderWorker.KEY_UID, uid)
            .build()

        val workerClass: Class<out ListenableWorker> = when (type) {
            StudyNotificationType.BOOKMARK_REMINDER -> BookmarkReminderWorker::class.java
            StudyNotificationType.REPEATED_MISTAKE -> RepeatedMistakeWorker::class.java
            StudyNotificationType.MOTIVATION -> MotivationWorker::class.java
            StudyNotificationType.DAILY_SUMMARY -> DailySummaryWorker::class.java
        }

        val request = PeriodicWorkRequest.Builder(
            workerClass,
            type.intervalHours,
            TimeUnit.HOURS
        )
            .setInputData(inputData)
            .build()

        workManager.enqueueUniquePeriodicWork(
            type.workName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    private companion object {
        const val PREFS_NAME = "notification_settings_prefs"
    }
}
