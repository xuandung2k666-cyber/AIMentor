package com.example.aimentor.data.remote

import com.example.aimentor.data.local.AppConfig
import com.example.aimentor.data.model.AiAnswerResult
import com.example.aimentor.data.model.CompressedImagePayload
import com.example.aimentor.data.model.EducationLevel
import com.example.aimentor.data.model.ExplanationStyle
import com.example.aimentor.data.model.FollowUpAction
import com.example.aimentor.data.model.QuizQuestion
import com.example.aimentor.data.model.QuizQuestionType
import com.example.aimentor.data.model.StudySubject
import com.example.aimentor.data.model.UserStudyProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.UUID

/**
 * File: GeminiApiClient.kt
 * Tầng: Data (Remote) — thư mục `data/remote` chứa các lớp giao tiếp với dịch vụ mạng bên ngoài
 * (Gemini REST API).
 * Liên quan tới: `AppConfig.kt`, `AskAiModels.kt`, `UserProfileModels.kt`, `AskAiRepository.kt`.
 *
 * Mục đích bảo mật:
 * API key được truyền qua HTTP header `x-goog-api-key` thay vì gắn trực tiếp vào URL để tránh
 * bị ghi lại trong nhật ký URL của proxy/mạng trung gian. Nếu chưa cấu hình `GEMINI_API_KEY`,
 * lớp tự động dùng chế độ giả lập có cấu trúc để app vẫn chạy thử được đầy đủ tính năng.
 */
class GeminiApiClient {

    /**
     * Ngoại lệ nghiệp vụ khi gọi Gemini API giúp tầng Repository hiển thị thông báo thân thiện.
     */
    class GeminiApiException(message: String) : Exception(message)

    /**
     * Gửi câu hỏi chữ (và tùy chọn ảnh đã nén) tới Gemini API kèm prompt hệ thống cá nhân hóa.
     *
     * @param question Câu hỏi của học sinh.
     * @param image Ảnh bài tập đã nén (có thể `null` nếu chỉ hỏi bằng chữ).
     * @param profile Hồ sơ học tập để điều chỉnh ngôn ngữ và kiểu giải thích.
     * @return [AiAnswerResult] chứa môn học nhận diện, độ khó và lời giải có cấu trúc.
     */
    suspend fun askStudyQuestion(
        question: String,
        image: CompressedImagePayload?,
        profile: UserStudyProfile
    ): AiAnswerResult = withContext(Dispatchers.IO) {
        val cleanQuestion = question.trim().ifEmpty {
            "Hãy đọc đề bài trong ảnh và hướng dẫn giải chi tiết."
        }

        if (!AppConfig.hasGeminiApiKey) {
            return@withContext createMockAnswer(cleanQuestion, image != null, profile)
        }

        val systemInstruction = buildStudySystemPrompt(profile)
        val userPrompt = buildString {
            append("Câu hỏi của học sinh: ").append(cleanQuestion).append('\n')
            append("Hãy trả về kết quả ở dạng JSON hợp lệ với đúng 3 khóa:\n")
            append("- \"subject\": tên môn học ngắn gọn bằng tiếng Việt (ví dụ: Toán, Vật lý, Hóa học, Lập trình, Lịch sử, Ngôn ngữ)\n")
            append("- \"difficulty\": một trong 3 mức \"Cơ bản\", \"Trung bình\", \"Nâng cao\"\n")
            append("- \"answer\": lời giải đầy đủ bằng tiếng Việt. Nếu là bài tập, trình bày rõ: 1) Các bước logic, 2) Công thức / khái niệm sử dụng, 3) Đáp án cuối cùng nổi bật.")
        }

        val rawResponse = executeGeminiRequest(
            systemPrompt = systemInstruction,
            userText = userPrompt,
            image = image,
            expectJson = true
        )

        parseStructuredAnswer(
            rawText = rawResponse,
            questionText = cleanQuestion,
            hasImage = image != null
        )
    }

