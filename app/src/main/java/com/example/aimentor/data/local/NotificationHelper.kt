/**
 * NotificationHelper.kt — Tầng Data / Local
 *
 * Mục đích: Tạo NotificationChannel (bắt buộc từ Android 8.0+) và hiển thị thông báo
 * nhắc học tập một cách an toàn (kiểm tra quyền `POST_NOTIFICATIONS` trên Android 13+).
 *
 * Liên quan tới: `BookmarkReminderWorker.kt`, `RepeatedMistakeWorker.kt`,
 *               `MotivationWorker.kt`, `DailySummaryWorker.kt`.
 */
package com.example.aimentor.data.local

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.aimentor.MainActivity
import com.example.aimentor.R

/**
 * Helper singleton dùng chung cho các Worker thông báo.
 */
object NotificationHelper {

    const val CHANNEL_ID = "ai_mentor_study_reminders"
    private const val CHANNEL_NAME = "Nhắc nhở học tập AI Mentor"

    /**
     * Đảm bảo kênh thông báo đã được đăng ký với hệ điều hành (Android 8+).
     */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Nhắc ôn lại câu đã lưu, cảnh báo lỗi lặp lại và tóm tắt tiến độ"
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Hiển thị một thông báo chuẩn Material/Android và mở [MainActivity] khi người dùng chạm vào.
     */
    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        // Trên Android 13+ cần có quyền POST_NOTIFICATIONS mới được phép đẩy thông báo
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
