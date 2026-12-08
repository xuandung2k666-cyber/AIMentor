package com.example.aimentor.ui.layout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.aimentor.R
import com.example.aimentor.data.model.AuthState
import com.example.aimentor.databinding.LayoutChinhSachBaoMatBinding
import com.example.aimentor.viewmodel.AuthViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * File: LayoutChinhSachBaoMat.kt
 * Giao diện XML: `res/layout/layout_chinh_sach_bao_mat.xml`
 * Màn hình Chính sách quyền riêng tư & Xóa dữ liệu tài khoản.
 */
class LayoutChinhSachBaoMatFragment : Fragment() {

    private var _binding: LayoutChinhSachBaoMatBinding? = null
    private val binding get() = _binding!!
    private lateinit var authViewModel: AuthViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutChinhSachBaoMatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        authViewModel = ViewModelProvider(requireActivity())[AuthViewModel::class.java]

        binding.btnDeleteAccountData.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.privacy_delete_confirm_title)
                .setMessage(R.string.privacy_delete_confirm_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.privacy_delete_confirm_action) { _, _ ->
                    val uid = (authViewModel.authState.value as? AuthState.Authenticated)?.user?.uid
                    if (uid != null) {
                        authViewModel.onDeleteAccountData(uid)
                    }
                }
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
