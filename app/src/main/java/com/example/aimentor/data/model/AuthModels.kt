package com.example.aimentor.data.model

/**
 * File: AuthModels.kt
 * Tầng: Data (Model) — định nghĩa mô hình người dùng, trạng thái đăng nhập, kết quả xác thực
 * và bộ kiểm tra hợp lệ mật khẩu/email thuần Kotlin.
 * Liên quan tới: `AuthRepository.kt`, `AuthViewModel.kt`, `AuthScreen.kt`, và bộ Unit Test ở Giai đoạn 12.
 */

/**
 * Thông tin tối thiểu của tài khoản học sinh/sinh viên đang đăng nhập.
 *
 * @property uid Mã định danh duy nhất của user (lấy từ Firebase UID hoặc ID cục bộ khi chạy giả lập).
 * @property email Địa chỉ email đăng nhập.
 * @property twoFactorEnabled Cờ cho biết người dùng có đang bật xác thực 2 bước (2FA) hay không.
 */
data class AuthUser(
    val uid: String,
    val email: String,
    val twoFactorEnabled: Boolean = false
)

/**
 * Trạng thái xác thực toàn ứng dụng, quyết định màn hình nào được phép hiển thị.
 * Thiết kế dạng `sealed interface` để `when` kiểm tra đủ mọi trường hợp ngay lúc biên dịch.
 */
sealed interface AuthState {
    /** Đang kiểm tra phiên đăng nhập cũ khi mới mở app. */
    data object Loading : AuthState

    /** Chưa đăng nhập: chỉ được hiển thị màn hình Đăng nhập / Đăng ký. */
    data object Unauthenticated : AuthState

    /**
     * Đã đúng email/mật khẩu nhưng tài khoản đang bật 2FA nên chờ nhập mã xác minh bước 2.
     *
     * @property user Tài khoản đang chờ xác minh 2FA.
     * @property demoOtpHint Mã OTP mô phỏng (chỉ dùng khi chưa cấu hình Firebase MFA thật).
     */
    data class PendingTwoFactor(
        val user: AuthUser,
        val demoOtpHint: String? = null
    ) : AuthState

    /** Đã đăng nhập thành công và có thể truy cập các màn hình chính của app. */
    data class Authenticated(val user: AuthUser) : AuthState
}

/**
 * Kết quả trả về từ các thao tác đăng nhập / đăng ký / xác minh 2FA.
 */
sealed interface AuthActionResult {
    /** Thao tác thành công. */
    data object Success : AuthActionResult

    /**
     * Thao tác thất bại kèm thông báo tiếng Việt thân thiện cho học sinh.
     *
     * @property message Nội dung lỗi dễ hiểu (ví dụ: sai mật khẩu, mất mạng...).
     */
    data class Error(val message: String) : AuthActionResult
}

/**
 * Các loại lỗi kiểm tra độ mạnh mật khẩu để UI ánh xạ sang chuỗi trong `strings.xml`.
 */
enum class PasswordValidationError {
    TOO_SHORT,
    MISSING_UPPERCASE,
    MISSING_LOWERCASE,
    MISSING_DIGIT,
    MISSING_SPECIAL_CHAR
}

/**
 * Bộ kiểm tra độ mạnh mật khẩu thuần Kotlin (không phụ thuộc Android Context nên rất dễ Unit Test).
 *
 * Quy tắc mật khẩu mạnh theo yêu cầu:
 * - Tối thiểu 8 ký tự
 * - Có ít nhất 1 chữ hoa (A-Z)
 * - Có ít nhất 1 chữ thường (a-z)
 * - Có ít nhất 1 chữ số (0-9)
 * - Có ít nhất 1 ký tự đặc biệt (ví dụ: @, #, !, $, ...)
 */
object PasswordValidator {

    /** Độ dài tối thiểu bắt buộc của mật khẩu. */
    const val MIN_PASSWORD_LENGTH = 8

    /**
     * Kiểm tra một chuỗi mật khẩu có đạt tiêu chuẩn bảo mật hay không.
     *
     * @param password Mật khẩu người dùng nhập.
     * @return `null` nếu hợp lệ, ngược lại trả về [PasswordValidationError] đầu tiên chưa đạt.
     */
    fun validate(password: String): PasswordValidationError? {
        if (password.length < MIN_PASSWORD_LENGTH) {
            return PasswordValidationError.TOO_SHORT
        }
        if (password.none { it.isUpperCase() }) {
            return PasswordValidationError.MISSING_UPPERCASE
        }
        if (password.none { it.isLowerCase() }) {
            return PasswordValidationError.MISSING_LOWERCASE
        }
        if (password.none { it.isDigit() }) {
            return PasswordValidationError.MISSING_DIGIT
        }
        if (password.none { !it.isLetterOrDigit() }) {
            return PasswordValidationError.MISSING_SPECIAL_CHAR
        }
        return null
    }
}

/**
 * Bộ kiểm tra định dạng email đơn giản dùng chung cho cả UI và Unit Test.
 */
object EmailValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /**
     * Kiểm tra chuỗi email có hợp lệ hay không.
     *
     * @param email Chuỗi email đã hoặc chưa trim.
     * @return `true` nếu đúng định dạng email cơ bản.
     */
    fun isValid(email: String): Boolean {
        return EMAIL_REGEX.matches(email.trim())
    }
}
