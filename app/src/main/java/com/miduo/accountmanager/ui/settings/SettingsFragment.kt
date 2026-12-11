package com.miduo.accountmanager.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.miduo.accountmanager.R
import com.miduo.accountmanager.data.api.AdminApiClient
import com.miduo.accountmanager.databinding.FragmentSettingsBinding
import com.miduo.accountmanager.di.appContainer
import kotlinx.coroutines.launch

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val container by lazy { requireContext().appContainer() }

    private val viewModel: SettingsViewModel by viewModels {
        SettingsViewModel.factory(container.securePrefs, container.repository, container.containerManager)
    }

    private val timeoutOptions = listOf(1, 5, 15, 30)

    override fun onCreateView(
        inflater: LayoutInflater,
        viewGroup: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, viewGroup, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.switchLock.isChecked = viewModel.lockEnabled
        binding.switchJsCleanup.isChecked = viewModel.jsCleanupEnabled
        binding.switchDesktopUa.isChecked = viewModel.desktopUa
        binding.rowLockTimeout.isEnabled = viewModel.lockEnabled

        binding.spinnerTimeout.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            timeoutOptions.map { "$it 分钟" }
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        binding.spinnerTimeout.setSelection(
            timeoutOptions.indexOf(viewModel.lockTimeoutMinutes).takeIf { it >= 0 } ?: 0
        )

        binding.switchLock.setOnCheckedChangeListener { _, checked ->
            viewModel.lockEnabled = checked
            binding.rowLockTimeout.isEnabled = checked
        }
        binding.spinnerTimeout.setOnItemSelectedListener(
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    viewModel.lockTimeoutMinutes = timeoutOptions[position]
                }

                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            }
        )
        binding.switchJsCleanup.setOnCheckedChangeListener { _, checked ->
            viewModel.jsCleanupEnabled = checked
        }
        binding.switchDesktopUa.setOnCheckedChangeListener { _, checked ->
            viewModel.desktopUa = checked
        }

        binding.inputServerUrl.setText(viewModel.serverBaseUrl)
        binding.inputAdminUser.setText(viewModel.adminUser)
        binding.inputAdminPass.setText(viewModel.adminPass)
        binding.switchAutoUpload.isChecked = viewModel.autoUploadEnabled
        binding.textUploadResult.text = container.securePrefs.lastUploadResult

        binding.btnSaveServer.setOnClickListener {
            viewModel.serverBaseUrl = binding.inputServerUrl.text?.toString().orEmpty()
            viewModel.adminUser = binding.inputAdminUser.text?.toString().orEmpty()
            viewModel.adminPass = binding.inputAdminPass.text?.toString().orEmpty()
            viewModel.autoUploadEnabled = binding.switchAutoUpload.isChecked
            viewModel.invalidateToken()
            android.widget.Toast.makeText(requireContext(), R.string.msg_saved, android.widget.Toast.LENGTH_SHORT).show()
        }

        binding.btnTestConnection.setOnClickListener { testConnection() }
        binding.btnUploadAll.setOnClickListener { uploadAll() }

        binding.btnClearAll.setOnClickListener {
            android.app.AlertDialog.Builder(requireContext())
                .setMessage(R.string.msg_clear_all_confirm)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete) { _, _ ->
                    viewModel.clearAll {
                        Toast.makeText(requireContext(), R.string.msg_clear_all_done, Toast.LENGTH_SHORT).show()
                    }
                }
                .show()
        }
    }

    /** 一键上传全部账号 Cookie */
    private fun uploadAll() {
        lifecycleScope.launch {
            binding.btnUploadAll.isEnabled = false
            binding.textUploadResult.text = getString(R.string.msg_upload_started)
            val result = viewModel.uploadAll()
            binding.btnUploadAll.isEnabled = true
            val text = when (result) {
                is AdminApiClient.Result.Success -> result.message
                is AdminApiClient.Result.Failure -> result.message
            }
            binding.textUploadResult.text = text
            Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show()
        }
    }

    private fun testConnection() {
        lifecycleScope.launch {
            binding.btnTestConnection.isEnabled = false
            val result = viewModel.testConnection()
            binding.btnTestConnection.isEnabled = true
            val text = when (result) {
                is AdminApiClient.Result.Success -> result.message
                is AdminApiClient.Result.Failure -> result.message
            }
            binding.textUploadResult.text = text
            android.widget.Toast.makeText(requireContext(), text, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
