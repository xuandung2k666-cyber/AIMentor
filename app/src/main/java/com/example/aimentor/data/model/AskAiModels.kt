package com.example.aimentor.data.model

/**
 * File: AskAiModels.kt
 * Tầng: Data (Model) — định nghĩa cấu trúc câu trả lời từ Gemini AI, độ khó, các hành động
 * mở rộng (giải thích đơn giản hơn, cách giải khác, tóm tắt, lỗi thường gặp, câu hỏi gợi ý)
 * và kết quả trả về.
 * Liên quan tới: `GeminiApiClient.kt`, `AskAiRepository.kt`, `AskAiViewModel.kt`, `AskAiScreen.kt`.
 */

/**
 * Các nút hành động mở rộng ngay dưới mỗi câu trả lời của AI.
 */
enum class FollowUpAction {
    /** Giải thích lại bằng ngôn ngữ đơn giản hơn cho dễ hiểu. */
    SIMPLER,
    /** Trình bày một phương pháp/hướng giải khác. */
    ALTERNATIVE,
    /** Tóm tắt nhanh các công thức/khái niệm cốt lõi. */
    SUMMARY,
    /** Chỉ ra những lỗi sai học sinh hay mắc ở dạng bài này. */
    COMMON_MISTAKES,
    /** Đề xuất 1-2 câu hỏi tiếp theo để học sinh luyện sâu hơn. */
    NEXT_QUESTIONS
}

/**
 * Câu trả lời có cấu trúc trả về từ Gemini API (hoặc chế độ giả lập).
 *
 * @property id Mã định danh bản ghi câu hỏi/trả lời (dùng để nối sang Room ở Giai đoạn 5).
 * @property questionText Nội dung câu hỏi dạng chữ do học sinh nhập (hoặc mô tả ảnh).
 * @property hasImage Cờ cho biết câu hỏi có đính kèm ảnh bài tập hay không.
 * @property subject Môn học AI tự nhận diện (Toán, Vật lý, Hóa học, Lập trình...).
 * @property difficulty Độ khó AI ước lượng (Cơ bản / Trung bình / Nâng cao).
 * @property answerBody Nội dung lời giải chính gồm các bước logic, công thức và đáp án cuối.
 * @property isMockResponse `true` nếu trả lời được tạo từ chế độ giả lập do thiếu `GEMINI_API_KEY`.
 * @property followUpOutputs Bản đồ lưu các phần mở rộng người dùng đã bấm tạo thêm.
 */
data class AiAnswerResult(
    val id: String = "",
    val questionText: String,
    val hasImage: Boolean = false,
    val subject: String,
    val difficulty: String,
    val answerBody: String,
    val isMockResponse: Boolean = false,
    /** true nếu câu trả lời lấy từ cache Room (không gọi Gemini) */
    val isCached: Boolean = false,
    /** true nếu có lỗi (mạng, API, rate limit) */
    val isError: Boolean = false,
    val followUpOutputs: Map<FollowUpAction, String> = emptyMap()
)

/**
 * Ảnh đã nén sẵn sàng để hiển thị preview hoặc gửi kèm prompt lên Gemini API.
 *
 * @property base64Jpeg Chuỗi Base64 của ảnh JPEG sau khi thu nhỏ và nén.
 * @property mimeType Kiểu MIME chuẩn (mặc định `image/jpeg`).
 * @property sizeKb Dung lượng sau khi nén tính theo KB để kiểm soát băng thông.
 */
data class CompressedImagePayload(
    val base64Jpeg: String,
    val mimeType: String = "image/jpeg",
    val sizeKb: Int
)
