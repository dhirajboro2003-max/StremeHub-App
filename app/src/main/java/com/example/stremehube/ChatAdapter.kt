package com.example.stremehube

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.stremehube.databinding.ItemChatMessageBinding

class ChatAdapter(private val currentUserId: String) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    private val messages = mutableListOf<Message>()

    fun setMessages(newMessages: List<Message>) {
        messages.clear()
        messages.addAll(newMessages)
        notifyDataSetChanged()
    }

    class ChatViewHolder(val binding: ItemChatMessageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val binding = ItemChatMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ChatViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val message = messages[position]
        val isMe = message.senderId == currentUserId

        if (isMe) {
            holder.binding.llMessageMe.visibility = View.VISIBLE
            holder.binding.llMessageOther.visibility = View.GONE
            holder.binding.tvMessageMe.text = message.text
        } else {
            holder.binding.llMessageMe.visibility = View.GONE
            holder.binding.llMessageOther.visibility = View.VISIBLE
            holder.binding.tvMessageOther.text = message.text
        }
    }

    override fun getItemCount() = messages.size
}
