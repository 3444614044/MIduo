package com.miduo.accountmanager.ui.accountlist

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.miduo.accountmanager.R
import com.miduo.accountmanager.databinding.FragmentAccountListBinding
import com.miduo.accountmanager.di.appContainer
import com.miduo.accountmanager.core.container.ContainerSlot
import com.miduo.accountmanager.core.container.SlotAllocator
import com.miduo.accountmanager.domain.model.Account

class AccountListFragment : Fragment() {

    private var _binding: FragmentAccountListBinding? = null
    private val binding get() = _binding!!

    private val container by lazy { requireContext().appContainer() }

    private val viewModel: AccountListViewModel by viewModels {
        AccountListViewModel.factory(container.getAccounts, container.deleteAccount)
    }

    private val adapter by lazy {
        AccountAdapter(
            onClick = { openAccount(it) },
            onLongClick = { anchor, account -> showItemMenu(anchor, account) }
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        viewGroup: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAccountListBinding.inflate(inflater, viewGroup, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerView.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.recyclerView.adapter = adapter

        binding.fabAdd.setOnClickListener {
            (activity as? AccountListHost)?.openAddAccount(null)
        }

        collectState()
    }

    private fun collectState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        is AccountListViewModel.UiState.Loading -> Unit
                        is AccountListViewModel.UiState.Content -> render(state.accounts)
                    }
                }
            }
        }
    }

    private fun render(accounts: List<Account>) {
        adapter.submitList(accounts)
        binding.emptyState.visibility = if (accounts.isEmpty()) View.VISIBLE else View.GONE
        // 账号数量无上限：始终显示添加按钮，不再有「已满」态
        binding.fabAdd.visibility = View.VISIBLE
        // 这里显示的是「同时保持登录态的容量」，不是账号上限
        val used = accounts.count { it.containerDir.isNotBlank() }
        binding.limitHint.visibility = if (accounts.isEmpty()) View.GONE else View.VISIBLE
        binding.limitHint.text = getString(R.string.label_slot_usage, used, ContainerSlot.MAX_SLOTS)
    }

    /** 打开账号：先确保拿到槽位（首次打开时分配，槽位满则 LRU 回收），再启动容器进程 */
    private fun openAccount(account: Account) {
        lifecycleScope.launch {
            when (val outcome = container.slotAllocator.allocateFor(account.id)) {
                is SlotAllocator.Outcome.Ready -> launchContainer(account, outcome.slot)
                is SlotAllocator.Outcome.Recycled -> {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.msg_slot_recycled, outcome.victimRemark),
                        Toast.LENGTH_LONG
                    ).show()
                    launchContainer(account, outcome.slot)
                }
                is SlotAllocator.Outcome.Failure -> {
                    Toast.makeText(
                        requireContext(),
                        outcome.reason.ifBlank { getString(R.string.msg_no_slot) },
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun launchContainer(account: Account, slot: ContainerSlot) {
        val intent = container.containerManager.intentFor(slot.suffix, account.id)
        if (intent == null) {
            Toast.makeText(requireContext(), R.string.msg_no_slot, Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(intent)
    }

    private fun showItemMenu(anchor: View, account: Account) {
        PopupMenu(requireContext(), anchor).apply {
            inflate(R.menu.menu_account_item)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_edit -> {
                        (activity as? AccountListHost)?.openAddAccount(account.id)
                        true
                    }
                    R.id.action_delete -> {
                        confirmDelete(account)
                        true
                    }
                    else -> false
                }
            }
            show()
        }
    }

    private fun confirmDelete(account: Account) {
        android.app.AlertDialog.Builder(requireContext())
            .setMessage(getString(R.string.msg_delete_confirm, account.remark))
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                viewModel.delete(account)
                Toast.makeText(requireContext(), R.string.msg_deleted, Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    override fun onDestroyView() {
        binding.recyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    interface AccountListHost {
        fun openAddAccount(accountId: String?)
    }
}
