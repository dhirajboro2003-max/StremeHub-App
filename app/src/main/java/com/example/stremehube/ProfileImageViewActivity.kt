package com.example.stremehube

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ActivityProfileImageViewBinding

class ProfileImageViewActivity : AppCompatActivity() {
    private lateinit var binding: ActivityProfileImageViewBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileImageViewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val imageUrl = intent.getStringExtra("IMAGE_URL") ?: ""
        if (imageUrl.isNotEmpty()) {
            Glide.with(this).load(imageUrl).into(binding.ivFullProfileImage)
        }

        binding.btnClose.setOnClickListener {
            finish()
        }
    }
}
