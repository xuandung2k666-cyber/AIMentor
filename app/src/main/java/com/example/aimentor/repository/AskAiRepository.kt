/**
 * AskAiRepository.kt — Tầng Repository
 *
 * Mục đích: Điều phối luồng "hỏi AI" từ tab Hỏi AI:
 * 1. Chuẩn hóa câu hỏi
 * 2. Kiểm tra cache Room (tránh gọi AI trùng lặp - Giai đoạn 6)
 * 3. Kiểm tra rate limit (giới hạn chi phí - Giai đoạn 6)
 * 4. Kiểm tra mạng (thông báo offline thân thiện)
 * 5. Gọi Gemini API
 * 6. Lưu kết quả vào Room (và Firestore)
 * 7. Nếu offline: lưu hàng đợi, lập lịch WorkManager retry
 *
 * Liên quan:
 * - Phụ thuộc: GeminiApiClient.kt, QaRepository.kt, QuestionNormalizer.kt, RateLimiter.kt
 * - Được dùng bởi: AskAiViewModel.kt
 */
package com.example.aimentor.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.aimentor.BuildConfig
import com.example.aimentor.R
import com.example.aimentor.data.local.AppConfig
import com.example.aimentor.data.local.ContentFilter
import com.example.aimentor.data.local.ContentFilterResult
import com.example.aimentor.data.local.QuestionNormalizer
import com.example.aimentor.data.local.RateLimiter
import com.example.aimentor.data.local.RateLimitResult
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.local.db.CacheLogEntity
import com.example.aimentor.data.local.db.QaEntity
import com.example.aimentor.data.model.AiAnswerResult
import com.example.aimentor.data.model.CompressedImagePayload
import com.example.aimentor.data.model.FollowUpAction
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.data.model.XpCalculator
import com.example.aimentor.data.remote.GeminiApiClient
import java.util.UUID

/**
 * Interface định nghĩa thao tác hỏi AI.
 * Viết interface để LibraryViewModel và AskAiViewModel không phụ thuộc vào implementation cụ thể.
 */
interface AskAiRepository {

    /**
     * Gửi câu hỏi chữ/ảnh tới AI và trả về kết quả.
     * @param question câu hỏi văn bản
     * @param image ảnh nén (nullable nếu chỉ hỏi văn bản)
     * @param profile hồ sơ học tập (cấp học, môn, kiểu giải thích)
     * @param uid ID người dùng (để lưu DB và tra cache)
     * @return Result.success(AiAnswerResult) hoặc Result.failure(exception)
     */
    suspend fun askQuestion(
        question: String,
        image: CompressedImagePayload?,
        profile: UserStudyProfile,
        uid: String
    ): Result<AiAnswerResult>

    /**
     * Yêu cầu AI tạo thêm nội dung mở rộng (đơn giản hơn, cách khác, tóm tắt, lỗi, câu gợi ý).
     */
    suspend fun requestFollowUp(
        action: FollowUpAction,
        answer: AiAnswerResult,
        profile: UserStudyProfile
    ): Result<String>
}

/**
 * Triển khai thực tế của AskAiRepository với đầy đủ cache, rate limit, offline queue.
 *
 * @param context ApplicationContext để kiểm tra mạng, rate limit, lưu DB
 * @param geminiClient Client gọi Gemini REST API (hoặc chế độ giả lập nếu thiếu API key)
 */
