/**
 * LibraryViewModel.kt — Tầng ViewModel
 *
 * Mục đích: Quản lý state của Tab Thư viện — hiển thị, tìm kiếm, lọc, bookmark
 * các câu hỏi đã lưu trong Room.
 *
 * Thuật ngữ ViewModel:
 * ViewModel là lớp giữ state của UI và tồn tại qua configuration changes
 * (xoay màn hình). Khi Activity/Fragment bị tái tạo, ViewModel vẫn còn.
 *
 * Thuật ngữ StateFlow:
 * StateFlow là luồng dữ liệu (stream) có thể lắng nghe liên tục.
 * UI collect StateFlow → tự động cập nhật khi data thay đổi.
 * Khác với LiveData: StateFlow tương thích hoàn toàn với coroutines và Compose.
 *
 * Lý do dùng combine():
 * combine() kết hợp nhiều Flow thành 1 Flow — khi bất kỳ Flow nào emit giá trị mới,
 * hàm transform chạy lại với các giá trị mới nhất từ tất cả Flow.
 * Ở đây: list Q&A + search query + subject filter → danh sách đã lọc.
 *
 * Liên quan:
 * - Phụ thuộc: QaRepository.kt, AppDatabase.kt
 * - Được dùng bởi: LibraryScreen.kt
 */
package com.example.aimentor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aimentor.data.local.db.QaEntity
import com.example.aimentor.data.model.XpCalculator
import com.example.aimentor.repository.GamificationRepository
import com.example.aimentor.repository.QaRepository
import com.example.aimentor.repository.RoomGamificationRepository
import com.example.aimentor.repository.RoomQaRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * State của màn hình Thư viện.
 *
 * @param isLoading true khi đang tải lần đầu
 * @param allItems toàn bộ danh sách Q&A (chưa lọc)
 * @param filteredItems danh sách sau khi áp dụng search + filter
 * @param searchQuery từ khóa tìm kiếm hiện tại
 * @param selectedSubject môn học đang lọc (null = tất cả)
 * @param showBookmarkedOnly true = chỉ hiển thị câu đã bookmark
 * @param suggestedSubject môn học gợi ý ôn lại (môn hỏi nhiều nhất)
 */
data class LibraryUiState(
    val isLoading: Boolean = true,
    val allItems: List<QaEntity> = emptyList(),
    val filteredItems: List<QaEntity> = emptyList(),
    val searchQuery: String = "",
    val selectedSubject: String? = null,
    val showBookmarkedOnly: Boolean = false,
    val suggestedSubject: String? = null,
    val availableSubjects: List<String> = emptyList()
)

/**
 * ViewModel cho Tab Thư viện.
 * Dùng AndroidViewModel (không phải ViewModel thuần) để có ApplicationContext
 * phục vụ khởi tạo Repository.
 *
 * Lý do KHÔNG inject Repository qua constructor:
 * Để đơn giản hoá cho sinh viên — dùng ViewModelProvider.Factory sẽ phức tạp hơn.
 * Trong production nên dùng Hilt DI.
 */
