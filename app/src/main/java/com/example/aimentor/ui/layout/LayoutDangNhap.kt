package com.example.aimentor.ui.layout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.aimentor.R
import com.example.aimentor.data.local.AppConfig
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.databinding.LayoutDangNhapBinding
import com.example.aimentor.viewmodel.AuthFormMode
import com.example.aimentor.viewmodel.AuthViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * File: LayoutDangNhap.kt
 * Giao diện XML: `res/layout/layout_dang_nhap.xml`
 * Màn hình Đăng nhập, Đăng ký và xác minh 2 bước (2FA).
 */
class LayoutDangNhapFragment : Fragment() {

    private var _binding: LayoutDangNhapBinding? = null
    private val binding get() = _binding!!
    private lateinit var authViewModel: AuthViewModel
    private var isUpdatingFromState = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutDangNhapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]

        binding.cardLocalModeBanner.visibility =
            if (AppConfig.hasGoogleServices) View.GONE else View.VISIBLE

        binding.toggleAuthMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || isUpdatingFromState) return@addOnButtonCheckedListener
            when (checkedId) {
                R.id.btnTabLogin -> authViewModel.onSwitchMode(AuthFormMode.LOGIN)
                R.id.btnTabRegister -> authViewModel.onSwitchMode(AuthFormMode.REGISTER)
            }
        }

        binding.edtEmail.doAfterTextChanged {
            if (!isUpdatingFromState) authViewModel.onEmailChanged(it?.toString().orEmpty())
        }
        binding.edtPassword.doAfterTextChanged {
            if (!isUpdatingFromState) authViewModel.onPasswordChanged(it?.toString().orEmpty())
        }
        binding.edtConfirmPassword.doAfterTextChanged {
            if (!isUpdatingFromState) authViewModel.onConfirmPasswordChanged(it?.toString().orEmpty())
        }
        binding.edtTwoFactorCode.doAfterTextChanged {
            if (!isUpdatingFromState) authViewModel.onTwoFactorCodeChanged(it?.toString().orEmpty())
        }

        binding.btnSubmitAuth.setOnClickListener { authViewModel.onSubmitAuth() }
        binding.btnVerifyTwoFactor.setOnClickListener { authViewModel.onSubmitTwoFactor() }
        binding.btnCancelTwoFactor.setOnClickListener { authViewModel.onSignOut() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(authViewModel.authState, authViewModel.uiState) { auth, ui -> auth to ui }
                    .collect { (authState, uiState) ->
                        isUpdatingFromState = true
                        try {
                            if (authState is AuthState.PendingTwoFactor) {
                                binding.cardAuthForm.visibility = View.GONE
                                binding.cardTwoFactor.visibility = View.VISIBLE
                                binding.tvTwoFactorDesc.text =
                                    getString(R.string.auth_2fa_description, authState.user.email)
                                if (authState.demoOtpHint != null) {
                                    binding.tvTwoFactorDemoHint.visibility = View.VISIBLE
                                    binding.tvTwoFactorDemoHint.text =
                                        getString(R.string.auth_2fa_demo_hint, authState.demoOtpHint)
                                } else {
                                    binding.tvTwoFactorDemoHint.visibility = View.GONE
                                }
                                if (binding.edtTwoFactorCode.text?.toString() != uiState.twoFactorCode) {
                                    binding.edtTwoFactorCode.setText(uiState.twoFactorCode)
                                }
                                binding.tilTwoFactorCode.error = uiState.twoFactorError
                                binding.btnVerifyTwoFactor.isEnabled = !uiState.isLoading
                                binding.btnCancelTwoFactor.isEnabled = !uiState.isLoading
                            } else {
                                binding.cardAuthForm.visibility = View.VISIBLE
                                binding.cardTwoFactor.visibility = View.GONE

                                val targetTabId = if (uiState.mode == AuthFormMode.LOGIN) {
                                    R.id.btnTabLogin
                                } else {
                                    R.id.btnTabRegister
                                }
                                if (binding.toggleAuthMode.checkedButtonId != targetTabId) {
                                    binding.toggleAuthMode.check(targetTabId)
                                }

                                if (binding.edtEmail.text?.toString() != uiState.email) {
                                    binding.edtEmail.setText(uiState.email)
                                }
                                if (binding.edtPassword.text?.toString() != uiState.password) {
                                    binding.edtPassword.setText(uiState.password)
                                }
                                if (binding.edtConfirmPassword.text?.toString() != uiState.confirmPassword) {
                                    binding.edtConfirmPassword.setText(uiState.confirmPassword)
                                }

                                binding.tilEmail.error = uiState.emailError
                                binding.tilPassword.error = uiState.passwordError
                                binding.tilPassword.helperText =
                                    if (uiState.passwordError == null && uiState.mode == AuthFormMode.REGISTER) {
                                        getString(R.string.auth_password_rule_hint)
                                    } else {
                                        null
                                    }

                                binding.tilConfirmPassword.visibility =
                                    if (uiState.mode == AuthFormMode.REGISTER) View.VISIBLE else View.GONE
                                binding.tilConfirmPassword.error = uiState.confirmPasswordError

                                if (uiState.generalError != null) {
                                    binding.cardAuthError.visibility = View.VISIBLE
                                    binding.tvAuthError.text = uiState.generalError
                                } else {
                                    binding.cardAuthError.visibility = View.GONE
                                }

                                binding.btnSubmitAuth.isEnabled = !uiState.isLoading
                                binding.btnSubmitAuth.text = getString(
                                    if (uiState.mode == AuthFormMode.LOGIN) {
                                        R.string.auth_login_button
                                    } else {
                                        R.string.auth_register_button
                                    }
                                )
                                binding.progressAuth.visibility =
                                    if (uiState.isLoading) View.VISIBLE else View.GONE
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
