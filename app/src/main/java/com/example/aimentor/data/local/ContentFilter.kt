/**
 * ContentFilter.kt — Tầng Data / Local (Bảo mật & An toàn nội dung)
 *
 * Mục đích: Lọc nội dung spam, ký tự lặp vô nghĩa hoặc từ khóa không phù hợp trước khi
 * gửi câu hỏi lên Gemini API, giúp bảo vệ học sinh và tránh lãng phí chi phí API.
 *
 * Liên quan tới: `AskAiRepository.kt` (chặn trước khi gọi Gemini).
 */
package com.example.aimentor.data.local

/**
 * Kết quả kiểm tra an toàn nội dung.
 */
sealed class ContentFilterResult {
    object Allowed : ContentFilterResult()
    data class Blocked(val reason: String) : ContentFilterResult()
}

/**
 * Bộ lọc từ khóa & spam cục bộ chạy tức thì trước khi gửi mạng.
 */
object ContentFilter {

    private val blockedKeywords = listOf(
        "hack tài khoản", "ddos", "phishing", "spam", "cờ bạc",
        "cá độ", "18+", "khiêu dâm", "ma túy", "chế tạo bom", "tự tử"
    )

    /**
     * Kiểm tra câu hỏi có phù hợp với mục đích học tập hay không.
     *
     * @param text Nội dung câu hỏi người dùng nhập.
     * @return [ContentFilterResult.Allowed] nếu hợp lệ, hoặc [ContentFilterResult.Blocked] kèm lý do thân thiện.
     */
    fun check(text: String): ContentFilterResult {
        val clean = text.trim()
        if (clean.isEmpty()) return ContentFilterResult.Allowed

        val lower = clean.lowercase()

        // 1. Kiểm tra danh sách từ khóa cấm
        if (blockedKeywords.any { lower.contains(it) }) {
            return ContentFilterResult.Blocked(
                "Nội dung không phù hợp với mục đích học tập. Vui lòng đặt câu hỏi về bài học nhé!"
            )
        }

        // 2. Chặn spam lặp 1 ký tự quá dài (ví dụ: "aaaaaaaaaaaaaaa")
        val hasSpamRepeat = Regex("(.)\\1{9,}").containsMatchIn(lower)
        if (hasSpamRepeat) {
            return ContentFilterResult.Blocked(
                "Câu hỏi có dấu hiệu spam ký tự lặp lại. Vui lòng nhập nội dung rõ ràng hơn!"
            )
        }

        return ContentFilterResult.Allowed
    }
}