class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: QaRepository = RoomQaRepository(application)
    private val gamificationRepository: GamificationRepository = RoomGamificationRepository(application)

    /** State có thể sửa (private) — UI chỉ thấy bản read-only qua uiState */
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    /** Flow lưu uid hiện tại — khi uid thay đổi, tự load lại dữ liệu */
    private val _uid = MutableStateFlow("")
    private val _searchQuery = MutableStateFlow("")
    private val _selectedSubject = MutableStateFlow<String?>(null)
    private val _showBookmarkedOnly = MutableStateFlow(false)

    /**
     * Khởi tạo luồng quan sát dữ liệu.
     *
     * flatMapLatest: khi _uid thay đổi → hủy Flow cũ, bắt đầu Flow mới.
     * Ví dụ: đăng xuất rồi đăng nhập → tải dữ liệu user mới.
     *
     * stateIn(viewModelScope): chuyển Flow lạnh (cold) thành StateFlow nóng (hot)
     * — luôn chạy khi ViewModel còn sống.
     */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val _allItems: StateFlow<List<QaEntity>> = _uid
        .filter { it.isNotBlank() } // bỏ qua uid rỗng (chưa đăng nhập)
        .flatMapLatest { uid ->
            repository.getAllByUid(uid) // Flow tự cập nhật khi DB thay đổi
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Lắng nghe thay đổi trong allItems, searchQuery, selectedSubject, showBookmarkedOnly
        // → tự động lọc lại danh sách
        viewModelScope.launch {
            combine(
                _allItems,
                _searchQuery,
                _selectedSubject,
                _showBookmarkedOnly
            ) { items, query, subject, bookmarkedOnly ->
                // Áp dụng bộ lọc theo thứ tự
                var filtered = items

                // Lọc bookmark
                if (bookmarkedOnly) {
                    filtered = filtered.filter { it.isBookmarked }
                }

                // Lọc theo môn học
                if (subject != null) {
                    filtered = filtered.filter { it.subject == subject }
                }

                // Lọc theo từ khóa tìm kiếm (không phân biệt hoa/thường)
                if (query.isNotBlank()) {
                    val lowerQuery = query.lowercase()
                    filtered = filtered.filter {
                        it.questionText.lowercase().contains(lowerQuery) ||
                        it.answerBody.lowercase().contains(lowerQuery)
                    }
                }

                filtered
            }.collect { filtered ->
                // Lấy danh sách môn học có sẵn từ toàn bộ items
                val subjects = _allItems.value
                    .mapNotNull { it.subject }
                    .distinct()
                    .sorted()

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        allItems = _allItems.value,
                        filteredItems = filtered,
                        searchQuery = _searchQuery.value,
                        selectedSubject = _selectedSubject.value,
                        showBookmarkedOnly = _showBookmarkedOnly.value,
                        availableSubjects = subjects
                    )
                }
            }
        }

        // Tải gợi ý môn học (độc lập với luồng lọc)
        viewModelScope.launch {
            _uid.filter { it.isNotBlank() }.collect { uid ->
                val suggested = repository.getMostFrequentSubject(uid)
                _uiState.update { it.copy(suggestedSubject = suggested) }
            }
        }
    }

    /**
     * Thiết lập uid người dùng — gọi từ màn hình khi biết user đã đăng nhập.
     * Khi uid thay đổi, luồng dữ liệu tự tải lại từ Room.
     *
     * @param uid ID người dùng từ Firebase Auth hoặc local fallback
     */
    fun setUid(uid: String) {
        if (_uid.value != uid) {
            _uid.value = uid
        }
    }

    /**
     * Cập nhật từ khóa tìm kiếm.
     * UI gọi hàm này mỗi khi người dùng gõ thêm ký tự.
     *
     * @param query từ khóa (có thể rỗng để xóa filter)
     */
    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    /**
     * Chọn môn học để lọc.
     * @param subject tên môn (null = tất cả môn)
     */
    fun onSubjectFilterChange(subject: String?) {
        _selectedSubject.value = subject
    }

    /**
     * Bật/tắt chế độ chỉ hiển thị bookmark.
     */
    fun onBookmarkFilterToggle() {
        _showBookmarkedOnly.value = !_showBookmarkedOnly.value
    }

    /**
     * Toggle bookmark cho 1 câu hỏi.
     * Tối ưu: cập nhật DB ngay, không cần đợi UI reload.
     *
     * @param entity Q&A entity cần đổi bookmark
     */
    fun toggleBookmark(entity: QaEntity) {
        viewModelScope.launch {
            repository.updateBookmark(entity.id, !entity.isBookmarked)
            // Flow từ Room tự emit lại → UI tự cập nhật
        }
    }

    /** Xóa toàn bộ filter để xem tất cả */
    fun clearFilters() {
        _searchQuery.value = ""
        _selectedSubject.value = null
        _showBookmarkedOnly.value = false
    }

    /** Cộng XP khi học sinh xem lại đáp án trong Thư viện đủ lâu (>= 3 giây). */
    fun awardReviewXp(uid: String) {
        viewModelScope.launch {
            gamificationRepository.awardXp(uid, "review", XpCalculator.XP_REVIEW_ANSWER)
        }
    }
}
