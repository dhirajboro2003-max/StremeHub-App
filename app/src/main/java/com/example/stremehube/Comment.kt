package com.example.stremehube

import kotlinx.serialization.Serializable

@Serializable
data class Comment(
    val id: String = "",
    val video_id: String = "",
    val user_id: String = "",
    val user_name: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
