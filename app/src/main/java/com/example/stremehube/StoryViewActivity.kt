package com.example.stremehube

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ActivityStoryViewBinding
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StoryViewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStoryViewBinding
    private var exoPlayer: ExoPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStoryViewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val userId = intent.getStringExtra("USER_ID") ?: ""
        if (userId.isEmpty()) {
            finish()
            return
        }

        binding.btnCloseStory.setOnClickListener { finish() }

        loadStories(userId)
    }

    private fun loadStories(userId: String) {
        scope.launch {
            try {
                val stories = SupabaseManager.client.postgrest["stories"].select {
                    filter {
                        eq("user_id", userId)
                        gt("expires_at", System.currentTimeMillis())
                    }
                }.decodeList<Story>()

                if (stories.isNotEmpty()) {
                    showStory(stories[0])
                } else {
                    finish()
                }
            } catch (e: Exception) {
                finish()
            }
        }
    }

    private fun showStory(story: Story) {
        binding.tvStoryUsername.text = story.userName
        if (story.userProfileImage.isNotEmpty()) {
            Glide.with(this).load(story.userProfileImage).circleCrop().into(binding.ivStoryUserAvatar)
        }

        if (story.mediaType == "VIDEO") {
            binding.ivStoryMedia.visibility = View.GONE
            binding.playerViewStory.visibility = View.VISIBLE
            setupPlayer(story.mediaUrl)
        } else {
            binding.ivStoryMedia.visibility = View.VISIBLE
            binding.playerViewStory.visibility = View.GONE
            Glide.with(this).load(story.mediaUrl).into(binding.ivStoryMedia)
            
            // Auto close after 5 seconds for images
            handler.postDelayed({ finish() }, 5000)
        }
    }

    private fun setupPlayer(url: String) {
        exoPlayer = ExoPlayer.Builder(this).build()
        binding.playerViewStory.player = exoPlayer
        val mediaItem = MediaItem.fromUri(url)
        exoPlayer?.setMediaItem(mediaItem)
        exoPlayer?.prepare()
        exoPlayer?.play()

        exoPlayer?.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    finish()
                }
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        exoPlayer?.release()
        handler.removeCallbacksAndMessages(null)
    }
}
