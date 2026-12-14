package com.campusconnect.app.ui.chat

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.databinding.ItemChatBinding
import com.campusconnect.app.ui.common.ImageLoader

/** Inbox rows. Unread conversations have a bold name and a count. */
class ChatListAdapter(
    private val myUid: String,
    private val onClick: (Chat) -> Unit
) : ListAdapter<Chat, ChatListAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemChatBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val chat = getItem(position)
        val binding = holder.binding
        val context = binding.root.context
        val name = chat.otherName(myUid).ifBlank { context.getString(R.string.chat_unknown_user) }
        val unread = chat.unreadFor(myUid)
        val preview = if (chat.lastSenderUid == myUid) context.getString(R.string.chat_you_prefix, chat.lastMessage)
        else chat.lastMessage
        val time = ChatUi.inboxTime(context, chat.lastMessageAt)

        ImageLoader.loadBase64(binding.imageThumb, "chat/${chat.id}", chat.contextThumb, R.drawable.placeholder_photo)
        binding.textName.text = name
        binding.textName.setTypeface(null, if (unread > 0) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        binding.textItem.text = chat.contextTitle
        binding.textPreview.text = preview
        binding.textTime.text = time
        binding.textUnread.isVisible = unread > 0
        binding.textUnread.text = if (unread > 99) "99+" else unread.toString()

        val unreadText = if (unread > 0) context.resources.getQuantityString(R.plurals.cd_unread_messages, unread, unread)
        else context.getString(R.string.cd_no_unread)
        binding.row.contentDescription =
            context.getString(R.string.cd_chat_row, name, chat.contextTitle, preview.trimEnd('.', ' '), unreadText)
        binding.row.setOnClickListener { onClick(chat) }
    }

    private object Diff : DiffUtil.ItemCallback<Chat>() {
        override fun areItemsTheSame(oldItem: Chat, newItem: Chat) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Chat, newItem: Chat) = oldItem == newItem
    }
}
