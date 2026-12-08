package com.example.aimentor.ui.navigation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import com.example.aimentor.R
import com.example.aimentor.databinding.LayoutKhungChinhBinding
import com.example.aimentor.ui.layout.LayoutCaiDatFragment
import com.example.aimentor.ui.layout.LayoutChinhSachBaoMatFragment
import com.example.aimentor.ui.layout.LayoutHoiAiFragment
import com.example.aimentor.ui.layout.LayoutLuyenTapFragment
import com.example.aimentor.ui.layout.LayoutThuVienFragment
import com.example.aimentor.ui.layout.LayoutTienDoFragment

/**
 * File: AiMentorNavHost.kt
 * Giao diện XML: `res/layout/layout_khung_chinh.xml`
 * Khung điều hướng chính gồm MaterialToolbar, vùng chứa Fragment và BottomNavigationView 4 tab.
 */
class KhungChinhFragment : Fragment() {

    private var _binding: LayoutKhungChinhBinding? = null
    private val binding get() = _binding!!
    private var currentTab: MainTab = MainTab.ASK_AI

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutKhungChinhBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.topAppBar.inflateMenu(R.menu.menu_top_bar)
        binding.topAppBar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_settings) {
                openSettings()
                true
            } else {
                false
            }
        }
        binding.topAppBar.setNavigationOnClickListener {
            if (childFragmentManager.backStackEntryCount > 0) {
                childFragmentManager.popBackStack()
            }
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val tab = MainTab.entries.firstOrNull { it.menuItemId == item.itemId } ?: return@setOnItemSelectedListener false
            switchTab(tab)
            true
        }

        childFragmentManager.addOnBackStackChangedListener {
            updateChrome()
        }

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (childFragmentManager.backStackEntryCount > 0) {
                        childFragmentManager.popBackStack()
                    } else {
                        isEnabled = false
                        requireActivity().onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        )

        if (savedInstanceState == null) {
            switchTab(MainTab.ASK_AI)
        } else {
            updateChrome()
        }
    }

    private fun switchTab(tab: MainTab) {
        currentTab = tab
        val fragment: Fragment = when (tab) {
            MainTab.ASK_AI -> LayoutHoiAiFragment()
            MainTab.LIBRARY -> LayoutThuVienFragment()
            MainTab.PRACTICE -> LayoutLuyenTapFragment()
            MainTab.PROGRESS -> LayoutTienDoFragment()
        }
        childFragmentManager.beginTransaction()
            .replace(R.id.shellFragmentContainer, fragment, tab.route)
            .commit()
        updateChrome()
    }

    fun openSettings() {
        childFragmentManager.beginTransaction()
            .replace(R.id.shellFragmentContainer, LayoutCaiDatFragment(), AppRoutes.SETTINGS)
            .addToBackStack(AppRoutes.SETTINGS)
            .commit()
    }

    fun openPrivacyPolicy() {
        childFragmentManager.beginTransaction()
            .replace(R.id.shellFragmentContainer, LayoutChinhSachBaoMatFragment(), AppRoutes.PRIVACY_POLICY)
            .addToBackStack(AppRoutes.PRIVACY_POLICY)
            .commit()
    }

    private fun updateChrome() {
        if (_binding == null) return
        val current = childFragmentManager.findFragmentById(R.id.shellFragmentContainer)
        val isSecondary = current is LayoutCaiDatFragment || current is LayoutChinhSachBaoMatFragment

        binding.bottomNav.visibility = if (isSecondary) View.GONE else View.VISIBLE
        binding.topAppBar.menu.findItem(R.id.action_settings)?.isVisible = !isSecondary

        if (isSecondary) {
            binding.topAppBar.setNavigationIcon(R.drawable.ic_arrow_back)
            binding.topAppBar.navigationContentDescription = getString(R.string.navigate_back)
            binding.topAppBar.title = getString(
                if (current is LayoutChinhSachBaoMatFragment) {
                    R.string.privacy_policy_title
                } else {
                    R.string.settings_title
                }
            )
        } else {
            binding.topAppBar.navigationIcon = null
            binding.topAppBar.title = getString(currentTab.labelResId)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
