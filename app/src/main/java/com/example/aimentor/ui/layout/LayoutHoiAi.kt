package com.example.aimentor.ui.layout

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.aimentor.R
import com.example.aimentor.data.local.ImageCompressor
import com.example.aimentor.data.local.VoiceSpeaker
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.data.model.FollowUpAction
import com.example.aimentor.data.model.ProfileLoadState
import com.example.aimentor.databinding.LayoutHoiAiBinding
import com.example.aimentor.viewmodel.AskAiViewModel
import com.example.aimentor.viewmodel.AuthViewModel
import com.example.aimentor.viewmodel.OnboardingViewModel
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * File: LayoutHoiAi.kt
 * Giao diện XML: `res/layout/layout_hoi_ai.xml`
 * Màn hình tab "Hỏi AI" hỗ trợ nhập chữ, chụp ảnh, chọn ảnh, giọng nói và 5 nút mở rộng.
 */
class LayoutHoiAiFragment : Fragment() {

    private var _binding: LayoutHoiAiBinding? = null
    private val binding get() = _binding!!
    private lateinit var askAiViewModel: AskAiViewModel
    private lateinit var authViewModel: AuthViewModel
    private lateinit var onboardingViewModel: OnboardingViewModel
    private lateinit var voiceSpeaker: VoiceSpeaker

    private var pendingCameraUri: Uri? = null
    private var permissionWarning: String? = null
    private var isUpdatingFromState = false

