package com.example.aimentor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aimentor.R
import com.example.aimentor.data.model.AuthActionResult
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.data.model.EmailValidator
import com.example.aimentor.data.model.PasswordValidationError
import com.example.aimentor.data.model.PasswordValidator
import com.example.aimentor.repository.AuthRepository
import com.example.aimentor.repository.HybridAuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * File: AuthViewModel.kt
 * Tầng: ViewModel — quản lý trạng thái màn hình Đăng nhập, Đăng ký, xác minh 2FA và Đăng xuất.
 * Liên quan tới: `AuthModels.kt`, `AuthRepository.kt`, `AuthScreen.kt`, `MainActivity.kt`.
 */

/**
 * Hai chế độ của màn hình xác thực.
 */
enum class AuthFormMode {
    LOGIN,
    REGISTER
}

/**
 * Toàn bộ trạng thái giao diện của form Đăng nhập / Đăng ký / 2FA.
 * Gộp tất cả vào một `data class` giúp UI chỉ cần theo dõi 1 `StateFlow` duy nhất.
 */
data class AuthFormUiState(
    val mode: AuthFormMode = AuthFormMode.LOGIN,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val twoFactorCode: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val twoFactorError: String? = null,
    val generalError: String? = null,
    val isLoading: Boolean = false
)

/**
 * ViewModel điều khiển luồng xác thực người dùng.
 *
 * @param application Dùng để lấy chuỗi thông báo từ `strings.xml` và khởi tạo Repository.
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository: AuthRepository = HybridAuthRepository(application)

    /** Trạng thái phiên đăng nhập chung của toàn app. */
    val authState: StateFlow<AuthState> = authRepository.authState

    private val _uiState = MutableStateFlow(AuthFormUiState())
    /** Trạng thái dữ liệu đang nhập và lỗi hiển thị trên form. */
    val uiState: StateFlow<AuthFormUiState> = _uiState.asStateFlow()

    /**
     * Chuyển đổi qua lại giữa màn hình Đăng nhập và Đăng ký, đồng thời xóa thông báo lỗi cũ.
     */
    fun onSwitchMode(mode: AuthFormMode) {
        _uiState.update {
            it.copy(
                mode = mode,
                emailError = null,
                passwordError = null,
                confirmPasswordError = null,
                generalError = null
            )
        }
    }

    /** Cập nhật ô nhập email và xóa lỗi email ngay khi người dùng gõ lại. */
    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, generalError = null) }
    }

    /** Cập nhật ô nhập mật khẩu; nếu đang ở chế độ Đăng ký thì kiểm tra nhanh để xóa lỗi hợp lệ. */
    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, generalError = null) }
    }

    /** Cập nhật ô nhập lại mật khẩu. */
    fun onConfirmPasswordChanged(value: String) {
        _uiState.update {
            it.copy(confirmPassword = value, confirmPasswordError = null, generalError = null)
        }
    }

    /** Cập nhật ô nhập mã OTP 2FA. */
    fun onTwoFactorCodeChanged(value: String) {
        _uiState.update { it.copy(twoFactorCode = value, twoFactorError = null) }
    }

    /**
     * Kiểm tra dữ liệu đầu vào rồi gọi `AuthRepository` để Đăng nhập hoặc Đăng ký.
     *
     * Giải thích khái niệm `viewModelScope.launch`:
     * Gọi mạng Firebase là tác vụ tốn thời gian (bất đồng bộ), không thể chạy trên luồng giao
     * diện chính (Main Thread) vì sẽ làm đơ màn hình. `viewModelScope.launch` mở một coroutine
     * chạy ngầm an toàn và tự động hủy nếu người dùng thoát app.
     */
    fun onSubmitAuth() {
        val current = _uiState.value
        val app = getApplication<Application>()

        // 1. Kiểm tra định dạng email
        val emailError = if (!EmailValidator.isValid(current.email)) {
            app.getString(R.string.auth_error_invalid_email)
        } else {
            null
        }

        // 2. Kiểm tra mật khẩu:
        // - Khi Đăng ký: bắt buộc mật khẩu mạnh (>=8 ký tự, chữ hoa, chữ thường, số)
        // - Khi Đăng nhập: chỉ cần không để trống
        val passwordError = if (current.mode == AuthFormMode.REGISTER) {
            when (PasswordValidator.validate(current.password)) {
                PasswordValidationError.TOO_SHORT -> app.getString(R.string.auth_password_too_short)
                PasswordValidationError.MISSING_UPPERCASE -> app.getString(R.string.auth_password_missing_upper)
                PasswordValidationError.MISSING_LOWERCASE -> app.getString(R.string.auth_password_missing_lower)
                PasswordValidationError.MISSING_DIGIT -> app.getString(R.string.auth_password_missing_digit)
                PasswordValidationError.MISSING_SPECIAL_CHAR -> app.getString(R.string.auth_password_missing_special)
                null -> null
            }
        } else {
            if (current.password.isBlank()) app.getString(R.string.auth_password_empty) else null
        }

        // 3. Kiểm tra nhập lại mật khẩu (chỉ áp dụng khi Đăng ký)
        val confirmError = if (
            current.mode == AuthFormMode.REGISTER &&
            current.confirmPassword != current.password
        ) {
            app.getString(R.string.auth_confirm_password_mismatch)
        } else {
            null
        }

        if (emailError != null || passwordError != null || confirmError != null) {
            _uiState.update {
                it.copy(
                    emailError = emailError,
                    passwordError = passwordError,
                    confirmPasswordError = confirmError
                )
            }
            return
        }

        // 4. Bật trạng thái loading và gọi Repository
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null) }
            val result = if (current.mode == AuthFormMode.LOGIN) {
                authRepository.signIn(current.email, current.password)
            } else {
                authRepository.register(current.email, current.password)
            }
            when (result) {
                is AuthActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            password = "",
                            confirmPassword = "",
                            generalError = null
                        )
                    }
                }
                is AuthActionResult.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, generalError = result.message)
                    }
                }
            }
        }
    }

    /**
     * Gửi mã xác minh 2 bước (2FA) khi tài khoản đang ở trạng thái chờ OTP.
     */
    fun onSubmitTwoFactor() {
        val code = _uiState.value.twoFactorCode
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, twoFactorError = null) }
            when (val result = authRepository.verifyTwoFactorCode(code)) {
                is AuthActionResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, twoFactorCode = "") }
                }
                is AuthActionResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, twoFactorError = result.message) }
                }
            }
        }
    }

    /** Bật hoặc tắt khung xác thực 2 bước (2FA) từ màn hình Cài đặt. */
    fun onToggleTwoFactor(enabled: Boolean) {
        authRepository.setTwoFactorEnabled(enabled)
    }

    /** Đăng xuất người dùng hiện tại và xóa sạch các ô nhập trên form. */
    fun onSignOut() {
        authRepository.signOut()
        _uiState.value = AuthFormUiState()
    }

    /** Xóa toàn bộ dữ liệu học tập của tài khoản theo yêu cầu GDPR/COPPA và đăng xuất. */
    fun onDeleteAccountData(uid: String) {
        viewModelScope.launch {
            authRepository.deleteAccountData(uid)
            _uiState.value = AuthFormUiState()
        }
    }
}
