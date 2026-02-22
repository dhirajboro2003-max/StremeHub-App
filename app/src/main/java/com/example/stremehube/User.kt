package com.example.stremehube

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class User(
    val uid: String = "",
    val name: String = "",
    val username: String = "",
    val email: String = "",
    @SerialName("phone_number")
    val phoneNumber: String = "",
    @SerialName("profile_image_url")
    val profileImageUrl: String = "",
    val followers: List<String> = emptyList(),
    val following: List<String> = emptyList(),
    @SerialName("saved_posts")
    val savedPosts: List<String> = emptyList(),
    @SerialName("is_admin")
    val isAdmin: Boolean = false,
    @SerialName("manual_followers")
    val manualFollowers: Int = 0
)
