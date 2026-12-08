/**
 * PracticeRepository.kt — Tầng Repository
 *
 * Mục đích: Kết nối lịch sử câu hỏi trong Room với `GeminiApiClient` để sinh bài tập luyện tập
 * (trắc nghiệm, trả lời ngắn, điền chỗ trống) và lưu kết quả làm bài vào Room (`quiz_results`).
 *
 * Liên quan tới: `AppDatabase.kt`, `QaDao.kt`, `QuizResultDao.kt`, `GeminiApiClient.kt`, `PracticeViewModel.kt`.
 */
package com.example.aimentor.repository

import android.content.Context
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.local.db.QuizResultEntity
import com.example.aimentor.data.model.QuizAnswerEvaluator
import com.example.aimentor.data.model.QuizQuestion
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.data.model.XpCalculator
import com.example.aimentor.data.remote.GeminiApiClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Interface định nghĩa luồng dữ liệu cho Tab Luyện tập.
 */
interface PracticeRepository {
    /** Lấy danh sách lịch sử kết quả làm quiz của user từ Room (Flow tự cập nhật). */
    fun getQuizHistory(uid: String): Flow<List<QuizResultEntity>>

    /** Đọc các câu đã hỏi trong Room và gọi AI tạo bộ bài tập mới. */
    suspend fun generateQuizFromHistory(
        uid: String,
        profile: UserStudyProfile
    ): Result<List<QuizQuestion>>

    /** Lưu kết quả sau khi hoàn thành một phiên quiz vào Room. */
    suspend fun saveQuizResult(
        uid: String,
        subject: String,
        totalQuestions: Int,
        correctAnswers: Int
    )
}

/**
 * Triển khai chuẩn của [PracticeRepository] sử dụng Room + [GeminiApiClient].
 */
class RoomPracticeRepository(
    context: Context,
    private val geminiClient: GeminiApiClient = GeminiApiClient()
) : PracticeRepository {

    private val db = AppDatabase.getInstance(context.applicationContext)
    private val qaDao = db.qaDao()
    private val quizResultDao = db.quizResultDao()
    private val gamificationRepository: GamificationRepository = RoomGamificationRepository(context.applicationContext)

    override fun getQuizHistory(uid: String): Flow<List<QuizResultEntity>> {
        return quizResultDao.getAllByUid(uid)
    }

    override suspend fun generateQuizFromHistory(
        uid: String,
        profile: UserStudyProfile
    ): Result<List<QuizQuestion>> = runCatching {
        // Lấy tối đa 5 câu hỏi gần nhất trong Room để tạo đề sát với những gì học sinh vừa hỏi
        val history = qaDao.getAllByUid(uid).first().take(5)
        if (history.isEmpty()) {
            throw IllegalStateException("Bạn cần hỏi ít nhất 1 câu ở tab Hỏi AI trước khi tạo bài luyện tập.")
        }

        val questionTexts = history.map { it.questionText }
        val subjectHint = history.firstNotNullOfOrNull { it.subject } ?: "Tổng hợp"
        geminiClient.generateQuizFromHistory(
            historyQuestions = questionTexts,
            subjectHint = subjectHint,
            profile = profile
        )
    }

    override suspend fun saveQuizResult(
        uid: String,
        subject: String,
        totalQuestions: Int,
        correctAnswers: Int
    ) {
        val percent = QuizAnswerEvaluator.calculateScorePercent(correctAnswers, totalQuestions)
        val entity = QuizResultEntity(
            id = UUID.randomUUID().toString(),
            uid = uid,
            subject = subject,
            totalQuestions = totalQuestions,
            correctAnswers = correctAnswers,
            scorePercent = percent
        )
        quizResultDao.insert(entity)
        // Cộng XP khi hoàn thành bài luyện tập
        gamificationRepository.awardXp(
            uid = uid,
            eventType = "quiz",
            xpEarned = XpCalculator.xpForQuiz(correctAnswers)
        )
    }
}