    private val voiceInputLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                permissionWarning = null
                val current = askAiViewModel.uiState.value.questionText
                val combined = if (current.isBlank()) spoken else "${current.trim()} $spoken"
                askAiViewModel.onQuestionChanged(combined)
            }
        }
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            permissionWarning = null
            askAiViewModel.onImageSelected(uri)
        }
    }

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            permissionWarning = null
            askAiViewModel.onImageSelected(capturedUri)
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ImageCompressor.createTempCameraImageUri(requireContext())
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            permissionWarning = getString(R.string.ask_ai_camera_permission_denied)
            updateErrorBanner(askAiViewModel.uiState.value.errorMessage)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutHoiAiBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        askAiViewModel = ViewModelProvider(requireActivity())[AskAiViewModel::class.java]
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]
        onboardingViewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]
        voiceSpeaker = VoiceSpeaker(requireContext())

        binding.edtQuestion.doAfterTextChanged {
            if (!isUpdatingFromState) {
                askAiViewModel.onQuestionChanged(it?.toString().orEmpty())
            }
        }

        binding.btnTakePhoto.setOnClickListener {
            val hasPermission = ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                val uri = ImageCompressor.createTempCameraImageUri(requireContext())
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        binding.btnPickGallery.setOnClickListener {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnVoiceInput.setOnClickListener {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.ask_ai_voice_prompt))
            }
            try {
                voiceInputLauncher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                permissionWarning = getString(R.string.ask_ai_voice_unavailable)
                updateErrorBanner(askAiViewModel.uiState.value.errorMessage)
            }
        }

        binding.btnRemoveImage.setOnClickListener {
            askAiViewModel.onRemoveImage()
        }

        binding.btnSubmitQuestion.setOnClickListener {
            val uid = (authViewModel.authState.value as? AuthState.Authenticated)?.user?.uid
                ?: return@setOnClickListener
            val profile = (onboardingViewModel.profileState.value as? ProfileLoadState.Completed)?.profile
                ?: return@setOnClickListener
            askAiViewModel.onSubmitQuestion(profile, uid)
        }

        binding.btnToggleSpeak.setOnClickListener {
            val answerBody = askAiViewModel.uiState.value.currentAnswer?.answerBody ?: return@setOnClickListener
            if (voiceSpeaker.isSpeaking.value) {
                voiceSpeaker.stop()
            } else {
                voiceSpeaker.speak(answerBody)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(askAiViewModel.uiState, voiceSpeaker.isSpeaking) { ui, speaking -> ui to speaking }
                    .collect { (uiState, isSpeaking) ->
                        isUpdatingFromState = true
                        try {
                            if (binding.edtQuestion.text?.toString() != uiState.questionText) {
                                binding.edtQuestion.setText(uiState.questionText)
                            }
                            val inputEnabled = !uiState.isLoadingAnswer
                            val mediaEnabled = !uiState.isLoadingAnswer && !uiState.isCompressingImage
                            binding.edtQuestion.isEnabled = inputEnabled
                            binding.btnTakePhoto.isEnabled = mediaEnabled
                            binding.btnPickGallery.isEnabled = mediaEnabled
                            binding.btnVoiceInput.isEnabled = mediaEnabled
                            binding.btnSubmitQuestion.isEnabled = mediaEnabled
                            binding.btnSubmitQuestion.text = getString(
                                if (uiState.isLoadingAnswer) R.string.ask_ai_loading else R.string.ask_ai_submit_button
                            )
                            binding.progressAskAi.visibility =
                                if (uiState.isLoadingAnswer) View.VISIBLE else View.GONE

                            binding.layoutCompressingImage.visibility =
                                if (uiState.isCompressingImage) View.VISIBLE else View.GONE

                            if (!uiState.isCompressingImage &&
                                uiState.previewBitmap != null &&
                                uiState.compressedImage != null
                            ) {
                                binding.layoutImagePreview.visibility = View.VISIBLE
                                binding.imgPreview.setImageBitmap(uiState.previewBitmap)
                                binding.tvImageInfo.visibility = View.VISIBLE
                                binding.tvImageInfo.text = getString(
                                    R.string.ask_ai_image_compressed_info,
                                    uiState.compressedImage.sizeKb
                                )
                            } else {
                                binding.layoutImagePreview.visibility = View.GONE
                                binding.tvImageInfo.visibility = View.GONE
                            }

                            updateErrorBanner(uiState.errorMessage)

                            val answer = uiState.currentAnswer
                            if (answer == null) {
                                binding.cardAiAnswer.visibility = View.GONE
                            } else {
                                binding.cardAiAnswer.visibility = View.VISIBLE
                                binding.tvAnswerBody.text = answer.answerBody
                                binding.btnToggleSpeak.text = getString(
                                    if (isSpeaking) R.string.ask_ai_stop_speaking else R.string.ask_ai_speak_answer
                                )
                                binding.btnToggleSpeak.setIconResource(
                                    if (isSpeaking) R.drawable.ic_stop else R.drawable.ic_volume_up
                                )

                                binding.chipGroupAnswerBadges.removeAllViews()
                                addBadgeChip(getString(R.string.ask_ai_subject_badge, answer.subject))
                                addBadgeChip(getString(R.string.ask_ai_difficulty_badge, answer.difficulty))
                                if (answer.isMockResponse) {
                                    addBadgeChip(getString(R.string.ask_ai_mock_badge))
                                }
                                if (answer.isCached) {
                                    addBadgeChip(getString(R.string.ask_ai_cached_badge))
                                }

                                binding.chipGroupFollowUps.removeAllViews()
                                val profile = (onboardingViewModel.profileState.value as? ProfileLoadState.Completed)?.profile
                                FollowUpAction.entries.forEach { action ->
                                    val chip = Chip(requireContext()).apply {
                                        text = followUpLabel(action)
                                        isEnabled = uiState.loadingFollowUp == null
                                        setOnClickListener {
                                            if (profile != null) {
                                                askAiViewModel.onRequestFollowUp(action, profile)
                                            }
                                        }
                                    }
                                    binding.chipGroupFollowUps.addView(chip)
                                }

                                binding.progressFollowUp.visibility =
                                    if (uiState.loadingFollowUp != null) View.VISIBLE else View.GONE

                                binding.layoutFollowUpOutputs.removeAllViews()
                                answer.followUpOutputs.forEach { (action, content) ->
                                    val card = MaterialCardView(requireContext()).apply {
                                        layoutParams = LinearLayout.LayoutParams(
                                            LinearLayout.LayoutParams.MATCH_PARENT,
                                            LinearLayout.LayoutParams.WRAP_CONTENT
                                        ).apply { topMargin = 16 }
                                        radius = 24f
                                        strokeWidth = 0
                                    }
                                    val inner = LinearLayout(requireContext()).apply {
                                        orientation = LinearLayout.VERTICAL
                                        setPadding(24, 24, 24, 24)
                                    }
                                    val titleTv = TextView(requireContext()).apply {
                                        text = followUpLabel(action)
                                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
                                    }
                                    val bodyTv = TextView(requireContext()).apply {
                                        text = content
                                        setTextIsSelectable(true)
                                        setPadding(0, 12, 0, 0)
                                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                                    }
                                    inner.addView(titleTv)
                                    inner.addView(bodyTv)
                                    card.addView(inner)
                                    binding.layoutFollowUpOutputs.addView(card)
                                }
                            }
                        } finally {
                            isUpdatingFromState = false
                        }
                    }
            }
        }
    }

    private fun updateErrorBanner(vmError: String?) {
        val displayError = permissionWarning ?: vmError
        if (displayError != null) {
            binding.cardAskAiError.visibility = View.VISIBLE
            binding.tvAskAiError.text = displayError
        } else {
            binding.cardAskAiError.visibility = View.GONE
        }
    }

    private fun addBadgeChip(label: String) {
        val chip = Chip(requireContext()).apply {
            text = label
            isClickable = false
        }
        binding.chipGroupAnswerBadges.addView(chip)
    }

    private fun followUpLabel(action: FollowUpAction): String {
        return when (action) {
            FollowUpAction.SIMPLER -> getString(R.string.followup_simpler)
            FollowUpAction.ALTERNATIVE -> getString(R.string.followup_alternative)
            FollowUpAction.SUMMARY -> getString(R.string.followup_summary)
            FollowUpAction.COMMON_MISTAKES -> getString(R.string.followup_common_mistakes)
            FollowUpAction.NEXT_QUESTIONS -> getString(R.string.followup_next_questions)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        voiceSpeaker.shutdown()
        _binding = null
    }
}
