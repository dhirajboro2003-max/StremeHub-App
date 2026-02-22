package com.example.stremehube

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ItemNotificationBinding
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class NotificationAdapter(private val notifications: List<Notification>) : RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {

    private val ADMIN_EMAIL = "dhirajboro2003@gmail.com"

    class NotificationViewHolder(val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {
        val binding = ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NotificationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
        val notification = notifications[position]
        
        val text = when (notification.type) {
            "LIKE" -> "${notification.senderName} liked your post."
            "COMMENT" -> "${notification.senderName} commented: ${notification.commentText}"
            "UPDATE" -> notification.commentText ?: "A new update is available!"
            else -> ""
        }
        
        holder.binding.tvNotificationText.text = text
        
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        holder.binding.tvNotificationTime.text = sdf.format(Date(notification.timestamp))

        // Handle profile picture and verified tick
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val user = withContext(Dispatchers.IO) {
                    SupabaseManager.client.postgrest["users"].select {
                        filter { eq("uid", notification.senderId) }
                    }.decodeSingleOrNull<User>()
                }

                if (user != null) {
                    if (user.profileImageUrl.isNotEmpty()) {
                        Glide.with(holder.itemView.context)
                            .load(user.profileImageUrl)
                            .circleCrop()
                            .into(holder.binding.ivNotificationSender)
                    } else {
                        holder.binding.ivNotificationSender.setImageResource(android.R.drawable.ic_menu_myplaces)
                    }

                    holder.binding.ivVerified.visibility = if (user.email == ADMIN_EMAIL) View.VISIBLE else View.GONE
                }
            } catch (e: Exception) {}
        }

        holder.itemView.setOnClickListener {
            if (notification.type == "UPDATE") {
                // For updates, maybe navigate to app download link or refresh check
            } else if (notification.postId.isNotEmpty()) {
                // Navigate to post detail (Need to implement based on your project structure)
            }
        }
    }

    override fun getItemCount() = notifications.size
}
