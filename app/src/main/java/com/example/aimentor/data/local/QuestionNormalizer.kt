/**
 * QuestionNormalizer.kt — Tầng Data / Local
 *
 * Mục đích: Chuẩn hóa câu hỏi trước khi so khớp cache (Giai đoạn 6).
 * Đảm bảo "Phương trình bậc 2?" và "phuong trinh bac 2" đều tìm được cache giống nhau.
 *
 * Lý do thiết kế: Người dùng thường hỏi cùng 1 câu theo nhiều cách khác nhau
 * (viết hoa/thường, có/không dấu câu, khoảng trắng thừa).
 * Chuẩn hóa giúp tăng tỷ lệ cache hit, giảm chi phí gọi AI.
 *
 * Liên quan: GeminiAskAiRepository.kt (dùng khi lưu và tra cache)
 *            QaDao.findByNormalized() (truy vấn theo normalized)
 */
package com.example.aimentor.data.local

/**
 * Object singleton cung cấp hàm chuẩn hóa câu hỏi.
 * Dùng "object" thay vì "class" vì không cần trạng thái, chỉ có hàm thuần túy.
 */
object QuestionNormalizer {

    /**
     * Chuẩn hóa câu hỏi để so khớp cache.
     * Thực hiện các bước:
     * 1. Chuyển về chữ thường (lowercase)
     * 2. Bỏ dấu câu và ký tự đặc biệt
     * 3. Gộp nhiều khoảng trắng thành 1
     * 4. Cắt khoảng trắng đầu/cuối
     *
     * Ví dụ: "Phương trình bậc 2 là gì??!" → "phuong trinh bac 2 la gi"
     *
     * Lưu ý: KHÔNG loại bỏ dấu tiếng Việt (ă, đ, ơ, ư...) vì
     * "bac 2" và "bậc 2" là khác nhau về nghĩa trong một số trường hợp.
     * Chỉ bỏ dấu câu (., !, ?, ...) và ký tự đặc biệt.
     *
     * @param text câu hỏi gốc
     * @return câu hỏi đã chuẩn hóa
     */
    fun normalize(text: String): String {
        return text
            .lowercase()                                     // chuyển thường
            // Giữ lại toàn bộ chữ cái Unicode (bao gồm đủ dấu tiếng Việt), chữ số và khoảng trắng; bỏ dấu câu
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")                     // gộp khoảng trắng
            .trim()                                          // bỏ khoảng đầu/cuối
    }

    /**
     * Tính độ tương đồng đơn giản giữa 2 câu đã chuẩn hóa.
     * Dùng Jaccard similarity: tỷ lệ từ chung / tổng từ duy nhất.
     *
     * Ví dụ: "phuong trinh bac 2" và "phuong trinh cap 2"
     * → Chung: {"phuong", "trinh", "2"} = 3
     * → Tổng: {"phuong", "trinh", "bac", "cap", "2"} = 5
     * → Similarity = 3/5 = 0.6 (60%)
     *
     * @param a câu đã chuẩn hóa
     * @param b câu đã chuẩn hóa
     * @return độ tương đồng từ 0.0 (khác hoàn toàn) đến 1.0 (giống hệt)
     */
    fun similarity(a: String, b: String): Double {
        val wordsA = a.split(" ").toSet()
        val wordsB = b.split(" ").toSet()
        val intersection = wordsA.intersect(wordsB).size
        val union = wordsA.union(wordsB).size
        return if (union == 0) 1.0 else intersection.toDouble() / union
    }

    /**
     * Kiểm tra 2 câu có "đủ giống" để coi là cache hit không.
     * Ngưỡng 0.8 = 80% từ chung — đủ chặt để tránh false positive.
     *
     * @param a câu đã chuẩn hóa thứ nhất
     * @param b câu đã chuẩn hóa thứ hai
     * @return true nếu đủ giống để dùng cache
     */
    fun isSimilarEnough(a: String, b: String): Boolean {
        // Nếu hoàn toàn giống nhau thì chắc chắn là cache hit
        if (a == b) return true
        // Nếu khác nhau quá nhiều ký tự thì bỏ qua (tối ưu hóa)
        val lengthRatio = minOf(a.length, b.length).toDouble() / maxOf(a.length, b.length, 1)
        if (lengthRatio < 0.5) return false
        return similarity(a, b) >= 0.8
    }
}
