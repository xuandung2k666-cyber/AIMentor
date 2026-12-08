/**
 * AskAiFlowTest.kt — Android ViewBinding Test (androidTest)
 *
 * Mục đích: Kiểm tra inflate và các thành phần giao diện chính trên `res/layout/layout_hoi_ai.xml`.
 */
package com.example.aimentor

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aimentor.databinding.LayoutHoiAiBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AskAiFlowTest {

    @Test
    fun askAiLayout_inflatesAndHasExpectedControls() {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val themedContext = ContextThemeWrapper(targetContext, R.style.Theme_AIMentor)
        val binding = LayoutHoiAiBinding.inflate(LayoutInflater.from(themedContext))

        assertNotNull(binding.edtQuestion)
        assertNotNull(binding.btnSubmitQuestion)
        assertNotNull(binding.btnTakePhoto)
        assertNotNull(binding.btnPickGallery)
        assertNotNull(binding.btnVoiceInput)

        binding.edtQuestion.setText("Định luật Ôm")
        assertEquals("Định luật Ôm", binding.edtQuestion.text.toString())

        binding.cardAiAnswer.visibility = View.VISIBLE
        binding.tvAnswerBody.text = "Chuyển vế ta được x = 5 - 2 = 3."
        assertEquals("Chuyển vế ta được x = 5 - 2 = 3.", binding.tvAnswerBody.text.toString())
    }
}
