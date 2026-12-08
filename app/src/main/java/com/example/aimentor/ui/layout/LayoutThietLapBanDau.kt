package com.example.aimentor.ui.layout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.databinding.LayoutThietLapBanDauBinding
import com.example.aimentor.viewmodel.AuthViewModel
import com.example.aimentor.viewmodel.OnboardingViewModel
import kotlinx.coroutines.launch

/**
 * File: LayoutThietLapBanDau.kt
 * Giao diện XML: `res/layout/layout_thiet_lap_ban_dau.xml`
 * Màn hình thiết lập hồ sơ học tập lần đầu (Onboarding).
 */
class LayoutThietLapBanDauFragment : Fragment() {

    private var _binding: LayoutThietLapBanDauBinding? = null
    private val binding get() = _binding!!
    private lateinit var onboardingViewModel: OnboardingViewModel
    private lateinit var authViewModel: AuthViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutThietLapBanDauBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        onboardingViewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]

        binding.btnStartLearning.setOnClickListener {
            val uid = (authViewModel.authState.value as? AuthState.Authenticated)?.user?.uid ?: return@setOnClickListener
            onboardingViewModel.onSaveProfile(uid)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                onboardingViewModel.uiState.collect { uiState ->
                    StudyProfileFormBinder.bind(
                        context = requireContext(),
                        binding = binding.includeProfileForm,
                        uiState = uiState,
                        onSelectEducationLevel = onboardingViewModel::onSelectEducationLevel,
                        onToggleSubject = onboardingViewModel::onToggleSubject,
                        onSelectExplanationStyle = onboardingViewModel::onSelectExplanationStyle
                    )
                    binding.btnStartLearning.isEnabled = !uiState.isSaving
                    binding.progressOnboarding.visibility =
                        if (uiState.isSaving) View.VISIBLE else View.GONE
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
