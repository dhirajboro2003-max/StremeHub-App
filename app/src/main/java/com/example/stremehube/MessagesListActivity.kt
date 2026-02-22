package com.example.stremehube

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ActivityMessagesListBinding
import com.example.stremehube.databinding.ItemConversationBinding
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MessagesListActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMessagesListBinding
    private val client = SupabaseManager.client

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMessagesListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.messagesToolbar.setNavigationOnClickListener { finish() }

        val currentUser = client.auth.currentUserOrNull()
        if (currentUser != null) {
            fetchConversations(currentUser.id)
        } else {
            finish()
        }
    }

    private fun fetchConversations(userId: String) {
        lifecycleScope.launch {
            try {
                // In a real app, you'd have a 'conversations' table. 
                // For demo, we'll fetch unique users you've messaged or who messaged you.
                // This is a simplified version.
                val messages = client.postgrest["messages"].select {
                    filter {
                        or {
                            eq("sender_id", userId)
                            eq("receiver_id", userId)
                        }
                    }
                    order("timestamp", Order.DESCENDING)
                }.decodeList<Message>()

                val conversations = messages.groupBy { 
                    if (it.senderId == userId) it.receiverId else it.senderId 
                }.map { (otherUserId, msgs) ->
                    val lastMsg = msgs.first()
                    // Fetch user details for the other person
                    val otherUser = client.postgrest["users"].select {
                        filter { eq("uid", otherUserId) }
                    }.decodeSingle<User>()

                    Conversation(
                        id = otherUserId,
                        userId = otherUserId,
                        lastMessage = lastMsg.text,
                        timestamp = lastMsg.timestamp,
                        otherUserName = otherUser.username,
                        otherUserProfileImage = otherUser.profileImageUrl
                    )
                }

                withContext(Dispatchers.Main) {
                    binding.rvConversations.layoutManager = LinearLayoutManager(this@MessagesListActivity)
                    binding.rvConversations.adapter = ConversationAdapter(conversations) { conv ->
                        val intent = Intent(this@MessagesListActivity, ChatActivity::class.java)
                        intent.putExtra("OTHER_USER_ID", conv.userId)
                        intent.putExtra("OTHER_USER_NAME", conv.otherUserName)
                        intent.putExtra("OTHER_USER_IMAGE", conv.otherUserProfileImage)
                        startActivity(intent)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    // If no messages yet, just show empty
                }
            }
        }
    }

    inner class ConversationAdapter(
        private val list: List<Conversation>,
        private val onClick: (Conversation) -> Unit
    ) : RecyclerView.Adapter<ConversationAdapter.ViewHolder>() {

        inner class ViewHolder(val binding: ItemConversationBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(ItemConversationBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = list[position]
            holder.binding.tvUsername.text = item.otherUserName
            holder.binding.tvLastMessage.text = item.lastMessage
            
            if (item.otherUserProfileImage.isNotEmpty()) {
                Glide.with(holder.itemView.context).load(item.otherUserProfileImage).circleCrop().into(holder.binding.ivUserImage)
            }

            holder.itemView.setOnClickListener { onClick(item) }
        }

        override fun getItemCount() = list.size
    }
}
