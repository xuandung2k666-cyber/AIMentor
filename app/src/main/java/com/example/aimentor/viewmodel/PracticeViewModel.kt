/**
 * PracticeViewModel.kt — Tầng ViewModel
 *
 * Mục đích: Quản lý trạng thái làm bài luyện tập (Quiz) cho Tab Luyện tập:
 * - Gọi AI tạo bộ câu hỏi từ lịch sử câu đã hỏi
 * - Nhận câu trả lời từng câu (trắc nghiệm / trả lời ngắn / điền chỗ trống)
 * - Chấm điểm và phản hồi ngay lập tức sau mỗi câu
 * - Lưu kết quả hoàn thành vào Room (`quiz_results`)
 *
 * Liên quan tới: `PracticeRepository.kt`, `QuizModels.kt`, `PracticeScreen.kt`.
 */
package com.example.aimentor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aimentor.data.local.db.QuizResultEntity
import com.example.aimentor.data.model.QuizAnswerEvaluator
import com.example.aimentor.data.model.QuizQuestion
import com.example.aimentor.data.model.QuizQuestionType
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.repository.PracticeRepository
import com.example.aimentor.repository.RoomPracticeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * State hiển thị của màn hình Luyện tập.
 */
data class PracticeUiState(
    val isLoading: Boolean = false,
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOption: String = "",
    val textAnswer: String = "",
    val isCurrentSubmitted: Boolean = false,
    val isCurrentCorrect: Boolean = false,
    val correctCount: Int = 0,
    val isQuizFinished: Boolean = false,
    val errorMessage: String? = null,
    val historyResults: List<QuizResultEntity> = emptyList()
) {
    /** Câu hỏi đang hiển thị hiện tại (null nếu chưa bắt đầu hoặc đã xong). */
    val currentQuestion: QuizQuestion?
        get() = questions.getOrNull(currentIndex)
}

/**
 * ViewModel cho Tab Luyện tập.
 */
class PracticeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PracticeRepository = RoomPracticeRepository(application)

    private val _uid = MutableStateFlow("")
    private val _uiState = MutableStateFlow(PracticeUiState())
    val uiState: StateFlow<PracticeUiState> = _uiState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val _historyFlow: StateFlow<List<QuizResultEntity>> = _uid
        .filter { it.isNotBlank() }
        .flatMapLatest { uid -> repository.getQuizHistory(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            _historyFlow.collect { history ->
                _uiState.update { it.copy(historyResults = history) }
            }
        }
    }

    /** Cập nhật uid người dùng hiện tại để load đúng lịch sử quiz từ Room. */
    fun setUid(uid: String) {
        if (_uid.value != uid) {
            _uid.value = uid
        }
    }

    /** Tạo một bộ quiz mới từ các câu hỏi đã hỏi trong Room. */
    fun startNewQuiz(profile: UserStudyProfile) {
        val uid = _uid.value
        if (uid.isBlank()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    isQuizFinished = false,
                    questions = emptyList(),
                    currentIndex = 0,
                    selectedOption = "",
                    textAnswer = "",
                    isCurrentSubmitted = false,
                    correctCount = 0
                )
            }

            val result = repository.generateQuizFromHistory(uid, profile)
            result.fold(
                onSuccess = { generated ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            questions = generated,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Không tạo được bài tập."
                        )
                    }
                }
            )
        }
    }

    /** Chọn một phương án trắc nghiệm (chỉ cho phép khi chưa bấm Kiểm tra). */
    fun onOptionSelected(option: String) {
        if (_uiState.value.isCurrentSubmitted) return
        _uiState.update { it.copy(selectedOption = option, errorMessage = null) }
    }

    /** Cập nhật nội dung nhập cho câu trả lời ngắn hoặc điền chỗ trống. */
    fun onTextAnswerChanged(text: String) {
        if (_uiState.value.isCurrentSubmitted) return
        _uiState.update { it.copy(textAnswer = text, errorMessage = null) }
    }

    /**
     * Chấm điểm ngay câu hiện tại và hiển thị phản hồi + giải thích.
     */
    fun submitCurrentAnswer() {
        val state = _uiState.value
        val question = state.currentQuestion ?: return
        if (state.isCurrentSubmitted) return

        val userAnswer = when (question.type) {
            QuizQuestionType.MULTIPLE_CHOICE -> state.selectedOption
            QuizQuestionType.SHORT_ANSWER,
            QuizQuestionType.FILL_BLANK -> state.textAnswer
        }

        if (userAnswer.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng chọn hoặc nhập đáp án trước khi kiểm tra.") }
            return
        }

        val isCorrect = QuizAnswerEvaluator.isCorrect(question, userAnswer)
        _uiState.update {
            it.copy(
                isCurrentSubmitted = true,
                isCurrentCorrect = isCorrect,
                correctCount = if (isCorrect) it.correctCount + 1 else it.correctCount,
                errorMessage = null
            )
        }
    }

    /**
     * Chuyển sang câu tiếp theo hoặc kết thúc bài và lưu điểm vào Room.
     */
    fun nextQuestion() {
        val state = _uiState.value
        val nextIdx = state.currentIndex + 1
        if (nextIdx < state.questions.size) {
            _uiState.update {
                it.copy(
                    currentIndex = nextIdx,
                    selectedOption = "",
                    textAnswer = "",
                    isCurrentSubmitted = false,
                    isCurrentCorrect = false,
                    errorMessage = null
                )
            }
        } else {
            // Hoàn thành bài tập: lưu kết quả vào Room
            val uid = _uid.value
            val subject = state.questions.firstOrNull()?.subject ?: "Tổng hợp"
            viewModelScope.launch {
                if (uid.isNotBlank() && state.questions.isNotEmpty()) {
                    repository.saveQuizResult(
                        uid = uid,
                        subject = subject,
                        totalQuestions = state.questions.size,
                        correctAnswers = state.correctCount
                    )
                }
                _uiState.update { it.copy(isQuizFinished = true) }
            }
        }
    }

    /** Quay lại màn hình chính của tab Luyện tập. */
    fun resetToLobby() {
        _uiState.update {
            it.copy(
                questions = emptyList(),
                currentIndex = 0,
                selectedOption = "",
                textAnswer = "",
                isCurrentSubmitted = false,
                isQuizFinished = false,
                correctCount = 0,
                errorMessage = null
            )
        }
    }
}
