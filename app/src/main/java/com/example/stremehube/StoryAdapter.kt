package com.example.stremehube

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ItemStoryBinding

class StoryAdapter(
    private val stories: List<StoryItem>,
    private val onStoryClick: (StoryItem) -> Unit,
    private val onAddStoryClick: () -> Unit
) : RecyclerView.Adapter<StoryAdapter.StoryViewHolder>() {

    data class StoryItem(
        val userId: String,
        val username: String,
        val profileImage: String,
        val hasStory: Boolean,
        val isMe: Boolean = false
    )

    class StoryViewHolder(val binding: ItemStoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StoryViewHolder {
        val binding = ItemStoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return StoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: StoryViewHolder, position: Int) {
        val item = stories[position]
        
        holder.binding.tvStoryUsername.text = if (item.isMe) "Your story" else item.username
        
        if (item.profileImage.isNotEmpty()) {
            Glide.with(holder.binding.root.context)
                .load(item.profileImage)
                .circleCrop()
                .into(holder.binding.ivStoryUser)
        } else {
            holder.binding.ivStoryUser.setImageResource(android.R.drawable.ic_menu_myplaces)
        }

        // Show gradient ring only if they have an active story
        holder.binding.storyRing.visibility = if (item.hasStory && !item.isMe) View.VISIBLE else View.GONE
        
        // Show blue plus icon only for "Me" if no story or just as a way to add
        holder.binding.btnAddStory.visibility = if (item.isMe) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener {
            if (item.isMe && !item.hasStory) {
                onAddStoryClick()
            } else {
                onStoryClick(item)
            }
        }
        
        holder.binding.btnAddStory.setOnClickListener {
            onAddStoryClick()
        }
    }

    override fun getItemCount() = stories.size
}
