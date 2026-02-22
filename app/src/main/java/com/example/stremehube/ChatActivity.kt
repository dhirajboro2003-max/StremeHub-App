package com.example.stremehube

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ActivityChatBinding
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class ChatActivity : AppCompatActivity() {
    private lateinit var binding: ActivityChatBinding
    private lateinit var adapter: ChatAdapter
    private val client = SupabaseManager.client
    private var otherUserId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        otherUserId = intent.getStringExtra("OTHER_USER_ID")
        val otherUserName = intent.getStringExtra("OTHER_USER_NAME") ?: "User"
        val otherUserImage = intent.getStringExtra("OTHER_USER_IMAGE") ?: ""

        binding.tvChatUsername.text = otherUserName
        if (otherUserImage.isNotEmpty()) {
            Glide.with(this).load(otherUserImage).circleCrop().into(binding.ivChatUserImage)
        }

        binding.chatToolbar.setNavigationOnClickListener { finish() }

        val currentUser = client.auth.currentUserOrNull()
        if (currentUser == null || otherUserId == null) {
            finish()
            return
        }

        adapter = ChatAdapter(currentUser.id)
        binding.rvMessages.layoutManager = LinearLayoutManager(this)
        binding.rvMessages.adapter = adapter

        fetchMessages(currentUser.id, otherUserId!!)

        // Create a consistent channel name by sorting user IDs
        val userIds = listOf(currentUser.id, otherUserId!!).sorted()
        val channelName = "${userIds[0]}_${userIds[1]}"
        
        binding.btnAudioCall.setOnClickListener {
            val intent = Intent(this, CallActivity::class.java)
            intent.putExtra("CHANNEL_NAME", channelName)
            intent.putExtra("IS_VIDEO_CALL", false)
            startActivity(intent)
        }
        
        binding.btnVideoCall.setOnClickListener {
            val intent = Intent(this, CallActivity::class.java)
            intent.putExtra("CHANNEL_NAME", channelName)
            intent.putExtra("IS_VIDEO_CALL", true)
            startActivity(intent)
        }

        binding.tvSend.setOnClickListener {
            val text = binding.etMessage.text.toString().trim()
            if (text.isNotEmpty()) {
                sendMessage(currentUser.id, otherUserId!!, text)
            }
        }
    }

    private fun fetchMessages(myId: String, otherId: String) {
        lifecycleScope.launch {
            try {
                val messages = client.postgrest["messages"].select {
                    filter {
                        or {
                            and {
                                eq("sender_id", myId)
                                eq("receiver_id", otherId)
                            }
                            and {
                                eq("sender_id", otherId)
                                eq("receiver_id", myId)
                            }
                        }
                    }
                    order("timestamp", Order.ASCENDING)
                }.decodeList<Message>()

                withContext(Dispatchers.Main) {
                    adapter.setMessages(messages)
                    if (messages.isNotEmpty()) {
                        binding.rvMessages.scrollToPosition(messages.size - 1)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun sendMessage(myId: String, otherId: String, text: String) {
        val message = Message(
            id = UUID.randomUUID().toString(),
            senderId = myId,
            receiverId = otherId,
            text = text,
            timestamp = System.currentTimeMillis()
        )

        lifecycleScope.launch {
            try {
                client.postgrest["messages"].insert(message)
                withContext(Dispatchers.Main) {
                    binding.etMessage.text.clear()
                    fetchMessages(myId, otherId)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChatActivity, "Failed to send", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
