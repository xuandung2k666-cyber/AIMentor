package com.example.aimentor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aimentor.R
import com.example.aimentor.data.model.EducationLevel
import com.example.aimentor.data.model.ExplanationStyle
import com.example.aimentor.data.model.ProfileLoadState
import com.example.aimentor.data.model.StudySubject
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.repository.HybridUserProfileRepository
import com.example.aimentor.repository.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * File: OnboardingViewModel.kt
 * Tầng: ViewModel — quản lý luồng thiết lập lần đầu (chọn cấp học, môn học, kiểu giải thích)
 * và chỉnh sửa lại hồ sơ học tập trong màn hình Cài đặt.
 * Liên quan tới: `UserProfileModels.kt`, `UserProfileRepository.kt`, `OnboardingScreen.kt`,
 * `SettingsScreen.kt`, `MainActivity.kt`.
 */

/**
 * Trạng thái form lựa chọn hồ sơ học tập trên UI.
 *
 * @property educationLevel Cấp học đang chọn.
 * @property selectedSubjects Tập hợp các môn học đang được tick chọn.
 * @property explanationStyle Kiểu giải thích đang chọn.
 * @property errorMessage Lỗi hiển thị nếu người dùng bỏ trống môn học.
 * @property isSaving Cờ đang lưu lên Firestore/máy.
 */
data class OnboardingUiState(
    val educationLevel: EducationLevel = EducationLevel.HIGH_SCHOOL,
    val selectedSubjects: Set<StudySubject> = setOf(StudySubject.MATH),
    val explanationStyle: ExplanationStyle = ExplanationStyle.STEP_BY_STEP,
    val errorMessage: String? = null,
    val isSaving: Boolean = false
)

/**
 * ViewModel xử lý đọc, lưu và cập nhật hồ sơ học tập theo từng người dùng.
 */
class OnboardingViewModel(application: Application) : AndroidViewModel(application) {

    private val profileRepository: UserProfileRepository = HybridUserProfileRepository(application)

    /** Trạng thái cho biết user hiện tại đã hoàn tất thiết lập lần đầu hay chưa. */
    val profileState: StateFlow<ProfileLoadState> = profileRepository.profileState

    private val _uiState = MutableStateFlow(OnboardingUiState())
    /** Trạng thái các nút chip người dùng đang chọn trên màn hình thiết lập. */
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    /**
     * Tải hồ sơ học tập mỗi khi có user mới đăng nhập.
     *
     * @param uid Mã định danh của user hiện tại.
     */
    fun loadForUser(uid: String) {
        viewModelScope.launch {
            profileRepository.loadProfile(uid)
            val completed = profileState.value as? ProfileLoadState.Completed
            if (completed != null) {
                syncFormFromProfile(completed.profile)
            } else {
                _uiState.value = OnboardingUiState()
            }
        }
    }

    /** Nạp dữ liệu hồ sơ hiện tại vào form trước khi người dùng sửa trong Cài đặt. */
    fun syncFormFromProfile(profile: UserStudyProfile) {
        _uiState.value = OnboardingUiState(
            educationLevel = profile.educationLevel,
            selectedSubjects = profile.subjects.toSet(),
            explanationStyle = profile.explanationStyle
        )
    }

    /** Chọn cấp học (chọn 1). */
    fun onSelectEducationLevel(level: EducationLevel) {
        _uiState.update { it.copy(educationLevel = level, errorMessage = null) }
    }

    /** Bật hoặc tắt một môn học trong danh sách chọn nhiều. */
    fun onToggleSubject(subject: StudySubject) {
        _uiState.update { state ->
            val updated = state.selectedSubjects.toMutableSet()
            if (updated.contains(subject)) {
                updated.remove(subject)
            } else {
                updated.add(subject)
            }
            state.copy(selectedSubjects = updated, errorMessage = null)
        }
    }

    /** Chọn kiểu giải thích (chọn 1). */
    fun onSelectExplanationStyle(style: ExplanationStyle) {
        _uiState.update { it.copy(explanationStyle = style, errorMessage = null) }
    }

    /**
     * Kiểm tra đã chọn ít nhất 1 môn học rồi lưu hồ sơ theo `uid` vào máy và Firestore.
     *
     * @param uid Mã người dùng hiện tại.
     * @param onSaved Callback gọi sau khi lưu xong (ví dụ để đóng hộp thoại sửa trong Cài đặt).
     */
    fun onSaveProfile(uid: String, onSaved: () -> Unit = {}) {
        val current = _uiState.value
        if (current.selectedSubjects.isEmpty()) {
            _uiState.update {
                it.copy(
                    errorMessage = getApplication<Application>()
                        .getString(R.string.onboarding_subject_required)
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val profile = UserStudyProfile(
                uid = uid,
                educationLevel = current.educationLevel,
                subjects = current.selectedSubjects.toList(),
                explanationStyle = current.explanationStyle,
                onboardingCompleted = true
            )
            profileRepository.saveProfile(profile)
            _uiState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }

    /** Đặt lại state khi người dùng đăng xuất. */
    fun resetOnSignOut() {
        profileRepository.resetSession()
        _uiState.value = OnboardingUiState()
    }
}
