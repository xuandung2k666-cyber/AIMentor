/**
 * ProgressRepository.kt — Tầng Repository
 *
 * Mục đích: Tổng hợp số liệu học tập từ Room (`QaDao`, `QuizResultDao`),
 * thời gian xem lại đáp án (`ReviewTimeTracker`), và gọi `GeminiApiClient`
 * để sinh 1-2 nhận xét cá nhân hóa cho Tab Tiến độ.
 *
 * Liên quan tới: `AppDatabase.kt`, `ReviewTimeTracker.kt`, `GeminiApiClient.kt`, `ProgressViewModel.kt`.
 */
package com.example.aimentor.repository

import android.content.Context
import com.example.aimentor.data.local.ReviewTimeTracker
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.model.ProgressStats
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.data.remote.GeminiApiClient
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * Interface định nghĩa các thao tác tải số liệu tiến độ học tập.
 */
interface ProgressRepository {
    /** Tải toàn bộ số liệu thống kê (kèm nhận xét AI) cho user hiện tại. */
    suspend fun loadProgressStats(
        uid: String,
        profile: UserStudyProfile
    ): ProgressStats
}

/**
 * Triển khai chuẩn của [ProgressRepository] đọc dữ liệu từ Room + SharedPreferences + Gemini.
 */
class RoomProgressRepository(
    context: Context,
    private val geminiClient: GeminiApiClient = GeminiApiClient()
) : ProgressRepository {

    private val appContext = context.applicationContext
    private val db = AppDatabase.getInstance(appContext)
    private val qaDao = db.qaDao()
    private val quizResultDao = db.quizResultDao()

    override suspend fun loadProgressStats(
        uid: String,
        profile: UserStudyProfile
    ): ProgressStats {
        val totalQuestions = qaDao.countByUid(uid)
        val topSubject = qaDao.getMostFrequentSubject(uid)
        val subjectBreakdown = qaDao.countBySubject(uid)
        val quizCount = quizResultDao.countByUid(uid)
        val avgScore = quizResultDao.getAverageScore(uid)?.roundToInt() ?: 0
        val reviewSeconds = ReviewTimeTracker.getTotalReviewSeconds(appContext, uid)

        val recentQuestions = qaDao.getAllByUid(uid)
            .first()
            .take(5)
            .map { it.questionText }

        // Gọi AI tạo nhận xét (nếu lỗi mạng thì fallback nhận xét cục bộ thân thiện)
        val insight = runCatching {
            geminiClient.generateProgressInsight(
                totalQuestions = totalQuestions,
                topSubject = topSubject,
                quizAccuracyPercent = avgScore,
                recentQuestions = recentQuestions,
                profile = profile
            )
        }.getOrElse {
            if (totalQuestions == 0) {
                "Bạn chưa có câu hỏi nào. Hãy bắt đầu ở tab Hỏi AI nhé!"
            } else {
                "Bạn đã hỏi $totalQuestions câu hỏi" +
                    (topSubject?.let { ", tập trung nhiều nhất ở môn $it." } ?: ".")
            }
        }

        return ProgressStats(
            totalQuestions = totalQuestions,
            topSubject = topSubject,
            quizCount = quizCount,
            quizAccuracyPercent = avgScore,
            totalReviewSeconds = reviewSeconds,
            subjectBreakdown = subjectBreakdown,
            aiInsight = insight
        )
    }
}
