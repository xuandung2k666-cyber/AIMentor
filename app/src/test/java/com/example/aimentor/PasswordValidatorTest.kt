/**
 * PasswordValidatorTest.kt — Unit Test (JUnit 4)
 *
 * Mục đích: Kiểm tra logic kiểm tra độ mạnh mật khẩu trong [PasswordValidator]
 * để đảm bảo từ chối mật khẩu yếu đúng từng điều kiện và chấp nhận mật khẩu mạnh.
 */
package com.example.aimentor

import com.example.aimentor.data.model.PasswordValidationError
import com.example.aimentor.data.model.PasswordValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PasswordValidatorTest {

    @Test
    fun validate_shortPassword_returnsTooShort() {
        // Tình huống: Mật khẩu ít hơn 8 ký tự ("Ab1")
        // Kết quả mong đợi: Trả về PasswordValidationError.TOO_SHORT
        val result = PasswordValidator.validate("Ab1")
        assertEquals(PasswordValidationError.TOO_SHORT, result)
    }

    @Test
    fun validate_missingUppercase_returnsMissingUppercase() {
        // Tình huống: Mật khẩu đủ 8 ký tự nhưng toàn chữ thường và số ("abcdef12")
        // Kết quả mong đợi: Trả về PasswordValidationError.MISSING_UPPERCASE
        val result = PasswordValidator.validate("abcdef12")
        assertEquals(PasswordValidationError.MISSING_UPPERCASE, result)
    }

    @Test
    fun validate_missingLowercase_returnsMissingLowercase() {
        // Tình huống: Mật khẩu đủ 8 ký tự nhưng chỉ có chữ hoa và số ("ABCDEF12")
        // Kết quả mong đợi: Trả về PasswordValidationError.MISSING_LOWERCASE
        val result = PasswordValidator.validate("ABCDEF12")
        assertEquals(PasswordValidationError.MISSING_LOWERCASE, result)
    }

    @Test
    fun validate_missingDigit_returnsMissingDigit() {
        // Tình huống: Mật khẩu có chữ hoa và thường nhưng thiếu chữ số ("Abcdefgh")
        // Kết quả mong đợi: Trả về PasswordValidationError.MISSING_DIGIT
        val result = PasswordValidator.validate("Abcdefgh")
        assertEquals(PasswordValidationError.MISSING_DIGIT, result)
    }

    @Test
    fun validate_missingSpecialChar_returnsMissingSpecialChar() {
        // Tình huống: Mật khẩu có chữ hoa, thường và số nhưng thiếu ký tự đặc biệt ("HocTap2026")
        // Kết quả mong đợi: Trả về PasswordValidationError.MISSING_SPECIAL_CHAR
        val result = PasswordValidator.validate("HocTap2026")
        assertEquals(PasswordValidationError.MISSING_SPECIAL_CHAR, result)
    }

    @Test
    fun validate_strongPassword_returnsNull() {
        // Tình huống: Mật khẩu đạt đủ 5 tiêu chí ("HocTap@2026")
        // Kết quả mong đợi: Trả về null (hợp lệ)
        val result = PasswordValidator.validate("HocTap@2026")
        assertNull(result)
    }
}
