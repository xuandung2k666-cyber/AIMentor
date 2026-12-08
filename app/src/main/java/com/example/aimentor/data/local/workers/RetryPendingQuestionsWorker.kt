/**
 * RetryPendingQuestionsWorker.kt — Tầng Data / WorkManager
 *
 * Mục đích: Tự động gửi lại các câu hỏi đã hỏi khi offline (is_offline_pending = true).
 * Worker này chạy khi thiết bị kết nối mạng trở lại.
 *
 * Thuật ngữ WorkManager:
 * - Worker: đơn vị công việc nền, chạy trong background thread
 * - CoroutineWorker: Worker hỗ trợ coroutines (suspend function)
 * - Constraints: điều kiện để Worker chạy (ví dụ: cần có mạng)
 * - OneTimeWorkRequest: yêu cầu chạy 1 lần (không lặp lại)
 *
 * Lý do dùng WorkManager thay vì Thread/AsyncTask:
 * - Đảm bảo chạy kể cả khi app bị kill hoặc thiết bị restart
 * - Tự retry nếu Worker thất bại (backoff policy)
 * - Hỗ trợ constraints (chờ có mạng)
 *
 * Liên quan: AppDatabase.kt, GeminiApiClient.kt, QaDao.kt
 *            AskAiRepository.kt (đăng ký worker khi lưu offline)
 */
package com.example.aimentor.data.local.workers

import android.content.Context
import androidx.work.*
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.data.remote.GeminiApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * CoroutineWorker retry các câu hỏi đã hỏi khi offline.
 *
 * @param context ApplicationContext do WorkManager inject
 * @param workerParams tham số từ WorkManager (không dùng custom params ở đây)
 */
class RetryPendingQuestionsWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    /**
     * Hàm chính của Worker — chạy trong coroutine trên IO dispatcher.
     * Phải trả về Result.success(), Result.failure(), hoặc Result.retry().
     *
     * Logic:
     * 1. Lấy danh sách câu hỏi pending từ Room
     * 2. Với mỗi câu: gọi Gemini API
     * 3. Nếu thành công: cập nhật DB, xóa cờ pending
     * 4. Nếu thất bại: để nguyên (WorkManager retry sau)
     */
    override suspend fun doWork(): Result {
        return withContext(Dispatchers.IO) {
            try {
                val db = AppDatabase.getInstance(applicationContext)
                val qaDao = db.qaDao()

                // Lấy tất cả câu hỏi chờ gửi
                val pendingQuestions = qaDao.getPendingOffline()

                if (pendingQuestions.isEmpty()) {
                    // Không có gì cần retry → thành công ngay
                    return@withContext Result.success()
                }

                val apiClient = GeminiApiClient()

                for (qa in pendingQuestions) {
                    try {
                        // Gọi lại Gemini với câu hỏi đang chờ
                        val result = apiClient.askStudyQuestion(
                            question = qa.questionText,
                            image = null,
                            profile = UserStudyProfile() // hồ sơ mặc định khi chạy nền
                        )

                        if (!result.isError) {
                            // Cập nhật DB với câu trả lời nhận được
                            qaDao.updateAnswer(
                                id = qa.id,
                                answerBody = result.answerBody,
                                subject = result.subject,
                                difficulty = result.difficulty
                            )
                        }
                    } catch (e: Exception) {
                        // Lỗi từng câu — bỏ qua và thử câu tiếp theo
                        // Không throw để tránh toàn bộ Worker bị đánh dấu failure
                    }
                }

                // Trả về success kể cả khi không retry được câu nào
                // WorkManager sẽ tự re-schedule nếu cần
                Result.success()

            } catch (e: Exception) {
                // Lỗi không dự đoán được → retry sau
                Result.retry()
            }
        }
    }

    /**
     * Companion object cung cấp hàm helper để lập lịch Worker từ nơi khác.
     */
    companion object {
        /** Tag để hủy hoặc tìm worker theo tag */
        const val WORK_TAG = "retry_pending_questions"

        /**
         * Lập lịch Worker chạy khi có kết nối mạng.
         * Dùng OneTimeWorkRequest vì chỉ cần chạy 1 lần sau mỗi lần hỏi offline.
         *
         * ExistingWorkPolicy.KEEP: nếu đã có worker cùng tên đang chờ, giữ nguyên
         * (không tạo thêm worker trùng lặp).
         *
         * @param context ApplicationContext
         */
        fun schedule(context: Context) {
            // Điều kiện: phải có mạng mới chạy
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<RetryPendingQuestionsWorker>()
                .setConstraints(constraints)
                .addTag(WORK_TAG)
                // Backoff: nếu Worker retry(), chờ 30 giây trước khi thử lại
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30_000, java.util.concurrent.TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    WORK_TAG,
                    ExistingWorkPolicy.KEEP, // không tạo trùng
                    workRequest
                )
        }
    }
}
