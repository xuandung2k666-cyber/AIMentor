package com.example.aimentor.ui.layout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import androidx.core.content.ContextCompat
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
import com.example.aimentor.data.local.db.QuizResultEntity
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.data.model.ProfileLoadState
import com.example.aimentor.data.model.QuizAnswerEvaluator
import com.example.aimentor.data.model.QuizQuestionType
import com.example.aimentor.databinding.ItemLichSuLuyenTapBinding
import com.example.aimentor.databinding.LayoutLuyenTapBinding
import com.example.aimentor.viewmodel.AuthViewModel
import com.example.aimentor.viewmodel.OnboardingViewModel
import com.example.aimentor.viewmodel.PracticeViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * File: LayoutLuyenTap.kt
 * Giao diện XML: `res/layout/layout_luyen_tap.xml` và `res/layout/item_lich_su_luyen_tap.xml`
 * Màn hình tab "Luyện tập" (Quiz trắc nghiệm, trả lời ngắn, điền chỗ trống và lịch sử).
 */
class LayoutLuyenTapFragment : Fragment() {

    private var _binding: LayoutLuyenTapBinding? = null
    private val binding get() = _binding!!
    private lateinit var practiceViewModel: PracticeViewModel
    private lateinit var authViewModel: AuthViewModel
    private lateinit var onboardingViewModel: OnboardingViewModel
    private lateinit var historyAdapter: PracticeHistoryAdapter
    private var isUpdatingFromState = false
    private var lastRenderedQuestionKey: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutLuyenTapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        practiceViewModel = ViewModelProvider(requireActivity())[PracticeViewModel::class.java]
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]
        onboardingViewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]

        val uid = (authViewModel.authState.value as? AuthState.Authenticated)?.user?.uid
        if (uid != null) {
            practiceViewModel.setUid(uid)
        }

        historyAdapter = PracticeHistoryAdapter()
        binding.rvPracticeHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPracticeHistory.adapter = historyAdapter

        val startQuizClick = View.OnClickListener {
            val profile = (onboardingViewModel.profileState.value as? ProfileLoadState.Completed)?.profile
                ?: return@OnClickListener
            practiceViewModel.startNewQuiz(profile)
        }
        binding.btnStartQuiz.setOnClickListener(startQuizClick)
        binding.btnRetryQuiz.setOnClickListener(startQuizClick)
        binding.btnBackToLobby.setOnClickListener { practiceViewModel.resetToLobby() }

        binding.edtQuizTextAnswer.doAfterTextChanged {
            if (!isUpdatingFromState) {
                practiceViewModel.onTextAnswerChanged(it?.toString().orEmpty())
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                practiceViewModel.uiState.collect { uiState ->
                    isUpdatingFromState = true
                    try {
                        binding.layoutPracticeLoading.visibility =
                            if (uiState.isLoading) View.VISIBLE else View.GONE
                        binding.layoutPracticeSummary.visibility =
                            if (!uiState.isLoading && uiState.isQuizFinished) View.VISIBLE else View.GONE
                        binding.layoutPracticeActive.visibility =
                            if (!uiState.isLoading && !uiState.isQuizFinished && uiState.currentQuestion != null) {
                                View.VISIBLE
                            } else {
                                View.GONE
                            }
                        binding.layoutPracticeLobby.visibility =
                            if (!uiState.isLoading && !uiState.isQuizFinished && uiState.currentQuestion == null) {
                                View.VISIBLE
                            } else {
                                View.GONE
                            }

                        when {
                            uiState.isLoading -> Unit

                            uiState.isQuizFinished -> {
                                val percent = QuizAnswerEvaluator.calculateScorePercent(
                                    uiState.correctCount,
                                    uiState.questions.size
                                )
                                binding.tvSummaryScore.text = getString(
                                    R.string.practice_summary_score,
                                    uiState.correctCount,
                                    uiState.questions.size,
                                    percent
                                )
                            }

                            uiState.currentQuestion != null -> {
                                val q = uiState.currentQuestion!!
                                val total = uiState.questions.size.coerceAtLeast(1)
                                binding.tvQuestionProgress.text = getString(
                                    R.string.practice_question_progress,
                                    uiState.currentIndex + 1,
                                    total
                                )
                                binding.chipQuestionType.text = getString(
                                    when (q.type) {
                                        QuizQuestionType.MULTIPLE_CHOICE -> R.string.quiz_type_multiple_choice
                                        QuizQuestionType.SHORT_ANSWER -> R.string.quiz_type_short_answer
                                        QuizQuestionType.FILL_BLANK -> R.string.quiz_type_fill_blank
                                    }
                                )
                                binding.progressQuiz.max = total
                                binding.progressQuiz.progress = uiState.currentIndex + 1
                                binding.tvQuizQuestionText.text = q.questionText

                                val questionKey = "${uiState.currentIndex}:${q.questionText}"
                                if (q.type == QuizQuestionType.MULTIPLE_CHOICE) {
                                    binding.radioGroupOptions.visibility = View.VISIBLE
                                    binding.tilQuizTextAnswer.visibility = View.GONE
                                    if (lastRenderedQuestionKey != questionKey) {
                                        binding.radioGroupOptions.removeAllViews()
                                        q.options.forEach { option ->
                                            val rb = RadioButton(requireContext()).apply {
                                                id = View.generateViewId()
                                                text = option
                                                setPadding(8, 16, 8, 16)
                                                setOnClickListener {
                                                    if (!uiState.isCurrentSubmitted) {
                                                        practiceViewModel.onOptionSelected(option)
                                                    }
                                                }
                                            }
                                            binding.radioGroupOptions.addView(rb)
                                        }
                                        lastRenderedQuestionKey = questionKey
                                    }
                                    for (i in 0 until binding.radioGroupOptions.childCount) {
                                        val rb = binding.radioGroupOptions.getChildAt(i) as? RadioButton ?: continue
                                        rb.isEnabled = !uiState.isCurrentSubmitted
                                        rb.isChecked = rb.text.toString() == uiState.selectedOption
                                    }
                                } else {
                                    binding.radioGroupOptions.visibility = View.GONE
                                    binding.tilQuizTextAnswer.visibility = View.VISIBLE
                                    binding.edtQuizTextAnswer.isEnabled = !uiState.isCurrentSubmitted
                                    if (binding.edtQuizTextAnswer.text?.toString() != uiState.textAnswer) {
                                        binding.edtQuizTextAnswer.setText(uiState.textAnswer)
                                    }
                                    lastRenderedQuestionKey = questionKey
                                }

                                if (!uiState.errorMessage.isNullOrBlank()) {
                                    binding.tvQuizError.visibility = View.VISIBLE
                                    binding.tvQuizError.text = uiState.errorMessage
                                } else {
                                    binding.tvQuizError.visibility = View.GONE
                                }

                                if (uiState.isCurrentSubmitted) {
                                    binding.cardQuizFeedback.visibility = View.VISIBLE
                                    binding.imgFeedbackIcon.setImageResource(
                                        if (uiState.isCurrentCorrect) R.drawable.ic_check_circle
                                        else R.drawable.ic_error
                                    )
                                    binding.cardQuizFeedback.setCardBackgroundColor(
                                        ContextCompat.getColor(
                                            requireContext(),
                                            if (uiState.isCurrentCorrect) R.color.indigo_secondary_container
                                            else R.color.error_container
                                        )
                                    )
                                    binding.tvFeedbackTitle.text = if (uiState.isCurrentCorrect) {
                                        getString(R.string.practice_feedback_correct)
                                    } else {
                                        getString(R.string.practice_feedback_wrong, q.correctAnswer)
                                    }
                                    if (q.explanation.isNotBlank()) {
                                        binding.tvFeedbackExplanation.visibility = View.VISIBLE
                                        binding.tvFeedbackExplanation.text = q.explanation
                                    } else {
                                        binding.tvFeedbackExplanation.visibility = View.GONE
                                    }
                                    binding.btnSubmitOrNextQuiz.text = getString(
                                        if (uiState.currentIndex + 1 < total) {
                                            R.string.practice_next_button
                                        } else {
                                            R.string.practice_finish_button
                                        }
                                    )
                                    binding.btnSubmitOrNextQuiz.setOnClickListener {
                                        practiceViewModel.nextQuestion()
                                    }
                                } else {
                                    binding.cardQuizFeedback.visibility = View.GONE
                                    binding.btnSubmitOrNextQuiz.text = getString(R.string.practice_check_button)
                                    binding.btnSubmitOrNextQuiz.setOnClickListener {
                                        practiceViewModel.submitCurrentAnswer()
                                    }
                                }
                            }

                            else -> {
                                lastRenderedQuestionKey = null
                                if (!uiState.errorMessage.isNullOrBlank()) {
                                    binding.cardLobbyError.visibility = View.VISIBLE
                                    binding.tvLobbyError.text = uiState.errorMessage
                                } else {
                                    binding.cardLobbyError.visibility = View.GONE
                                }

                                if (uiState.historyResults.isEmpty()) {
                                    binding.tvHistoryEmpty.visibility = View.VISIBLE
                                    binding.rvPracticeHistory.visibility = View.GONE
                                } else {
                                    binding.tvHistoryEmpty.visibility = View.GONE
                                    binding.rvPracticeHistory.visibility = View.VISIBLE
                                    historyAdapter.submitList(uiState.historyResults)
                                }
                            }
                        }
                    } finally {
                        isUpdatingFromState = false
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

private class PracticeHistoryAdapter :
    ListAdapter<QuizResultEntity, PracticeHistoryAdapter.HistoryViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val binding = ItemLichSuLuyenTapBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HistoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class HistoryViewHolder(
        private val binding: ItemLichSuLuyenTapBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: QuizResultEntity) {
            binding.tvHistorySubject.text = item.subject
            binding.tvHistoryTime.text = formatQuizTime(item.completedAt)
            binding.tvHistoryScore.text = "${item.correctAnswers}/${item.totalQuestions} (${item.scorePercent}%)"
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<QuizResultEntity>() {
            override fun areItemsTheSame(oldItem: QuizResultEntity, newItem: QuizResultEntity) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: QuizResultEntity, newItem: QuizResultEntity) =
                oldItem == newItem
        }

        private fun formatQuizTime(timeMs: Long): String {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            return sdf.format(Date(timeMs))
        }
    }
}
