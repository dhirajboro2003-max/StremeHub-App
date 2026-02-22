package com.example.stremehube

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.stremehube.databinding.ItemVideoBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class VideoAdapter(private val videos: List<Video>) : RecyclerView.Adapter<VideoAdapter.VideoViewHolder>() {

    private val ADMIN_EMAIL = "dhirajboro2003@gmail.com"

    class VideoViewHolder(val binding: ItemVideoBinding) : RecyclerView.ViewHolder(binding.root) {
        var player: ExoPlayer? = null
        private val client = SupabaseManager.client
        private val scope = CoroutineScope(Dispatchers.Main)

        fun bind(video: Video, isAdmin: Boolean) {
            binding.tvVideoTitle.text = video.title
            binding.chipCategory.text = video.category
            binding.tvLikesCount.text = video.likes.size.toString()

            val currentUserId = client.auth.currentUserOrNull()?.id
            if (currentUserId != null && video.likes.contains(currentUserId)) {
                binding.btnLike.setImageResource(android.R.drawable.btn_star_big_on)
            } else {
                binding.btnLike.setImageResource(android.R.drawable.btn_star_big_off)
            }

            binding.btnLike.setOnClickListener {
                if (currentUserId == null) {
                    Toast.makeText(binding.root.context, "Please login to like", Toast.LENGTH_SHORT).show()
                } else {
                    toggleLike(video, currentUserId)
                }
            }

            binding.btnComment.setOnClickListener {
                showCommentsDialog(binding.root.context, video)
            }
            
            when (video.category) {
                "Straight" -> binding.chipCategory.setChipBackgroundColorResource(android.R.color.holo_blue_dark)
                "Gay" -> binding.chipCategory.setChipBackgroundColorResource(android.R.color.holo_purple)
                "Lesbian" -> binding.chipCategory.setChipBackgroundColorResource(android.R.color.holo_red_dark)
                else -> binding.chipCategory.setChipBackgroundColorResource(android.R.color.darker_gray)
            }

            binding.tvVideoTitle.setOnClickListener {
                val intent = Intent(binding.root.context, ProfileActivity::class.java)
                intent.putExtra("USER_ID", video.uploaderId)
                binding.root.context.startActivity(intent)
            }

            if (isAdmin) {
                binding.btnDelete.visibility = View.VISIBLE
                binding.btnDelete.setOnClickListener { showDeleteConfirmation(binding.root.context, video) }
            } else {
                binding.btnDelete.visibility = View.GONE
            }
            
            player?.release()
            player = ExoPlayer.Builder(binding.root.context).build()
            binding.playerView.player = player
            player?.setMediaItem(MediaItem.fromUri(video.videoUrl))
            player?.prepare()

            binding.btnDownload.setOnClickListener {
                if (client.auth.currentUserOrNull() != null) {
                    downloadVideo(binding.root.context, video.videoUrl, video.title)
                } else {
                    Toast.makeText(binding.root.context, "Please login to download", Toast.LENGTH_SHORT).show()
                }
            }
        }

        private fun toggleLike(video: Video, userId: String) {
            scope.launch {
                try {
                    val newLikes = if (video.likes.contains(userId)) {
                        video.likes.filter { it != userId }
                    } else {
                        video.likes + userId
                    }
                    client.postgrest["videos"].update(mapOf("likes" to newLikes)) {
                        filter { eq("id", video.id) }
                    }
                } catch (e: Exception) {}
            }
        }

        private fun showCommentsDialog(context: Context, video: Video) {
            val dialog = BottomSheetDialog(context)
            val view = LayoutInflater.from(context).inflate(R.layout.dialog_comments, null)
            dialog.setContentView(view)

            val rvComments = view.findViewById<RecyclerView>(R.id.rvComments)
            val etComment = view.findViewById<EditText>(R.id.etComment)
            val btnSend = view.findViewById<View>(R.id.btnSendComment)

            val commentList = mutableListOf<Comment>()
            val adapter = CommentAdapter(commentList)
            rvComments.layoutManager = LinearLayoutManager(context)
            rvComments.adapter = adapter

            scope.launch {
                try {
                    val comments = client.postgrest["comments"].select {
                        filter { eq("video_id", video.id) }
                    }.decodeList<Comment>()
                    commentList.clear()
                    commentList.addAll(comments)
                    adapter.notifyDataSetChanged()
                } catch (e: Exception) {}
            }

            btnSend.setOnClickListener {
                val text = etComment.text.toString()
                val user = client.auth.currentUserOrNull()
                if (user == null) {
                    Toast.makeText(context, "Login to comment", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (text.isNotEmpty()) {
                    scope.launch {
                        try {
                            val comment = Comment(
                                video_id = video.id,
                                user_id = user.id,
                                user_name = user.email ?: "User",
                                text = text,
                                timestamp = System.currentTimeMillis()
                            )
                            client.postgrest["comments"].insert(comment)
                            etComment.text.clear()
                        } catch (e: Exception) {}
                    }
                }
            }
            dialog.show()
        }

        private fun showDeleteConfirmation(context: Context, video: Video) {
            AlertDialog.Builder(context)
                .setTitle("Delete Video")
                .setMessage("Are you sure?")
                .setPositiveButton("Delete") { _, _ ->
                    scope.launch {
                        try {
                            client.postgrest["videos"].delete { filter { eq("id", video.id) } }
                        } catch (e: Exception) {}
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        
        private fun downloadVideo(context: Context, url: String, title: String) {
            try {
                val request = DownloadManager.Request(Uri.parse(url))
                    .setTitle(title)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "$title.mp4")
                (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            } catch (e: Exception) { }
        }
        
        fun releasePlayer() {
            player?.release()
            player = null
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val binding = ItemVideoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VideoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        val isAdmin = SupabaseManager.client.auth.currentUserOrNull()?.email == ADMIN_EMAIL
        holder.bind(videos[position], isAdmin)
    }

    override fun getItemCount() = videos.size
    
    override fun onViewRecycled(holder: VideoViewHolder) {
        super.onViewRecycled(holder)
        holder.releasePlayer()
    }
}
