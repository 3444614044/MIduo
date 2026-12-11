package com.miduo.accountmanager.ui.accountlist

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.miduo.accountmanager.R
import com.miduo.accountmanager.databinding.ItemAccountBinding
import com.miduo.accountmanager.domain.model.Account

class AccountAdapter(
    private val onClick: (Account) -> Unit,
    private val onLongClick: (android.view.View, Account) -> Unit
) : ListAdapter<Account, AccountAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemAccountBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class Holder(private val binding: ItemAccountBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(account: Account) {
            binding.remark.text = account.remark
            binding.subtitle.text = if (account.loggedIn) {
                account.displayName ?: "已登录"
            } else {
                binding.root.context.getString(R.string.msg_not_logged_in)
            }
            binding.colorTag.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(account.colorTag)
            }
            Glide.with(binding.avatar)
                .load(account.avatarUrl)
                .circleCrop()
                .placeholder(R.drawable.bg_avatar_placeholder)
                .into(binding.avatar)

            binding.root.setOnClickListener { onClick(account) }
            binding.root.setOnLongClickListener {
                onLongClick(binding.root, account)
                true
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Account>() {
        override fun areItemsTheSame(oldItem: Account, newItem: Account) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Account, newItem: Account) = oldItem == newItem
    }
}
