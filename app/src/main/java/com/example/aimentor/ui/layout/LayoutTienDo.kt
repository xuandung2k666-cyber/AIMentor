package com.example.aimentor.ui.layout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.aimentor.R
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.data.model.ProfileLoadState
import com.example.aimentor.databinding.LayoutTienDoBinding
import com.example.aimentor.viewmodel.AuthViewModel
import com.example.aimentor.viewmodel.OnboardingViewModel
import com.example.aimentor.viewmodel.ProgressViewModel
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.launch

/**
 * File: LayoutTienDo.kt
 * Giao diện XML: `res/layout/layout_tien_do.xml`
 * Màn hình tab "Tiến độ" hiển thị XP, chỉ số học tập, biểu đồ môn học, nhận xét AI, huy hiệu và BXH.
 */
class LayoutTienDoFragment : Fragment() {

    private var _binding: LayoutTienDoBinding? = null
    private val binding get() = _binding!!
    private lateinit var progressViewModel: ProgressViewModel
    private lateinit var authViewModel: AuthViewModel
    private lateinit var onboardingViewModel: OnboardingViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutTienDoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        progressViewModel = ViewModelProvider(requireActivity())[ProgressViewModel::class.java]
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]
        onboardingViewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]

        fun reload() {
            val uid = (authViewModel.authState.value as? AuthState.Authenticated)?.user?.uid ?: return
            val profile = (onboardingViewModel.profileState.value as? ProfileLoadState.Completed)?.profile ?: return
            progressViewModel.loadStats(uid, profile)
        }

        reload()
        binding.btnRefreshProgress.setOnClickListener { reload() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                progressViewModel.uiState.collect { uiState ->
                    binding.layoutProgressLoading.visibility =
                        if (uiState.isLoading) View.VISIBLE else View.GONE
                    binding.scrollProgressContent.visibility =
                        if (uiState.isLoading) View.GONE else View.VISIBLE

                    if (uiState.isLoading) return@collect

                    val stats = uiState.stats
                    val gamification = uiState.gamification

                    binding.tvAvatarEmoji.text = gamification.selectedAvatar.emoji
                    binding.tvNickname.text = gamification.nickname
                    binding.tvLevelXp.text = getString(
                        R.string.gamification_level_xp,
                        gamification.level,
                        gamification.totalXp
                    )
                    binding.progressXpLevel.max = gamification.xpForNextLevel.coerceAtLeast(1)
                    binding.progressXpLevel.progress = gamification.xpInCurrentLevel
                    binding.tvNextLevelProgress.text = getString(
                        R.string.gamification_next_level_progress,
                        gamification.xpInCurrentLevel,
                        gamification.xpForNextLevel
                    )

                    binding.tvStatTotalQuestions.text = stats.totalQuestions.toString()
                    binding.tvStatTopSubject.text =
                        stats.topSubject ?: getString(R.string.progress_no_data)
                    binding.tvStatQuizAccuracy.text = if (stats.quizCount == 0) {
                        getString(R.string.progress_no_data)
                    } else {
                        "${stats.quizAccuracyPercent}%"
                    }
                    binding.tvStatReviewTime.text = formatDuration(stats.totalReviewSeconds)

                    binding.layoutSubjectChart.removeAllViews()
                    if (stats.subjectBreakdown.isEmpty()) {
                        binding.tvChartEmpty.visibility = View.VISIBLE
                    } else {
                        binding.tvChartEmpty.visibility = View.GONE
                        val maxCount = (stats.subjectBreakdown.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                        stats.subjectBreakdown.take(6).forEach { entry ->
                            val rowHeader = LinearLayout(requireContext()).apply {
                                orientation = LinearLayout.HORIZONTAL
                                setPadding(0, 12, 0, 4)
                            }
                            val nameTv = TextView(requireContext()).apply {
                                layoutParams = LinearLayout.LayoutParams(
                                    0,
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    1f
                                )
                                text = entry.subject ?: "Khác"
                                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                            }
                            val countTv = TextView(requireContext()).apply {
                                text = "${entry.count} câu"
                                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium)
                            }
                            rowHeader.addView(nameTv)
                            rowHeader.addView(countTv)

                            val bar = LinearProgressIndicator(requireContext()).apply {
                                max = maxCount
                                progress = entry.count
                                trackThickness = 24
                                trackCornerRadius = 12
                            }
                            binding.layoutSubjectChart.addView(rowHeader)
                            binding.layoutSubjectChart.addView(bar)
                        }
                    }

                    binding.tvAiInsight.text = stats.aiInsight

                    binding.layoutBadgesList.removeAllViews()
                    if (gamification.unlockedBadges.isEmpty()) {
                        binding.layoutBadgesList.addView(TextView(requireContext()).apply {
                            text = getString(R.string.gamification_badges_empty)
                            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                        })
                    } else {
                        gamification.unlockedBadges.forEach { badge ->
                            binding.layoutBadgesList.addView(TextView(requireContext()).apply {
                                text = "🏅 ${badge.title} — ${badge.description}"
                                setPadding(0, 6, 0, 6)
                                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                            })
                        }
                    }

                    binding.layoutLeaderboardList.removeAllViews()
                    uiState.leaderboard.forEachIndexed { idx, entry ->
                        val row = LinearLayout(requireContext()).apply {
                            orientation = LinearLayout.HORIZONTAL
                            setPadding(0, 8, 0, 8)
                        }
                        val leftTv = TextView(requireContext()).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                1f
                            )
                            text = "#${idx + 1} ${entry.avatarEmoji} ${entry.nickname}"
                            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                        }
                        val rightTv = TextView(requireContext()).apply {
                            text = "Lv.${entry.level} • ${entry.totalXp} XP"
                            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge)
                        }
                        row.addView(leftTv)
                        row.addView(rightTv)
                        binding.layoutLeaderboardList.addView(row)
                    }
                }
            }
        }
    }

    private fun formatDuration(totalSeconds: Long): String {
        if (totalSeconds < 60L) return "${totalSeconds}s"
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "${minutes}p ${seconds}s"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
