package com.miduo.accountmanager.ui.login

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.miduo.accountmanager.R
import com.miduo.accountmanager.core.container.WebViewFactory
import com.miduo.accountmanager.databinding.FragmentLoginBinding
import com.miduo.accountmanager.core.container.ContainerSlot
import com.miduo.accountmanager.core.container.SlotAllocator
import com.miduo.accountmanager.di.appContainer
import com.miduo.accountmanager.domain.model.Account
import com.miduo.accountmanager.domain.model.StartPage
import com.miduo.accountmanager.ui.browser.BrowserToolbar
import kotlinx.coroutines.launch

/**
 * 新增账号 / 编辑账号配置页。
 * 真正的账号密码输入发生在容器进程加载的小米官方登录页里，本页只收集配置。
 */
class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private val container by lazy { requireContext().appContainer() }
    private val editingId: String? get() = arguments?.getString(ARG_ACCOUNT_ID)

    private val colorResIds = listOf(
        R.color.tag_orange,
        R.color.tag_blue,
        R.color.tag_green,
        R.color.tag_purple,
        R.color.tag_red,
        R.color.tag_teal
    )
    private var selectedColor: Int = 0
    private var editingAccount: Account? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        viewGroup: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginBinding.inflate(inflater, viewGroup, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        setupSpinner()
        setupColors()

        binding.spinnerStartPage.setOnItemSelectedListener(
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    binding.inputCustomUrl.isVisible = StartPage.values().getOrNull(position) == StartPage.CUSTOM
                }

                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            }
        )

        val id = editingId
        if (id == null) {
            binding.btnStartLogin.setText(R.string.action_start_login)
            loadEditing(null)
        } else {
            lifecycleScope.launch {
                loadEditing(container.repository.getById(id))
            }
        }

        binding.btnStartLogin.setOnClickListener { submit() }
    }

    private fun loadEditing(account: Account?) {
        editingAccount = account
        if (account == null) return
        binding.btnStartLogin.setText(R.string.action_save)
        binding.inputRemark.setText(account.remark)
        binding.inputEmail.setText(container.securePrefs.loginEmail(account.id))
        binding.inputPassword.setText(container.securePrefs.loginPassword(account.id))
        binding.inputCustomUrl.setText(account.customUrl.orEmpty())
        binding.spinnerStartPage.setSelection(account.startPage.ordinal)
        selectColor(account.colorTag)
    }

    private fun setupSpinner() {
        ArrayAdapter.createFromResource(
            requireContext(),
            R.array.start_page_entries,
            android.R.layout.simple_spinner_item
        ).also { adapter ->
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.spinnerStartPage.adapter = adapter
        }
    }

    private fun setupColors() {
        val buttons = listOf<ImageButton>(
            binding.tag0, binding.tag1, binding.tag2, binding.tag3, binding.tag4, binding.tag5
        )
        buttons.forEachIndexed { index, button ->
            val color = ContextCompat.getColor(requireContext(), colorResIds[index])
            button.background = BrowserToolbar.colorDot(color)
            button.setOnClickListener { selectColor(color) }
        }
        if (selectedColor == 0) selectColor(ContextCompat.getColor(requireContext(), colorResIds[0]))
    }

    private fun selectColor(color: Int) {
        selectedColor = color
        val buttons = listOf<ImageButton>(
            binding.tag0, binding.tag1, binding.tag2, binding.tag3, binding.tag4, binding.tag5
        )
        buttons.forEachIndexed { index, button ->
            val c = ContextCompat.getColor(requireContext(), colorResIds[index])
            button.alpha = if (c == color) 1f else 0.35f
        }
    }

    private fun submit() {
        val remark = binding.inputRemark.text?.toString()?.trim().orEmpty()
        val position = binding.spinnerStartPage.selectedItemPosition
        val startPage = StartPage.values().getOrNull(position) ?: StartPage.MI_ACCOUNT_CENTER
        val customUrl = binding.inputCustomUrl.text?.toString()?.trim().takeIf { !it.isNullOrEmpty() }

        lifecycleScope.launch {
            val email = binding.inputEmail.text?.toString()?.trim().orEmpty()
            val password = binding.inputPassword.text?.toString().orEmpty()

            val editing = editingAccount
            if (editing != null) {
                container.updateAccount(
                    editing.copy(
                        remark = remark.ifBlank { editing.remark },
                        startPage = startPage,
                        customUrl = customUrl,
                        colorTag = selectedColor
                    )
                )
                saveCredentials(editing.id, email, password)
                parentFragmentManager.popBackStack()
                return@launch
            }

            val account = container.addAccount(
                remark = remark,
                colorTag = selectedColor,
                startPage = startPage,
                customUrl = customUrl,
                userAgent = if (container.securePrefs.desktopUa) {
                    WebViewFactory.UA_DESKTOP
                } else {
                    null
                }
            )
            saveCredentials(account.id, email, password)

            // 新账号此时还没占槽位，打开前由 SlotAllocator 分配（槽位满则 LRU 回收）
            when (val outcome = container.slotAllocator.allocateFor(account.id)) {
                is SlotAllocator.Outcome.Ready ->
                    launchContainerAndClose(account, outcome.slot)
                is SlotAllocator.Outcome.Recycled -> {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.msg_slot_recycled, outcome.victimRemark),
                        Toast.LENGTH_LONG
                    ).show()
                    launchContainerAndClose(account, outcome.slot)
                }
                is SlotAllocator.Outcome.Failure ->
                    Toast.makeText(
                        requireContext(),
                        outcome.reason.ifBlank { getString(R.string.msg_no_slot) },
                        Toast.LENGTH_LONG
                    ).show()
            }
        }
    }

    private fun saveCredentials(accountId: String, email: String, password: String) {
        if (email.isBlank() && password.isBlank()) return
        container.securePrefs.setLoginEmail(accountId, email)
        container.securePrefs.setLoginPassword(accountId, password)
        Toast.makeText(requireContext(), R.string.msg_credential_saved, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val ARG_ACCOUNT_ID = "arg_account_id"

        fun newInstance(accountId: String?): LoginFragment = LoginFragment().apply {
            arguments = Bundle().apply { putString(ARG_ACCOUNT_ID, accountId) }
        }
    }
}
