package com.example.stremehube

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ItemProfilePostBinding

class ProfileGridAdapter(
    private val posts: List<Post>,
    private val onPostClick: (Int) -> Unit
) : RecyclerView.Adapter<ProfileGridAdapter.GridViewHolder>() {

    class GridViewHolder(val binding: ItemProfilePostBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GridViewHolder {
        val binding = ItemProfilePostBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return GridViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GridViewHolder, position: Int) {
        val post = posts[position]
        
        // Use Glide to load the image/video thumbnail
        Glide.with(holder.binding.root.context)
            .load(post.mediaUrl)
            .centerCrop()
            .into(holder.binding.ivGridMedia)

        holder.binding.ivVideoIcon.visibility = if (post.mediaType == "VIDEO") View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener {
            onPostClick(position)
        }
    }

    override fun getItemCount() = posts.size
}
