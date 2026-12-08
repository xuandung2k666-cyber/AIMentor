package com.example.aimentor.ui.layout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aimentor.R
import com.example.aimentor.data.local.ReviewTimeTracker
import com.example.aimentor.data.local.db.QaEntity
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.databinding.ItemCauHoiThuVienBinding
import com.example.aimentor.databinding.LayoutThuVienBinding
import com.example.aimentor.viewmodel.AuthViewModel
import com.example.aimentor.viewmodel.LibraryViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * File: LayoutThuVien.kt
 * Giao diện XML: `res/layout/layout_thu_vien.xml` và `res/layout/item_cau_hoi_thu_vien.xml`
 * Màn hình tab "Thư viện" hiển thị lịch sử câu hỏi, tìm kiếm, lọc và bookmark.
 */
class LayoutThuVienFragment : Fragment() {

    private var _binding: LayoutThuVienBinding? = null
    private val binding get() = _binding!!
    private lateinit var libraryViewModel: LibraryViewModel
    private lateinit var authViewModel: AuthViewModel
    private lateinit var adapter: LibraryAdapter
    private var isUpdatingFromState = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutThuVienBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        libraryViewModel = ViewModelProvider(requireActivity())[LibraryViewModel::class.java]
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]

        val uid = (authViewModel.authState.value as? AuthState.Authenticated)?.user?.uid
        if (uid != null) {
            libraryViewModel.setUid(uid)
        }

        adapter = LibraryAdapter(
            onItemClick = { item -> showDetailDialog(item, uid.orEmpty()) },
            onBookmarkToggle = { item -> libraryViewModel.toggleBookmark(item) }
        )
        binding.rvLibrary.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLibrary.adapter = adapter

        binding.edtSearchLibrary.doAfterTextChanged {
            if (!isUpdatingFromState) {
                libraryViewModel.onSearchQueryChange(it?.toString().orEmpty())
            }
        }
        binding.btnClearLibraryFilters.setOnClickListener {
            libraryViewModel.clearFilters()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                libraryViewModel.uiState.collect { uiState ->
                    isUpdatingFromState = true
                    try {
                        if (uiState.suggestedSubject != null) {
                            binding.cardSuggestedSubject.visibility = View.VISIBLE
                            binding.tvSuggestedSubject.text = getString(
                                R.string.library_suggested_format,
                                uiState.suggestedSubject
                            )
                            binding.btnFilterSuggested.setOnClickListener {
                                libraryViewModel.onSubjectFilterChange(uiState.suggestedSubject)
                            }
                        } else {
                            binding.cardSuggestedSubject.visibility = View.GONE
                        }

                        if (binding.edtSearchLibrary.text?.toString() != uiState.searchQuery) {
                            binding.edtSearchLibrary.setText(uiState.searchQuery)
                        }

                        binding.chipGroupLibraryFilters.removeAllViews()
                        val bookmarkChip = Chip(requireContext()).apply {
                            text = getString(R.string.library_bookmarked_filter)
                            isCheckable = true
                            isChecked = uiState.showBookmarkedOnly
                            setChipIconResource(
                                if (uiState.showBookmarkedOnly) R.drawable.ic_bookmark_filled
                                else R.drawable.ic_bookmark_border
                            )
                            setOnClickListener { libraryViewModel.onBookmarkFilterToggle() }
                        }
                        binding.chipGroupLibraryFilters.addView(bookmarkChip)

                        uiState.availableSubjects.forEach { subject ->
                            val chip = Chip(requireContext()).apply {
                                text = subject
                                isCheckable = true
                                isChecked = uiState.selectedSubject == subject
                                setOnClickListener {
                                    libraryViewModel.onSubjectFilterChange(
                                        if (uiState.selectedSubject == subject) null else subject
                                    )
                                }
                            }
                            binding.chipGroupLibraryFilters.addView(chip)
                        }

                        binding.layoutLibraryLoading.visibility =
                            if (uiState.isLoading) View.VISIBLE else View.GONE
                        binding.layoutLibraryEmpty.visibility =
                            if (!uiState.isLoading && uiState.allItems.isEmpty()) View.VISIBLE else View.GONE
                        binding.layoutLibraryNoResults.visibility =
                            if (!uiState.isLoading && uiState.allItems.isNotEmpty() && uiState.filteredItems.isEmpty()) {
                                View.VISIBLE
                            } else {
                                View.GONE
                            }

                        val showList = !uiState.isLoading && uiState.filteredItems.isNotEmpty()
                        binding.rvLibrary.visibility = if (showList) View.VISIBLE else View.GONE
                        binding.tvLibraryCount.visibility = if (showList) View.VISIBLE else View.GONE
                        if (showList) {
                            binding.tvLibraryCount.text =
                                getString(R.string.library_count_format, uiState.filteredItems.size)
                            adapter.submitList(uiState.filteredItems)
                        }
                    } finally {
                        isUpdatingFromState = false
                    }
                }
            }
        }
    }

    private fun showDetailDialog(item: QaEntity, uid: String) {
        val openedAtMs = System.currentTimeMillis()
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 16)
        }
        val badges = listOfNotNull(item.subject, item.difficulty).joinToString(" • ")
        if (badges.isNotEmpty()) {
            container.addView(TextView(requireContext()).apply {
                text = badges
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge)
            })
        }
        val scroll = ScrollView(requireContext())
        val bodyTv = TextView(requireContext()).apply {
            text = item.answerBody
            setPadding(0, 16, 0, 0)
            setTextIsSelectable(true)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
        }
        scroll.addView(bodyTv)
        container.addView(scroll)

        val bookmarkLabel = if (item.isBookmarked) "Bỏ lưu" else "Lưu lại"
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.questionText)
            .setView(container)
            .setPositiveButton(R.string.close, null)
            .setNeutralButton(bookmarkLabel) { _, _ ->
                libraryViewModel.toggleBookmark(item)
            }
            .setOnDismissListener {
                val elapsedSec = (System.currentTimeMillis() - openedAtMs) / 1000L
                ReviewTimeTracker.addReviewSeconds(requireContext(), item.uid, elapsedSec)
                if (elapsedSec >= 3L && uid.isNotEmpty()) {
                    libraryViewModel.awardReviewXp(uid)
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

private class LibraryAdapter(
    private val onItemClick: (QaEntity) -> Unit,
    private val onBookmarkToggle: (QaEntity) -> Unit
) : ListAdapter<QaEntity, LibraryAdapter.QaViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QaViewHolder {
        val binding = ItemCauHoiThuVienBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return QaViewHolder(binding)
    }

    override fun onBindViewHolder(holder: QaViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class QaViewHolder(
        private val binding: ItemCauHoiThuVienBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entity: QaEntity) {
            binding.imgHasImage.visibility = if (entity.hasImage) View.VISIBLE else View.GONE
            binding.tvQuestionText.text = entity.questionText

            if (entity.subject != null) {
                binding.tvSubjectBadge.visibility = View.VISIBLE
                binding.tvSubjectBadge.text = entity.subject
            } else {
                binding.tvSubjectBadge.visibility = View.GONE
            }

            binding.tvOfflineBadge.visibility =
                if (entity.isOfflinePending) View.VISIBLE else View.GONE
            binding.tvCreatedAt.text = formatTime(entity.createdAt)

            binding.btnBookmarkItem.setImageResource(
                if (entity.isBookmarked) R.drawable.ic_bookmark_filled
                else R.drawable.ic_bookmark_border
            )
            binding.btnBookmarkItem.setOnClickListener { onBookmarkToggle(entity) }
            binding.root.setOnClickListener { onItemClick(entity) }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<QaEntity>() {
            override fun areItemsTheSame(oldItem: QaEntity, newItem: QaEntity) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: QaEntity, newItem: QaEntity) = oldItem == newItem
        }

        private fun formatTime(timeMs: Long): String {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            return sdf.format(Date(timeMs))
        }
    }
}