class GeminiAskAiRepository(
    context: Context,
    private val geminiClient: GeminiApiClient = GeminiApiClient()
) : AskAiRepository {

    private val appContext = context.applicationContext

    /** Lấy DAO từ singleton AppDatabase để ghi log cache */
    private val cacheLogDao = AppDatabase.getInstance(appContext).cacheLogDao()

    /** Repository Q&A để lưu kết quả vào Room + Firestore */
    private val qaRepository: QaRepository = RoomQaRepository(appContext)

    /** Repository Gamification để cộng XP khi hỏi câu hỏi mới */
    private val gamificationRepository: GamificationRepository = RoomGamificationRepository(appContext)

    override suspend fun askQuestion(
        question: String,
        image: CompressedImagePayload?,
        profile: UserStudyProfile,
        uid: String
    ): Result<AiAnswerResult> {

        // Bước 0: Lọc nội dung spam / không phù hợp trước khi dùng cache hoặc gọi AI
        when (val filter = ContentFilter.check(question)) {
            is ContentFilterResult.Blocked -> {
                return Result.failure(IllegalArgumentException(filter.reason))
            }
            ContentFilterResult.Allowed -> { /* hợp lệ, tiếp tục */ }
        }

        // Bước 1: Chuẩn hóa câu hỏi để tra cache (chỉ dùng cache cho câu hỏi chữ)
        val normalized = QuestionNormalizer.normalize(question)

        // Bước 2: Tra cache Room — nếu tìm thấy (chỉ khi không đính kèm ảnh), trả ngay không gọi AI
        if (image == null && normalized.isNotBlank()) {
            val cached = qaRepository.findCached(normalized, uid)
            if (cached != null) {
                // Ghi log cache HIT
                cacheLogDao.insert(CacheLogEntity(isHit = true, normalizedQuestion = normalized))

                // Chuyển QaEntity thành AiAnswerResult để trả về
                return Result.success(
                    AiAnswerResult(
                        id = cached.id,
                        questionText = question,
                        hasImage = cached.hasImage,
                        subject = cached.subject ?: "",
                        difficulty = cached.difficulty ?: "",
                        answerBody = cached.answerBody,
                        isError = false,
                        isCached = true // đánh dấu để UI hiển thị "Trả lời từ cache"
                    )
                )
            }
            // Ghi log cache MISS cho câu hỏi chữ
            cacheLogDao.insert(CacheLogEntity(isHit = false, normalizedQuestion = normalized))
        }

        // Bước 3: Kiểm tra rate limit
        when (val limitResult = RateLimiter.checkLimit(appContext)) {
            is RateLimitResult.ExceededPerMinute -> {
                return Result.failure(
                    IllegalStateException("Bạn hỏi quá nhanh! Chờ 1 phút rồi hỏi tiếp nhé.")
                )
            }
            is RateLimitResult.ExceededPerDay -> {
                return Result.failure(
                    IllegalStateException(
                        "Bạn đã hỏi ${limitResult.current} câu hôm nay (giới hạn ${limitResult.max}). " +
                        "Hãy xem lại các câu đã hỏi trong Thư viện!"
                    )
                )
            }
            is RateLimitResult.OK -> { /* tiếp tục */ }
        }

        // Bước 4: Kiểm tra kết nối mạng
        val isOnline = isNetworkAvailable()

        // Nếu offline và đã có API key thật → lưu hàng đợi
        if (AppConfig.hasGeminiApiKey && !isOnline) {
            val pendingEntity = QaEntity(
                id = UUID.randomUUID().toString(),
                uid = uid,
                questionText = question,
                questionNormalized = normalized,
                answerBody = appContext.getString(R.string.ask_ai_error_offline),
                hasImage = image != null,
                isOfflinePending = true
            )
            qaRepository.save(pendingEntity) // lưu DB + lập lịch WorkManager retry

            return Result.failure(
                IllegalStateException(appContext.getString(R.string.ask_ai_error_offline))
            )
        }

        // Bước 5: Gọi Gemini API
        return runCatching {
            val result = geminiClient.askStudyQuestion(
                question = question,
                image = image,
                profile = profile
            )

            // Bước 6: Ghi nhận rate limit
            RateLimiter.recordRequest(appContext)

            // Bước 7: Lưu vào Room (nếu gọi thành công)
            if (!result.isError) {
                val entity = QaEntity(
                    id = result.id.ifBlank { UUID.randomUUID().toString() },
                    uid = uid,
                    questionText = question,
                    questionNormalized = normalized,
                    answerBody = result.answerBody,
                    subject = result.subject.ifBlank { null },
                    difficulty = result.difficulty.ifBlank { null },
                    hasImage = image != null,
                    isOfflinePending = false
                )
                qaRepository.save(entity)
                // Cộng XP cho học sinh khi đặt câu hỏi thành công
                gamificationRepository.awardXp(uid, "ask", XpCalculator.XP_ASK_QUESTION)
            }

            result
        }
    }

    override suspend fun requestFollowUp(
        action: FollowUpAction,
        answer: AiAnswerResult,
        profile: UserStudyProfile
    ): Result<String> {
        if (AppConfig.hasGeminiApiKey && !isNetworkAvailable()) {
            return Result.failure(
                IllegalStateException(appContext.getString(R.string.ask_ai_error_offline))
            )
        }
        return runCatching {
            geminiClient.generateFollowUp(
                action = action,
                question = answer.questionText,
                currentAnswer = answer.answerBody,
                profile = profile
            )
        }
    }

    /** Kiểm tra kết nối Internet của thiết bị */
    private fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
