package com.example.aimentor.ui.layout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.aimentor.R
import com.example.aimentor.data.local.AppConfig
import com.example.aimentor.data.local.RateLimiter
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.model.AppThemeStyle
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.data.model.DarkModeOption
import com.example.aimentor.data.model.ProfileLoadState
import com.example.aimentor.data.model.StudyAvatar
import com.example.aimentor.data.model.XpCalculator
import com.example.aimentor.databinding.LayoutCaiDatBinding
import com.example.aimentor.databinding.LayoutFormHoSoHocTapBinding
import com.example.aimentor.repository.NotificationRepository
import com.example.aimentor.repository.RoomGamificationRepository
import com.example.aimentor.repository.StudyNotificationType
import com.example.aimentor.ui.navigation.KhungChinhFragment
import com.example.aimentor.viewmodel.AuthViewModel
import com.example.aimentor.viewmodel.MainViewModel
import com.example.aimentor.viewmodel.OnboardingViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * File: LayoutCaiDat.kt
 * Giao diện XML: `res/layout/layout_cai_dat.xml`
 * Màn hình Cài đặt: tài khoản, 2FA, hồ sơ học tập, giao diện Material 3, cache, gamification, thông báo, quyền riêng tư.
 */
class LayoutCaiDatFragment : Fragment() {

