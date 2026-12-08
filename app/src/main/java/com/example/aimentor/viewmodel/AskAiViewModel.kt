package com.example.aimentor.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aimentor.R
import com.example.aimentor.data.local.ImageCompressor
import com.example.aimentor.data.model.AiAnswerResult
import com.example.aimentor.data.model.CompressedImagePayload
import com.example.aimentor.data.model.FollowUpAction
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.repository.AskAiRepository
import com.example.aimentor.repository.GeminiAskAiRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * File: AskAiViewModel.kt
 * Tầng: ViewModel — quản lý toàn bộ state của màn hình Hỏi AI (chữ, ảnh đã nén, trạng thái loading,
 * câu trả lời hiện tại, lỗi và các phần mở rộng theo từng nút bấm).
 * Liên quan tới: `AskAiRepository.kt`, `ImageCompressor.kt`, `AskAiModels.kt`, `AskAiScreen.kt`.
 */

/**
 * Trạng thái UI của tab Hỏi AI.
 */
data class AskAiUiState(
    val questionText: String = "",
    val selectedImageUri: Uri? = null,
    val previewBitmap: Bitmap? = null,
    val compressedImage: CompressedImagePayload? = null,
    val isCompressingImage: Boolean = false,
    val isLoadingAnswer: Boolean = false,
    val loadingFollowUp: FollowUpAction? = null,
    val errorMessage: String? = null,
    val currentAnswer: AiAnswerResult? = null
)

/**
 * ViewModel điều khiển tab Hỏi AI (chữ và ảnh).
 */
class AskAiViewModel(application: Application) : AndroidViewModel(application) {

    private val askAiRepository: AskAiRepository = GeminiAskAiRepository(application)

    private val _uiState = MutableStateFlow(AskAiUiState())
    /** StateFlow cung cấp dữ liệu cho `AskAiScreen`. */
    val uiState: StateFlow<AskAiUiState> = _uiState.asStateFlow()

    /** Cập nhật câu hỏi người dùng đang gõ. */
    fun onQuestionChanged(text: String) {
        _uiState.update { it.copy(questionText = text, errorMessage = null) }
    }

    /**
     * Xử lý khi người dùng chọn ảnh từ Thư viện hoặc chụp xong từ Camera:
     * chạy coroutine nén ảnh và tạo ảnh preview nhỏ để giao diện không bị giật.
     *
     * @param uri Đường dẫn ảnh vừa chọn/chụp.
     */
    fun onImageSelected(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedImageUri = uri,
                    isCompressingImage = true,
                    errorMessage = null
                )
            }
            val compressed = ImageCompressor.compressUri(app, uri)
            val preview = ImageCompressor.loadPreviewBitmap(app, uri)
            if (compressed == null) {
                _uiState.update {
                    it.copy(
                        selectedImageUri = null,
                        previewBitmap = null,
                        compressedImage = null,
                        isCompressingImage = false,
                        errorMessage = app.getString(R.string.ask_ai_image_read_error)
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        previewBitmap = preview,
                        compressedImage = compressed,
                        isCompressingImage = false
                    )
                }
            }
        }
    }

    /** Xóa ảnh đã đính kèm trước khi gửi. */
    fun onRemoveImage() {
        _uiState.update {
            it.copy(
                selectedImageUri = null,
                previewBitmap = null,
                compressedImage = null
            )
        }
    }

    /**
     * Gửi câu hỏi (chữ và/hoặc ảnh) lên AI theo hồ sơ học tập hiện tại.
     *
     * @param profile Hồ sơ cấp học/môn học/kiểu giải thích của học sinh.
     * @param uid ID người dùng hiện tại để lưu Room/Firestore và tra cache.
     */
    fun onSubmitQuestion(profile: UserStudyProfile, uid: String) {
        val state = _uiState.value
        val app = getApplication<Application>()
        if (state.questionText.isBlank() && state.compressedImage == null) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.ask_ai_empty_input)) }
            return
        }
        if (state.isCompressingImage) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingAnswer = true,
                    errorMessage = null
                )
            }

            val result = askAiRepository.askQuestion(
                question = state.questionText,
                image = state.compressedImage,
                profile = profile,
                uid = uid
            )

            result.fold(
                onSuccess = { answer ->
                    _uiState.update {
                        it.copy(
                            isLoadingAnswer = false,
                            currentAnswer = answer,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingAnswer = false,
                            errorMessage = error.message ?: app.getString(R.string.ask_ai_error_generic)
                        )
                    }
                }
            )
        }
    }

    /**
     * Bấm một trong 5 nút mở rộng dưới câu trả lời để AI tạo nội dung bổ sung.
     * Nếu phần đó đã được tạo trước đó rồi thì không gọi API lại (tiết kiệm chi phí).
     */
    fun onRequestFollowUp(action: FollowUpAction, profile: UserStudyProfile) {
        val answer = _uiState.value.currentAnswer ?: return
        if (answer.followUpOutputs.containsKey(action)) return
        if (_uiState.value.loadingFollowUp != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(loadingFollowUp = action, errorMessage = null) }
            val result = askAiRepository.requestFollowUp(action, answer, profile)
            result.fold(
                onSuccess = { extraText ->
                    _uiState.update { current ->
                        val latest = current.currentAnswer ?: return@update current.copy(loadingFollowUp = null)
                        val updatedMap = latest.followUpOutputs + (action to extraText)
                        current.copy(
                            loadingFollowUp = null,
                            currentAnswer = latest.copy(followUpOutputs = updatedMap)
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            loadingFollowUp = null,
                            errorMessage = error.message
                                ?: getApplication<Application>().getString(R.string.ask_ai_error_generic)
                        )
                    }
                }
            )
        }
    }
}
