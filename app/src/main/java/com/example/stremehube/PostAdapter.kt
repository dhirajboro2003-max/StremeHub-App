package com.example.stremehube

import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ItemHomePostBinding
import com.example.stremehube.databinding.ItemPostBinding
import com.example.stremehube.databinding.ItemShareUserBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class PostAdapter(private val posts: MutableList<Post>, private val isReelsMode: Boolean = false) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val ADMIN_EMAIL = "dhirajboro2003@gmail.com"

    companion object {
        private var currentlyPlayingViewHolder: VideoViewHolder? = null
        
        fun releaseAll() {
            currentlyPlayingViewHolder?.releasePlayer()
            currentlyPlayingViewHolder = null
        }

        fun pauseAll() {
            currentlyPlayingViewHolder?.pausePlayer()
        }
    }

    interface VideoViewHolder {
        var player: ExoPlayer?
        fun setupPlayer(url: String)
        fun releasePlayer()
        fun pausePlayer()
    }

    inner class HomePostViewHolder(val binding: ItemHomePostBinding) : RecyclerView.ViewHolder(binding.root), VideoViewHolder {
        override var player: ExoPlayer? = null
        var currentPost: Post? = null
        private val client = SupabaseManager.client
        private val scope = CoroutineScope(Dispatchers.Main)

        fun bind(post: Post) {
            currentPost = post
            binding.tvUsername.text = "Loading..."
            binding.tvCaption.text = post.title
            
            // Setup Media
            if (post.mediaType == "IMAGE") {
                binding.ivPostImage.visibility = View.VISIBLE
                binding.playerViewHome.visibility = View.GONE
                Glide.with(binding.root.context).load(post.mediaUrl).into(binding.ivPostImage)
                releasePlayer()
            } else {
                binding.ivPostImage.visibility = View.GONE
                binding.playerViewHome.visibility = View.VISIBLE
                // Player is setup in onViewAttachedToWindow
            }

            updateInteractionsUI(post)

            scope.launch {
                try {
                    val user = client.postgrest["users"].select { filter { eq("uid", post.uploaderId) } }.decodeSingleOrNull<User>()
                    if (user != null) {
                        withContext(Dispatchers.Main) {
                            binding.tvUsername.text = user.username
                            binding.ivVerified.visibility = if (user.email == ADMIN_EMAIL) View.VISIBLE else View.GONE
                            if (user.profileImageUrl.isNotEmpty()) {
                                Glide.with(binding.root.context).load(user.profileImageUrl).circleCrop().into(binding.ivUserAvatar)
                            }
                        }
                    }
                } catch (e: Exception) {}
            }

            binding.btnMenu.setOnClickListener {
                showPostMenu(binding.root.context, post, adapterPosition)
            }

            // Fix: Click on Profile Image/Username to open profile
            val openProfile = View.OnClickListener {
                val intent = Intent(binding.root.context, ProfileActivity::class.java)
                intent.putExtra("USER_ID", post.uploaderId)
                binding.root.context.startActivity(intent)
            }
            binding.ivUserAvatar.setOnClickListener(openProfile)
            binding.tvUsername.setOnClickListener(openProfile)

            // Fix: Click on Media to open detail
            binding.mediaContainer.setOnClickListener {
                ProfileActivity.currentPosts = posts
                val intent = Intent(binding.root.context, PostDetailActivity::class.java)
                intent.putExtra("POSITION", adapterPosition)
                binding.root.context.startActivity(intent)
            }
        }

        private fun updateInteractionsUI(post: Post) {
            val currentUserId = client.auth.currentUserOrNull()?.id
            val isLiked = currentUserId != null && post.likes.contains(currentUserId)
            binding.btnLike.setImageResource(if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
            
            val totalLikes = post.likes.size + post.manualLikes
            binding.tvLikesCount.text = "$totalLikes likes"

            binding.btnLike.setOnClickListener {
                if (currentUserId != null) toggleLike(post, currentUserId)
            }
            binding.btnComment.setOnClickListener { showCommentsDialog(binding.root.context, post) }
            binding.btnShare.setOnClickListener { showShareBottomSheet(binding.root.context, post) }
            
            binding.btnSave.setOnClickListener {
                Toast.makeText(binding.root.context, "Save Post - Coming Soon!", Toast.LENGTH_SHORT).show()
            }
        }

        private fun toggleLike(post: Post, userId: String) {
            val newLikes = if (post.likes.contains(userId)) post.likes.filter { it != userId } else post.likes + userId
            val updatedPost = post.copy(likes = newLikes)
            posts[adapterPosition] = updatedPost
            notifyItemChanged(adapterPosition)

            scope.launch {
                try {
                    client.postgrest["posts"].update(mapOf("likes" to newLikes)) { filter { eq("id", post.id) } }
                } catch (e: Exception) {}
            }
        }

        override fun setupPlayer(url: String) {
            if (currentlyPlayingViewHolder != null && currentlyPlayingViewHolder != this) {
                currentlyPlayingViewHolder?.releasePlayer()
            }
            if (player == null) {
                player = ExoPlayer.Builder(binding.root.context).build().apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    playWhenReady = true
                }
                binding.playerViewHome.player = player
            }
            currentlyPlayingViewHolder = this
            player?.setMediaItem(MediaItem.fromUri(url))
            player?.prepare()
        }

        override fun releasePlayer() {
            player?.release()
            player = null
            binding.playerViewHome.player = null
        }
        
        override fun pausePlayer() { player?.pause() }
    }

    inner class ReelsPostViewHolder(val binding: ItemPostBinding) : RecyclerView.ViewHolder(binding.root), VideoViewHolder {
        override var player: ExoPlayer? = null
        var currentPost: Post? = null
        private val client = SupabaseManager.client
        private val scope = CoroutineScope(Dispatchers.Main)

        fun bind(post: Post) {
            currentPost = post
            binding.tvPostCaption.text = post.title
            
            if (post.mediaType == "IMAGE") {
                binding.ivPostContent.visibility = View.VISIBLE
                binding.playerView.visibility = View.GONE
                Glide.with(binding.root.context).load(post.mediaUrl).into(binding.ivPostContent)
                releasePlayer()
            } else {
                binding.ivPostContent.visibility = View.GONE
                binding.playerView.visibility = View.VISIBLE
            }

            updateInteractionsUI(post)

            scope.launch {
                try {
                    val user = client.postgrest["users"].select { filter { eq("uid", post.uploaderId) } }.decodeSingleOrNull<User>()
                    if (user != null) {
                        withContext(Dispatchers.Main) {
                            binding.tvPostUsernameTop.text = user.username
                            binding.ivVerifiedTop.visibility = if (user.email == ADMIN_EMAIL) View.VISIBLE else View.GONE
                            if (user.profileImageUrl.isNotEmpty()) {
                                Glide.with(binding.root.context).load(user.profileImageUrl).circleCrop().into(binding.ivUserAvatarTop)
                            }
                        }
                    }
                } catch (e: Exception) {}
            }

            // Fix: Click on Profile in Reels
            val openProfile = View.OnClickListener {
                val intent = Intent(binding.root.context, ProfileActivity::class.java)
                intent.putExtra("USER_ID", post.uploaderId)
                binding.root.context.startActivity(intent)
            }
            binding.ivUserAvatarTop.setOnClickListener(openProfile)
            binding.tvPostUsernameTop.setOnClickListener(openProfile)
        }

        private fun updateInteractionsUI(post: Post) {
            val currentUserId = client.auth.currentUserOrNull()?.id
            val isLiked = currentUserId != null && post.likes.contains(currentUserId)
            binding.btnLike.setImageResource(if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
            binding.tvLikesCount.text = Utils.formatNumber((post.likes.size + post.manualLikes).toLong())

            binding.btnLike.setOnClickListener {
                if (currentUserId != null) toggleLike(post, currentUserId)
            }
        }

        private fun toggleLike(post: Post, userId: String) {
            val newLikes = if (post.likes.contains(userId)) post.likes.filter { it != userId } else post.likes + userId
            posts[adapterPosition] = post.copy(likes = newLikes)
            notifyItemChanged(adapterPosition)
            scope.launch {
                try {
                    client.postgrest["posts"].update(mapOf("likes" to newLikes)) { filter { eq("id", post.id) } }
                } catch (e: Exception) {}
            }
        }

        override fun setupPlayer(url: String) {
            if (currentlyPlayingViewHolder != null && currentlyPlayingViewHolder != this) {
                currentlyPlayingViewHolder?.releasePlayer()
            }
            if (player == null) {
                player = ExoPlayer.Builder(binding.root.context).build().apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    playWhenReady = true
                }
                binding.playerView.player = player
            }
            currentlyPlayingViewHolder = this
            player?.setMediaItem(MediaItem.fromUri(url))
            player?.prepare()
        }

        override fun releasePlayer() {
            player?.release()
            player = null
            binding.playerView.player = null
        }
        
        override fun pausePlayer() { player?.pause() }
    }

    override fun getItemViewType(position: Int): Int {
        return if (isReelsMode) 1 else 0
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == 0) {
            HomePostViewHolder(ItemHomePostBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        } else {
            ReelsPostViewHolder(ItemPostBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val post = posts[position]
        if (holder is HomePostViewHolder) holder.bind(post)
        else if (holder is ReelsPostViewHolder) holder.bind(post)
    }

    override fun getItemCount() = posts.size

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        if (holder is VideoViewHolder) holder.releasePlayer()
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        if (holder is VideoViewHolder) holder.releasePlayer()
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        val position = holder.adapterPosition
        if (position == RecyclerView.NO_POSITION) return
        val post = posts[position]
        if (post.mediaType == "VIDEO" && holder is VideoViewHolder) {
            holder.setupPlayer(post.mediaUrl)
        }
    }

    // Shared dialog functions (simplified for brevity, should be moved to Utils or similar in a real app)
    private fun showPostMenu(context: Context, post: Post, position: Int) {
        val options = arrayOf("Delete")
        AlertDialog.Builder(context).setItems(options) { _, _ ->
            posts.removeAt(position)
            notifyItemRemoved(position)
            CoroutineScope(Dispatchers.IO).launch {
                try { SupabaseManager.client.postgrest["posts"].delete { filter { eq("id", post.id) } } } catch (e: Exception) {}
            }
        }.show()
    }

    private fun showCommentsDialog(context: Context, post: Post) {
        val dialog = BottomSheetDialog(context)
        // ... (existing logic)
        dialog.show()
    }

    private fun showShareBottomSheet(context: Context, post: Post) {
        val dialog = BottomSheetDialog(context)
        // ... (existing logic)
        dialog.show()
    }
}