    private var _binding: LayoutCaiDatBinding? = null
    private val binding get() = _binding!!
    private lateinit var mainViewModel: MainViewModel
    private lateinit var authViewModel: AuthViewModel
    private lateinit var onboardingViewModel: OnboardingViewModel
    private var isUpdatingFromState = false
    private var userLevel = 1

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutCaiDatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mainViewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]
        onboardingViewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]

        val context = requireContext()
        val db = AppDatabase.getInstance(context)
        val gamificationRepo = RoomGamificationRepository(context)
        val notifRepo = NotificationRepository(context)
        val dateFormatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

        val currentUser = (authViewModel.authState.value as? AuthState.Authenticated)?.user
        val uid = currentUser?.uid.orEmpty()

        binding.edtNickname.setText(gamificationRepo.getNickname(uid))
        binding.btnSaveNickname.setOnClickListener {
            gamificationRepo.setNickname(uid, binding.edtNickname.text?.toString().orEmpty())
        }

        binding.switchTwoFactor.setOnCheckedChangeListener { _, isChecked ->
            if (!isUpdatingFromState) {
                authViewModel.onToggleTwoFactor(isChecked)
            }
        }
        binding.btnLogout.setOnClickListener { authViewModel.onSignOut() }

        binding.tvConfigGemini.text = getString(
            if (AppConfig.hasGeminiApiKey) R.string.config_gemini_ready else R.string.config_gemini_missing
        )
        binding.tvConfigFirebase.text = getString(
            if (AppConfig.hasGoogleServices) R.string.config_firebase_ready else R.string.config_firebase_missing
        )

        fun requestNotifPermissionIfNeeded() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        binding.switchNotifBookmark.isChecked = notifRepo.isEnabled(StudyNotificationType.BOOKMARK_REMINDER)
        binding.switchNotifMistake.isChecked = notifRepo.isEnabled(StudyNotificationType.REPEATED_MISTAKE)
        binding.switchNotifMotivation.isChecked = notifRepo.isEnabled(StudyNotificationType.MOTIVATION)
        binding.switchNotifSummary.isChecked = notifRepo.isEnabled(StudyNotificationType.DAILY_SUMMARY)

        binding.switchNotifBookmark.setOnCheckedChangeListener { _, enabled ->
            if (enabled) requestNotifPermissionIfNeeded()
            notifRepo.setEnabled(StudyNotificationType.BOOKMARK_REMINDER, enabled, uid)
        }
        binding.switchNotifMistake.setOnCheckedChangeListener { _, enabled ->
            if (enabled) requestNotifPermissionIfNeeded()
            notifRepo.setEnabled(StudyNotificationType.REPEATED_MISTAKE, enabled, uid)
        }
        binding.switchNotifMotivation.setOnCheckedChangeListener { _, enabled ->
            if (enabled) requestNotifPermissionIfNeeded()
            notifRepo.setEnabled(StudyNotificationType.MOTIVATION, enabled, uid)
        }
        binding.switchNotifSummary.setOnCheckedChangeListener { _, enabled ->
            if (enabled) requestNotifPermissionIfNeeded()
            notifRepo.setEnabled(StudyNotificationType.DAILY_SUMMARY, enabled, uid)
        }

        binding.btnEditProfile.setOnClickListener {
            val profile = (onboardingViewModel.profileState.value as? ProfileLoadState.Completed)?.profile
                ?: return@setOnClickListener
            onboardingViewModel.syncFormFromProfile(profile)
            showEditProfileDialog(uid)
        }

        binding.btnPrivacyPolicy.setOnClickListener {
            (parentFragment as? KhungChinhFragment)?.openPrivacyPolicy()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val since = System.currentTimeMillis() - 86_400_000L
            val cacheHits = db.cacheLogDao().countHits(since)
            val cacheMisses = db.cacheLogDao().countMisses(since)
            val totalLookups = cacheHits + cacheMisses
            val hitRatePercent = if (totalLookups == 0) 0 else (cacheHits * 100) / totalLookups
            val remainingToday = RateLimiter.remainingToday(context)
            userLevel = gamificationRepo.getSummary(uid).level

            if (_binding != null) {
                binding.tvCacheHits.text = getString(R.string.settings_cache_hits, cacheHits)
                binding.tvCacheMisses.text = getString(R.string.settings_cache_misses, cacheMisses)
                binding.tvCacheRate.text = getString(R.string.settings_cache_rate, hitRatePercent)
                binding.tvRateLimitRemaining.text = getString(
                    R.string.settings_rate_limit_remaining,
                    remainingToday,
                    RateLimiter.MAX_PER_DAY
                )
                binding.tvGamificationSectionTitle.text =
                    getString(R.string.settings_gamification_section, userLevel)
                renderAvatars(gamificationRepo, uid)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    authViewModel.authState,
                    onboardingViewModel.profileState,
                    mainViewModel.themeConfig,
                    db.accountDao().observeAllAccounts()
                ) { auth, profileState, themeConfig, savedAccounts ->
                    Quadruple(auth, profileState, themeConfig, savedAccounts)
                }.collect { (auth, profileState, themeConfig, savedAccounts) ->
                    isUpdatingFromState = true
                    try {
                        val user = (auth as? AuthState.Authenticated)?.user
                        if (user != null) {
                            binding.tvLoggedInAs.text =
                                getString(R.string.settings_logged_in_as, user.email)
                            binding.switchTwoFactor.isChecked = user.twoFactorEnabled
                        }

                        binding.tvSavedAccountsTitle.text =
                            getString(R.string.settings_saved_accounts_title, savedAccounts.size)
                        binding.layoutSavedAccounts.removeAllViews()
                        savedAccounts.forEach { account ->
                            val row = LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                setPadding(0, 6, 0, 6)
                            }
                            val col = LinearLayout(context).apply {
                                layoutParams = LinearLayout.LayoutParams(
                                    0,
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    1f
                                )
                                orientation = LinearLayout.VERTICAL
                            }
                            col.addView(TextView(context).apply {
                                text = account.email
                                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                            })
                            col.addView(TextView(context).apply {
                                text = "${account.authProvider} • Tạo lúc ${dateFormatter.format(Date(account.createdAt))}"
                                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                            })
                            row.addView(col)
                            if (account.uid == uid) {
                                row.addView(TextView(context).apply {
                                    text = getString(R.string.settings_saved_account_active)
                                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium)
                                })
                            }
                            binding.layoutSavedAccounts.addView(row)
                        }

                        val profile = (profileState as? ProfileLoadState.Completed)?.profile
                        if (profile != null) {
                            binding.tvProfileLevel.text = getString(
                                R.string.settings_profile_level,
                                educationLevelLabel(context, profile.educationLevel)
                            )
                            val subjectLabels = profile.subjects.map { studySubjectLabel(context, it) }
                            binding.tvProfileSubjects.text = getString(
                                R.string.settings_profile_subjects,
                                subjectLabels.joinToString(", ")
                            )
                            binding.tvProfileStyle.text = getString(
                                R.string.settings_profile_style,
                                explanationStyleLabel(context, profile.explanationStyle)
                            )
                        }

                        binding.chipGroupThemeStyle.removeAllViews()
                        AppThemeStyle.entries.forEach { style ->
                            val baseLabel = when (style) {
                                AppThemeStyle.INDIGO -> getString(R.string.theme_style_indigo)
                                AppThemeStyle.OCEAN -> getString(R.string.theme_style_ocean)
                                AppThemeStyle.FOREST -> getString(R.string.theme_style_forest)
                                AppThemeStyle.SUNSET -> getString(R.string.theme_style_sunset)
                            }
                            val unlocked = XpCalculator.isThemeUnlocked(style, userLevel)
                            val requiredLevel = XpCalculator.requiredLevelForTheme(style)
                            val chip = Chip(context).apply {
                                text = if (unlocked) baseLabel else "$baseLabel ${getString(R.string.settings_theme_locked_suffix, requiredLevel)}"
                                isCheckable = true
                                isEnabled = unlocked
                                isChecked = themeConfig.style == style
                                setOnClickListener { mainViewModel.onSelectThemeStyle(style) }
                            }
                            binding.chipGroupThemeStyle.addView(chip)
                        }

                        binding.chipGroupDarkMode.removeAllViews()
                        DarkModeOption.entries.forEach { mode ->
                            val label = when (mode) {
                                DarkModeOption.SYSTEM -> getString(R.string.dark_mode_system)
                                DarkModeOption.LIGHT -> getString(R.string.dark_mode_light)
                                DarkModeOption.DARK -> getString(R.string.dark_mode_dark)
                            }
                            val chip = Chip(context).apply {
                                text = label
                                isCheckable = true
                                isChecked = themeConfig.darkMode == mode
                                setOnClickListener { mainViewModel.onSelectDarkMode(mode) }
                            }
                            binding.chipGroupDarkMode.addView(chip)
                        }
                    } finally {
                        isUpdatingFromState = false
                    }
                }
            }
        }
    }

    private fun renderAvatars(gamificationRepo: RoomGamificationRepository, uid: String) {
        val context = requireContext()
        var selectedAvatar = gamificationRepo.getSelectedAvatar(uid)
        binding.chipGroupAvatars.removeAllViews()
        StudyAvatar.entries.forEach { avatar ->
            val unlocked = userLevel >= avatar.requiredLevel
            val chip = Chip(context).apply {
                text = if (unlocked) {
                    "${avatar.emoji} ${avatar.displayName}"
                } else {
                    "🔒 ${avatar.displayName} (Lv.${avatar.requiredLevel})"
                }
                isCheckable = true
                isEnabled = unlocked
                isChecked = selectedAvatar == avatar
                setOnClickListener {
                    selectedAvatar = avatar
                    gamificationRepo.setSelectedAvatar(uid, avatar)
                }
            }
            binding.chipGroupAvatars.addView(chip)
        }
    }

    private fun showEditProfileDialog(uid: String) {
        val formBinding = LayoutFormHoSoHocTapBinding.inflate(layoutInflater)
        val scroll = ScrollView(requireContext()).apply {
            setPadding(32, 16, 32, 8)
            addView(formBinding.root)
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_edit_profile_button)
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save_changes, null)
            .create()

        val job = viewLifecycleOwner.lifecycleScope.launch {
            onboardingViewModel.uiState.collect { formState ->
                StudyProfileFormBinder.bind(
                    context = requireContext(),
                    binding = formBinding,
                    uiState = formState,
                    onSelectEducationLevel = onboardingViewModel::onSelectEducationLevel,
                    onToggleSubject = onboardingViewModel::onToggleSubject,
                    onSelectExplanationStyle = onboardingViewModel::onSelectExplanationStyle
                )
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                onboardingViewModel.onSaveProfile(uid = uid) {
                    dialog.dismiss()
                }
            }
        }
        dialog.setOnDismissListener { job.cancel() }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
