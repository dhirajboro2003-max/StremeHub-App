package com.example.stremehube

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.stremehube.databinding.ActivityPostDetailBinding
import io.github.jan.supabase.auth.auth

class PostDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPostDetailBinding
    private val ADMIN_EMAIL = "dhirajboro2003@gmail.com"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPostDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.detailToolbar.setNavigationOnClickListener { finish() }

        // Get the list of posts and initial position
        val posts = ProfileActivity.currentPosts
        val initialPosition = intent.getIntExtra("POSITION", 0)

        if (posts.isNotEmpty()) {
            val adapter = PostAdapter(posts.toMutableList())
            binding.rvPostDetail.layoutManager = LinearLayoutManager(this)
            binding.rvPostDetail.adapter = adapter
            binding.rvPostDetail.scrollToPosition(initialPosition)
        }
    }

    override fun onPause() {
        super.onPause()
        // Stop video playback when leaving detail screen
        PostAdapter.releaseAll()
    }

    override fun onStop() {
        super.onStop()
        PostAdapter.releaseAll()
    }
}
