/**
 * LoginFlowTest.kt — Android ViewBinding Test (androidTest)
 *
 * Mục đích: Kiểm tra inflate và chuyển đổi chế độ Đăng nhập / Đăng ký trên `res/layout/layout_dang_nhap.xml`.
 */
package com.example.aimentor

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aimentor.databinding.LayoutDangNhapBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginFlowTest {

    @Test
    fun authLayout_inflatesAndShowsError() {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val themedContext = ContextThemeWrapper(targetContext, R.style.Theme_AIMentor)
        val binding = LayoutDangNhapBinding.inflate(LayoutInflater.from(themedContext))

        assertNotNull(binding.edtEmail)
        assertNotNull(binding.edtPassword)
        assertNotNull(binding.btnSubmitAuth)

        binding.tilEmail.error = "Email không đúng định dạng."
        assertEquals("Email không đúng định dạng.", binding.tilEmail.error.toString())

        binding.toggleAuthMode.check(R.id.btnTabRegister)
        assertEquals(R.id.btnTabRegister, binding.toggleAuthMode.checkedButtonId)
    }
}