    /**
     * Tạo phần nội dung mở rộng (giải thích đơn giản hơn, cách khác, tóm tắt, lỗi hay gặp,
     * câu hỏi gợi ý tiếp theo) dựa trên câu hỏi và lời giải chính.
     */
    suspend fun generateFollowUp(
        action: FollowUpAction,
        question: String,
        currentAnswer: String,
        profile: UserStudyProfile
    ): String = withContext(Dispatchers.IO) {
        if (!AppConfig.hasGeminiApiKey) {
            delay(350)
            return@withContext createMockFollowUp(action, question)
        }

        val actionInstruction = when (action) {
            FollowUpAction.SIMPLER ->
                "Hãy giải thích lại bài toán/câu hỏi này bằng ngôn ngữ cực kỳ đơn giản, dùng ví dụ gần gũi để học sinh dễ hình dung."
            FollowUpAction.ALTERNATIVE ->
                "Hãy đưa ra một cách giải hoặc góc tiếp cận khác với lời giải trước, nêu rõ ưu điểm của cách này."
            FollowUpAction.SUMMARY ->
                "Hãy tóm tắt ngắn gọn 3-5 gạch đầu dòng các công thức và khái niệm cốt lõi cần nhớ."
            FollowUpAction.COMMON_MISTAKES ->
                "Hãy liệt kê các lỗi sai phổ biến mà học sinh hay mắc phải khi làm dạng bài này và cách tránh."
            FollowUpAction.NEXT_QUESTIONS ->
                "Hãy gợi ý 2 câu hỏi tiếp theo có độ khó tăng nhẹ để học sinh tự luyện thêm."
        }

        val prompt = buildString {
            append("Câu hỏi gốc: ").append(question).append("\n\n")
            append("Lời giải đã có:\n").append(currentAnswer).append("\n\n")
            append("Yêu cầu bổ sung: ").append(actionInstruction)
        }

        executeGeminiRequest(
            systemPrompt = buildStudySystemPrompt(profile),
            userText = prompt,
            image = null,
            expectJson = false
        )
    }

    /**
     * Hàm dùng chung để gọi trực tiếp Gemini REST API (`generateContent`) cho các giai đoạn sau
     * (tạo quiz ở Giai đoạn 7, nhận xét tiến độ ở Giai đoạn 8).
     */
    suspend fun generateTextPrompt(
        systemPrompt: String,
        userPrompt: String,
        expectJson: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        executeGeminiRequest(
            systemPrompt = systemPrompt,
            userText = userPrompt,
            image = null,
            expectJson = expectJson
        )
    }

    /**
     * Tạo bộ 3 câu hỏi luyện tập (1 trắc nghiệm, 1 trả lời ngắn, 1 điền chỗ trống)
     * dựa trên các câu hỏi mà học sinh đã từng hỏi trong Room.
     * Nếu thiếu `GEMINI_API_KEY`, tự động tạo 3 câu hỏi mẫu phù hợp chủ đề để kiểm thử.
     *
     * @param historyQuestions Danh sách tối đa 5 câu hỏi gần đây của học sinh.
     * @param subjectHint Môn học nổi bật trong lịch sử.
     * @param profile Hồ sơ cấp học để AI điều chỉnh độ khó.
     */
    suspend fun generateQuizFromHistory(
        historyQuestions: List<String>,
        subjectHint: String,
        profile: UserStudyProfile
    ): List<QuizQuestion> = withContext(Dispatchers.IO) {
        if (!AppConfig.hasGeminiApiKey) {
            delay(400)
            return@withContext createMockQuiz(historyQuestions, subjectHint)
        }

        val topicsText = historyQuestions.take(5).joinToString("\n- ", prefix = "- ")
        val userPrompt = buildString {
            append("Dựa trên các câu hỏi học sinh đã hỏi dưới đây:\n")
            append(topicsText).append("\n\n")
            append("Hãy tạo đúng 3 câu hỏi ôn tập bằng tiếng Việt dưới dạng JSON Array.\n")
            append("Mỗi phần tử trong mảng là JSON Object với các khóa:\n")
            append("- \"type\": một trong 3 giá trị \"MULTIPLE_CHOICE\", \"SHORT_ANSWER\", \"FILL_BLANK\" (mỗi loại 1 câu)\n")
            append("- \"questionText\": nội dung câu hỏi (nếu FILL_BLANK phải có chỗ trống ___)\n")
            append("- \"options\": mảng 4 chuỗi nếu là MULTIPLE_CHOICE, mảng rỗng [] nếu là 2 loại còn lại\n")
            append("- \"correctAnswer\": đáp án đúng ngắn gọn, chính xác\n")
            append("- \"explanation\": giải thích 1-2 câu lý do đúng\n")
            append("- \"subject\": tên môn học ngắn gọn")
        }

        val rawJson = executeGeminiRequest(
            systemPrompt = buildStudySystemPrompt(profile),
            userText = userPrompt,
            image = null,
            expectJson = true
        )
        parseQuizJson(rawJson, subjectHint)
    }

