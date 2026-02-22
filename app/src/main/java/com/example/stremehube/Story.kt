package com.example.stremehube

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Story(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("user_name")
    val userName: String = "",
    @SerialName("user_profile_image")
    val userProfileImage: String = "",
    @SerialName("media_url")
    val mediaUrl: String = "",
    @SerialName("media_type")
    val mediaType: String = "IMAGE", // "IMAGE" or "VIDEO"
    val timestamp: Long = System.currentTimeMillis(),
    @SerialName("expires_at")
    val expiresAt: Long = System.currentTimeMillis() + (24 * 60 * 60 * 1000) // 24 hours
)
