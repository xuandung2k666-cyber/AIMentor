package com.example.aimentor

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.aimentor.data.model.AppThemeStyle
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.data.model.DarkModeOption
import com.example.aimentor.data.model.ProfileLoadState
import com.example.aimentor.databinding.ActivityMainBinding
import com.example.aimentor.ui.layout.LayoutDangNhapFragment
import com.example.aimentor.ui.layout.LayoutThietLapBanDauFragment
import com.example.aimentor.ui.navigation.KhungChinhFragment
import com.example.aimentor.viewmodel.AuthViewModel
import com.example.aimentor.viewmodel.MainViewModel
import com.example.aimentor.viewmodel.OnboardingViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * File: MainActivity.kt
 * Giao diện XML: `res/layout/activity_main.xml`
 * Activity duy nhất điều phối 3 tầng cửa vào:
 * 1. Chưa đăng nhập -> `LayoutDangNhapFragment` (`layout_dang_nhap.xml`)
 * 2. Đã đăng nhập nhưng chưa thiết lập lần đầu -> `LayoutThietLapBanDauFragment` (`layout_thiet_lap_ban_dau.xml`)
 * 3. Đã hoàn tất hồ sơ -> `KhungChinhFragment` (`layout_khung_chinh.xml`)
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var mainViewModel: MainViewModel
    private lateinit var authViewModel: AuthViewModel
    private lateinit var onboardingViewModel: OnboardingViewModel

    private var appliedThemeStyle: AppThemeStyle? = null
    private var lastLoadedUid: String? = null
    private var currentScreenTag: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        mainViewModel = ViewModelProvider(this)[MainViewModel::class.java]
        val initialTheme = mainViewModel.themeConfig.value
        appliedThemeStyle = initialTheme.style
        setTheme(themeResForStyle(initialTheme.style))
        applyDarkMode(initialTheme.darkMode)

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authViewModel = ViewModelProvider(this)[AuthViewModel::class.java]
        onboardingViewModel = ViewModelProvider(this)[OnboardingViewModel::class.java]

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainViewModel.themeConfig.collect { config ->
                    applyDarkMode(config.darkMode)
                    if (appliedThemeStyle != null && appliedThemeStyle != config.style) {
                        appliedThemeStyle = config.style
                        recreate()
                    }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(authViewModel.authState, onboardingViewModel.profileState) { auth, profile ->
                    auth to profile
                }.collect { (authState, profileState) ->
                    val uid = (authState as? AuthState.Authenticated)?.user?.uid
                    if (uid != lastLoadedUid) {
                        lastLoadedUid = uid
                        if (uid != null) {
                            onboardingViewModel.loadForUser(uid)
                        } else {
                            onboardingViewModel.resetOnSignOut()
                        }
                    }

                    when (authState) {
                        AuthState.Loading -> {
                            binding.fullScreenLoading.visibility = View.VISIBLE
                        }

                        AuthState.Unauthenticated,
                        is AuthState.PendingTwoFactor -> {
                            binding.fullScreenLoading.visibility = View.GONE
                            showRootFragment("auth") { LayoutDangNhapFragment() }
                        }

                        is AuthState.Authenticated -> {
                            when (profileState) {
                                ProfileLoadState.Loading -> {
                                    binding.fullScreenLoading.visibility = View.VISIBLE
                                }

                                ProfileLoadState.NeedsOnboarding -> {
                                    binding.fullScreenLoading.visibility = View.GONE
                                    showRootFragment("onboarding") { LayoutThietLapBanDauFragment() }
                                }

                                is ProfileLoadState.Completed -> {
                                    binding.fullScreenLoading.visibility = View.GONE
                                    showRootFragment("shell") { KhungChinhFragment() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showRootFragment(tag: String, factory: () -> androidx.fragment.app.Fragment) {
        if (currentScreenTag == tag && supportFragmentManager.findFragmentByTag(tag) != null) {
            return
        }
        currentScreenTag = tag
        supportFragmentManager.beginTransaction()
            .replace(R.id.mainFragmentContainer, factory(), tag)
            .commit()
    }

    private fun themeResForStyle(style: AppThemeStyle): Int {
        return when (style) {
            AppThemeStyle.INDIGO -> R.style.Theme_AIMentor_Indigo
            AppThemeStyle.OCEAN -> R.style.Theme_AIMentor_Ocean
            AppThemeStyle.FOREST -> R.style.Theme_AIMentor_Forest
            AppThemeStyle.SUNSET -> R.style.Theme_AIMentor_Sunset
        }
    }

    private fun applyDarkMode(option: DarkModeOption) {
        val mode = when (option) {
            DarkModeOption.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            DarkModeOption.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            DarkModeOption.DARK -> AppCompatDelegate.MODE_NIGHT_YES
        }
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode)
        }
    }
}
