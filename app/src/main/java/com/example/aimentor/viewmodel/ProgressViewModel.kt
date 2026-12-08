/**
 * ProgressViewModel.kt — Tầng ViewModel
 *
 * Mục đích: Quản lý trạng thái tải và hiển thị số liệu tiến độ học tập
 * cho Tab Tiến độ (tổng câu hỏi, môn hỏi nhiều nhất, tỷ lệ quiz, thời gian xem lại,
 * biểu đồ theo môn và nhận xét của AI).
 *
 * Liên quan tới: `ProgressRepository.kt`, `ProgressModels.kt`, `ProgressScreen.kt`.
 */
package com.example.aimentor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aimentor.data.model.GamificationSummary
import com.example.aimentor.data.model.LeaderboardEntry
import com.example.aimentor.data.model.ProgressStats
import com.example.aimentor.data.model.UserStudyProfile
import com.example.aimentor.repository.GamificationRepository
import com.example.aimentor.repository.ProgressRepository
import com.example.aimentor.repository.RoomGamificationRepository
import com.example.aimentor.repository.RoomProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State của màn hình Tiến độ (bao gồm thống kê học tập, XP/Huy hiệu và Bảng xếp hạng).
 */
data class ProgressUiState(
    val isLoading: Boolean = true,
    val stats: ProgressStats = ProgressStats(),
    val gamification: GamificationSummary = GamificationSummary(),
    val leaderboard: List<LeaderboardEntry> = emptyList()
)

/**
 * ViewModel cho Tab Tiến độ.
 */
class ProgressViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProgressRepository = RoomProgressRepository(application)
    private val gamificationRepository: GamificationRepository = RoomGamificationRepository(application)

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    /**
     * Tải lại toàn bộ số liệu tiến độ, nhận xét AI, XP/huy hiệu và bảng xếp hạng cho user.
     */
    fun loadStats(uid: String, profile: UserStudyProfile) {
        if (uid.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val loadedStats = repository.loadProgressStats(uid, profile)
            val summary = gamificationRepository.getSummary(uid)
            val leaderboard = gamificationRepository.getGlobalLeaderboard(uid)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    stats = loadedStats,
                    gamification = summary,
                    leaderboard = leaderboard
                )
            }
        }
    }
}