    /**
     * Phân tích JSON Array câu hỏi quiz trả về từ Gemini.
     */
    private fun parseQuizJson(rawText: String, fallbackSubject: String): List<QuizQuestion> {
        val cleaned = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val array = JSONArray(cleaned)
        val result = mutableListOf<QuizQuestion>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val typeStr = obj.optString("type", "MULTIPLE_CHOICE")
            val type = runCatching { QuizQuestionType.valueOf(typeStr) }
                .getOrDefault(QuizQuestionType.MULTIPLE_CHOICE)
            val optionsArray = obj.optJSONArray("options")
            val options = mutableListOf<String>()
            if (optionsArray != null) {
                for (j in 0 until optionsArray.length()) {
                    options.add(optionsArray.optString(j))
                }
            }
            result.add(
                QuizQuestion(
                    id = UUID.randomUUID().toString(),
                    type = type,
                    questionText = obj.optString("questionText", "Câu hỏi ôn tập"),
                    options = options,
                    correctAnswer = obj.optString("correctAnswer", ""),
                    explanation = obj.optString("explanation", ""),
                    subject = obj.optString("subject", fallbackSubject).ifBlank { fallbackSubject }
                )
            )
        }
        return if (result.isNotEmpty()) result else createMockQuiz(emptyList(), fallbackSubject)
    }

    /**
     * Tạo 1-2 nhận xét học tập ngắn gọn dựa trên số liệu thực tế của học sinh.
     * Nếu thiếu `GEMINI_API_KEY`, tự tạo nhận xét mẫu dựa trên môn hỏi nhiều nhất và tỷ lệ quiz.
     */
    suspend fun generateProgressInsight(
        totalQuestions: Int,
        topSubject: String?,
        quizAccuracyPercent: Int,
        recentQuestions: List<String>,
        profile: UserStudyProfile
    ): String = withContext(Dispatchers.IO) {
        if (totalQuestions == 0) {
            return@withContext "Bạn chưa hỏi câu nào. Hãy đặt câu hỏi đầu tiên ở tab Hỏi AI để AI phân tích tiến độ nhé!"
        }
        if (!AppConfig.hasGeminiApiKey) {
            delay(250)
            val subjectText = topSubject ?: "kiến thức tổng hợp"
            return@withContext buildString {
                append("• Bạn hay hỏi về $subjectText (tổng $totalQuestions câu hỏi đã lưu).\n")
                if (quizAccuracyPercent > 0) {
                    append("• Tỷ lệ làm đúng bài luyện tập hiện tại đạt $quizAccuracyPercent%. Hãy tiếp tục ôn tập đều đặn nhé!")
                } else {
                    append("• Hãy thử làm một bài quiz ở tab Luyện tập để kiểm tra mức độ nhớ bài nhé!")
                }
            }
        }

        val sampleQuestions = recentQuestions.take(5).joinToString("; ")
        val prompt = buildString {
            append("Số liệu học tập của học sinh:\n")
            append("- Tổng số câu đã hỏi: $totalQuestions\n")
            append("- Môn hỏi nhiều nhất: ${topSubject ?: "Chưa rõ"}\n")
            append("- Tỷ lệ làm đúng quiz: $quizAccuracyPercent%\n")
            append("- Một số câu gần đây: $sampleQuestions\n\n")
            append("Hãy viết đúng 1-2 câu nhận xét súc tích, thân thiện bằng tiếng Việt (ví dụ: \"Bạn hay hỏi về phương trình đại số...\") kèm 1 lời khuyên ngắn.")
        }

        executeGeminiRequest(
            systemPrompt = buildStudySystemPrompt(profile),
            userText = prompt,
            image = null,
            expectJson = false
        )
    }

    /**
     * Tạo bộ 3 câu hỏi mẫu đủ 3 dạng (trắc nghiệm, trả lời ngắn, điền chỗ trống) khi chưa có API key.
     */
    private fun createMockQuiz(historyQuestions: List<String>, subjectHint: String): List<QuizQuestion> {
        val subject = subjectHint.ifBlank { "Toán" }
        val topicSnippet = historyQuestions.firstOrNull()?.take(50) ?: "kiến thức cơ bản"
        return listOf(
            QuizQuestion(
                id = UUID.randomUUID().toString(),
                type = QuizQuestionType.MULTIPLE_CHOICE,
                questionText = "[Ôn tập $subject] Khi giải dạng bài liên quan tới \"$topicSnippet\", bước đầu tiên cần làm là gì?",
                options = listOf(
                    "Đọc kỹ đề và xác định dữ kiện",
                    "Đoán ngay đáp án cuối",
                    "Bỏ qua điều kiện xác định",
                    "Đổi ngẫu nhiên đơn vị đo"
                ),
                correctAnswer = "Đọc kỹ đề và xác định dữ kiện",
                explanation = "Xác định đúng giả thiết và yêu cầu đề bài giúp tránh sai hướng ngay từ đầu.",
                subject = subject
            ),
            QuizQuestion(
                id = UUID.randomUUID().toString(),
                type = QuizQuestionType.SHORT_ANSWER,
                questionText = "[Ôn tập $subject] Phương trình bậc nhất 2x - 6 = 0 có nghiệm x bằng bao nhiêu? (Chỉ nhập số)",
                options = emptyList(),
                correctAnswer = "3",
                explanation = "Chuyển vế ta có 2x = 6, suy ra x = 6 / 2 = 3.",
                subject = subject
            ),
            QuizQuestion(
                id = UUID.randomUUID().toString(),
                type = QuizQuestionType.FILL_BLANK,
                questionText = "[Ôn tập $subject] Điền từ còn thiếu: Để kiểm tra lại kết quả phương trình, ta thay nghiệm vừa tìm được vào ___ ban đầu.",
                options = emptyList(),
                correctAnswer = "phương trình",
                explanation = "Thế nghiệm ngược lại vào phương trình ban đầu là cách kiểm tra nhanh và chắc chắn nhất.",
                subject = subject
            )
        )
    }

    /**
     * Thực hiện HTTP POST tới Gemini endpoint, tự động ưu tiên model phản hồi nhanh nhất
     * (`gemini-flash-lite-latest`) và fallback sang model dự phòng nếu gặp quá tải (503/429/404).
     */
    private fun executeGeminiRequest(
        systemPrompt: String,
        userText: String,
        image: CompressedImagePayload?,
        expectJson: Boolean
    ): String {
        // 1. Đóng gói phần nội dung người dùng (chữ + ảnh Base64 nếu có) vào mảng parts
        val partsArray = JSONArray().apply {
            put(JSONObject().put("text", userText))
            if (image != null) {
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", image.mimeType)
                            .put("data", image.base64Jpeg)
                    )
                )
            }
        }

        // 2. Tạo JSON payload chuẩn Gemini API gồm system_instruction, contents và generationConfig
        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", partsArray)
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    // temperature thấp (0.3) giúp bài giải toán/lý chính xác, ít bịa; maxOutputTokens giúp AI trả lời nhanh hơn
                    put("temperature", 0.3)
                    put("maxOutputTokens", if (expectJson) 800 else 550)
                    if (expectJson) {
                        put("responseMimeType", "application/json")
                    }
                }
            )
        }
        val payloadText = payload.toString()

        // 3. Lần lượt thử các model theo thứ tự ưu tiên tốc độ; nếu model đầu quá tải (503/429/404) thì tự chuyển model sau
        var lastException: GeminiApiException? = null
        for (modelName in MODEL_PRIORITY) {
            try {
                return executeSingleModelRequest(modelName, payloadText)
            } catch (ex: RetryableModelException) {
                lastException = ex.mappedException
            }
        }
        throw lastException ?: GeminiApiException("Không thể kết nối tới máy chủ AI. Vui lòng thử lại.")
    }

    /**
     * Ngoại lệ nội bộ đánh dấu lỗi có thể thử lại bằng model dự phòng (404/429/5xx).
     */
    private class RetryableModelException(val mappedException: GeminiApiException) : Exception()

    /**
     * Gửi HTTP POST tới một model Gemini cụ thể với timeout tối ưu để phản hồi nhanh.
     */
    private fun executeSingleModelRequest(modelName: String, payloadText: String): String {
        val url = URL("$GEMINI_ENDPOINT$modelName:generateContent")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            // Gửi API key qua header giúp tách biệt khóa bí mật khỏi URL
            setRequestProperty("x-goog-api-key", AppConfig.geminiApiKey)
        }

        try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(payloadText)
            }

            val statusCode = connection.responseCode
            val responseBody = if (statusCode in 200..299) {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                val errText = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val mapped = mapHttpError(statusCode, errText)
                // Các mã 404/429/5xx thường do model hết hạn hoặc quá tải tạm thời -> ném RetryableModelException để thử model kế tiếp
                if (statusCode == 404 || statusCode == 429 || statusCode in 500..599) {
                    throw RetryableModelException(mapped)
                }
                throw mapped
            }

            return extractCandidateText(responseBody)
        } catch (ex: SocketTimeoutException) {
            throw RetryableModelException(
                GeminiApiException("Kết nối tới AI bị quá thời gian chờ. Vui lòng thử lại.")
            )
        } catch (ex: IOException) {
            throw GeminiApiException("Không thể kết nối mạng tới máy chủ AI. Kiểm tra Wi-Fi/4G và thử lại.")
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Xây dựng prompt hệ thống dựa theo cấp học, môn quan tâm và kiểu giải thích của học sinh.
     */
    private fun buildStudySystemPrompt(profile: UserStudyProfile): String {
        val levelText = when (profile.educationLevel) {
            EducationLevel.MIDDLE_SCHOOL -> "học sinh Cấp 2 (THCS) — dùng từ ngữ gần gũi, dễ hiểu, tránh thuật ngữ quá hàn lâm"
            EducationLevel.HIGH_SCHOOL -> "học sinh Cấp 3 (THPT) — giải thích chuẩn kiến thức phổ thông, rõ công thức và lập luận"
            EducationLevel.UNIVERSITY -> "sinh viên Đại học — phân tích bản chất sâu sắc, chính xác và có cấu trúc học thuật"
        }

        val styleText = when (profile.explanationStyle) {
            ExplanationStyle.CONCISE -> "Ngắn gọn, súc tích, đi thẳng vào trọng tâm"
            ExplanationStyle.DETAILED -> "Chi tiết, giải thích rõ từng khái niệm và ví dụ minh họa"
            ExplanationStyle.STEP_BY_STEP -> "Từng bước rõ ràng (Bước 1, Bước 2, ...), công thức sử dụng và đáp án cuối cùng"
        }

        val subjectsText = profile.subjects.joinToString(", ") { subject ->
            when (subject) {
                StudySubject.MATH -> "Toán"
                StudySubject.SCIENCE -> "Khoa học tự nhiên"
                StudySubject.PHYSICS -> "Vật lý"
                StudySubject.CHEMISTRY -> "Hóa học"
                StudySubject.BIOLOGY -> "Sinh học"
                StudySubject.LITERATURE -> "Ngữ văn"
                StudySubject.ENGLISH -> "Tiếng Anh"
                StudySubject.PROGRAMMING -> "Tin học / Lập trình"
                StudySubject.HISTORY -> "Lịch sử"
                StudySubject.GEOGRAPHY -> "Địa lý"
                StudySubject.CIVICS -> "GDCD / KTPL"
                StudySubject.ECONOMICS -> "Kinh tế / Quản trị"
                StudySubject.ENGINEERING -> "Kỹ thuật / Điện tử"
                StudySubject.LANGUAGE -> "Ngoại ngữ"
            }
        }

        return buildString {
            append("Bạn là AI Study Mentor — trợ lý học tập thân thiện dành riêng cho học sinh/sinh viên.\n")
            append("Đối tượng đang hỏi: $levelText.\n")
            append("Các môn học quan tâm: $subjectsText.\n")
            append("Phong cách trả lời ưu tiên: $styleText.\n")
            append("Nguyên tắc: Luôn kiểm tra kỹ tính chính xác; nếu là bài giải thì trình bày các bước logic, công thức/khái niệm đã dùng và kết luận đáp án cuối rõ ràng. Trình bày gọn gàng, súc tích để học sinh đọc nhanh.")
        }
    }

    private fun extractCandidateText(responseBody: String): String {
        val root = JSONObject(responseBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw GeminiApiException("AI chưa trả về câu trả lời hợp lệ.")
        if (candidates.length() == 0) {
            throw GeminiApiException("AI không thể tạo câu trả lời cho nội dung này.")
        }
        val firstContent = candidates.getJSONObject(0).optJSONObject("content")
        val parts = firstContent?.optJSONArray("parts")
        val text = parts?.optJSONObject(0)?.optString("text").orEmpty().trim()
        if (text.isEmpty()) {
            throw GeminiApiException("Phản hồi từ AI bị trống. Vui lòng thử lại.")
        }
        return text
    }

    private fun parseStructuredAnswer(
        rawText: String,
        questionText: String,
        hasImage: Boolean
    ): AiAnswerResult {
        // Loại bỏ markdown fence ```json ... ``` nếu model vô tình bọc thêm
        val cleaned = rawText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val parsed = runCatching {
            val json = JSONObject(cleaned)
            AiAnswerResult(
                id = UUID.randomUUID().toString(),
                questionText = questionText,
                hasImage = hasImage,
                subject = json.optString("subject", "Tổng hợp").ifBlank { "Tổng hợp" },
                difficulty = json.optString("difficulty", "Trung bình").ifBlank { "Trung bình" },
                answerBody = json.optString("answer", rawText).ifBlank { rawText },
                isMockResponse = false
            )
        }

        return parsed.getOrElse {
            AiAnswerResult(
                id = UUID.randomUUID().toString(),
                questionText = questionText,
                hasImage = hasImage,
                subject = detectSubjectFallback(questionText),
                difficulty = "Trung bình",
                answerBody = rawText,
                isMockResponse = false
            )
        }
    }

    private fun mapHttpError(statusCode: Int, errorBody: String): GeminiApiException {
        return when (statusCode) {
            400 -> GeminiApiException("Yêu cầu gửi tới AI không hợp lệ (HTTP 400). Kiểm tra lại câu hỏi hoặc ảnh.")
            401, 403 -> GeminiApiException("GEMINI_API_KEY không hợp lệ hoặc chưa được cấp quyền (HTTP $statusCode).")
            429 -> GeminiApiException("Bạn đang hỏi quá nhanh hoặc đã hết hạn mức miễn phí tạm thời (HTTP 429). Vui lòng đợi lát rồi thử lại.")
            in 500..599 -> GeminiApiException("Máy chủ Gemini đang bận (HTTP $statusCode). Vui lòng thử lại sau.")
            else -> GeminiApiException("Lỗi kết nối Gemini API (HTTP $statusCode): ${errorBody.take(120)}")
        }
    }

    /**
     * Tạo câu trả lời giả lập có cấu trúc khi người dùng chưa cấu hình `GEMINI_API_KEY`
     * để vẫn kiểm thử trọn vẹn luồng UI và các nút mở rộng trên emulator.
     */
    private suspend fun createMockAnswer(
        question: String,
        hasImage: Boolean,
        profile: UserStudyProfile
    ): AiAnswerResult {
        delay(550)
        val detectedSubject = detectSubjectFallback(question)
        val levelName = when (profile.educationLevel) {
            EducationLevel.MIDDLE_SCHOOL -> "Cấp 2"
            EducationLevel.HIGH_SCHOOL -> "Cấp 3"
            EducationLevel.UNIVERSITY -> "Đại học"
        }
        val styleName = when (profile.explanationStyle) {
            ExplanationStyle.CONCISE -> "Ngắn gọn"
            ExplanationStyle.DETAILED -> "Chi tiết"
            ExplanationStyle.STEP_BY_STEP -> "Từng bước"
        }

        val answer = buildString {
            append("[Chế độ giả lập — chưa có GEMINI_API_KEY trong local.properties]\n\n")
            append("• Đối tượng: $levelName | Kiểu giải thích: $styleName\n")
            if (hasImage) {
                append("• Đã nhận ảnh bài tập đã nén thành công.\n")
            }
            append("\n1) Các bước logic:\n")
            append("- Bước 1: Đọc kỹ dữ kiện trong câu hỏi: \"$question\".\n")
            append("- Bước 2: Xác định kiến thức nền thuộc môn $detectedSubject và lập kế hoạch giải.\n")
            append("- Bước 3: Triển khai tính toán/phân tích từng bước cẩn thận.\n\n")
            append("2) Công thức / Khái niệm sử dụng:\n")
            append("- Áp dụng quy tắc cốt lõi của môn $detectedSubject tương ứng với trình độ $levelName.\n\n")
            append("3) Đáp án cuối cùng:\n")
            append("Đây là kết quả mẫu. Khi bạn thêm GEMINI_API_KEY vào local.properties, Gemini sẽ giải chi tiết bài này theo dữ kiện thật.")
        }

        return AiAnswerResult(
            id = UUID.randomUUID().toString(),
            questionText = question,
            hasImage = hasImage,
            subject = detectedSubject,
            difficulty = "Trung bình",
            answerBody = answer,
            isMockResponse = true
        )
    }

    private fun createMockFollowUp(action: FollowUpAction, question: String): String {
        return when (action) {
            FollowUpAction.SIMPLER ->
                "[Mẫu] Giải thích đơn giản hơn cho \"$question\": Hãy tưởng tượng bài toán như chia đều kẹo cho các bạn — tìm xem mỗi phần bằng bao nhiêu rồi gộp lại."
            FollowUpAction.ALTERNATIVE ->
                "[Mẫu] Cách giải khác: Thay vì biến đổi trực tiếp, bạn có thể thử phương pháp đặt ẩn phụ hoặc vẽ sơ đồ tóm tắt dữ kiện để kiểm tra nhanh."
            FollowUpAction.SUMMARY ->
                "[Mẫu] Khái niệm chính:\n- Xác định đúng giả thiết & kết luận.\n- Viết công thức chuẩn đơn vị.\n- Kiểm tra lại đáp án bằng cách thế ngược."
            FollowUpAction.COMMON_MISTAKES ->
                "[Mẫu] Lỗi thường gặp:\n1. Quên đổi đơn vị trước khi tính.\n2. Nhầm dấu khi chuyển vế.\n3. Bỏ sót điều kiện xác định của ẩn."
            FollowUpAction.NEXT_QUESTIONS ->
                "[Mẫu] Câu hỏi gợi ý tiếp theo:\n1. Nếu thay đổi một hệ số trong đề bài trên, kết quả thay đổi thế nào?\n2. Bạn hãy thử giải một bài tương tự ở mức độ nâng cao hơn một chút nhé."
        }
    }

    /**
     * Nhận diện nhanh môn học dựa theo từ khóa khi chạy ở chế độ giả lập hoặc fallback.
     */
    fun detectSubjectFallback(question: String): String {
        val q = question.lowercase()
        return when {
            listOf("phương trình", "tam giác", "đạo hàm", "tích phân", "toán", "x =", "sin", "cos", "hàm số").any { q.contains(it) } -> "Toán"
            listOf("vật lý", "lực", "vận tốc", "điện trở", "định luật ôm", "quang học", "cơ học").any { q.contains(it) } -> "Vật lý"
            listOf("hóa", "mol", "nguyên tử", "phản ứng", "axit", "bazơ", "h2so4").any { q.contains(it) } -> "Hóa học"
            listOf("sinh học", "tế bào", "di truyền", "adn", "quang hợp", "hệ sinh thái").any { q.contains(it) } -> "Sinh học"
            listOf("ngữ văn", "văn học", "phân tích", "tác phẩm", "thơ", "nghị luận").any { q.contains(it) } -> "Ngữ văn"
            listOf("tiếng anh", "english", "tense", "grammar", "vocabulary").any { q.contains(it) } -> "Tiếng Anh"
            listOf("code", "kotlin", "java", "python", "thuật toán", "lập trình", "hàm", "biến", "mảng", "sql").any { q.contains(it) } -> "Lập trình"
            listOf("lịch sử", "chiến tranh", "triều đại", "năm ", "thế kỷ", "cách mạng").any { q.contains(it) } -> "Lịch sử"
            listOf("địa lý", "khí hậu", "địa hình", "sông ngòi", "dân số").any { q.contains(it) } -> "Địa lý"
            listOf("kinh tế", "quản trị", "tài chính", "marketing", "cung cầu").any { q.contains(it) } -> "Kinh tế"
            listOf("mạch điện", "kỹ thuật", "cơ khí", "vi điều khiển").any { q.contains(it) } -> "Kỹ thuật"
            else -> "Tổng hợp"
        }
    }

    private companion object {
        const val GEMINI_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/"
        val MODEL_PRIORITY = listOf(
            "gemini-flash-lite-latest",
            "gemini-2.5-flash-lite",
            "gemini-flash-latest"
        )
    }
}
