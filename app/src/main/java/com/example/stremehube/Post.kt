package com.example.stremehube

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class Post(
    val id: String = "",
    val title: String = "",
    @SerialName("media_url")
    val mediaUrl: String = "",
    @SerialName("media_type")
    val mediaType: String = "VIDEO", // "IMAGE" or "VIDEO"
    @SerialName("uploader_id")
    val uploaderId: String = "",
    val category: String = "General",
    val likes: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    @SerialName("is_deleted")
    val isDeleted: Boolean = false,
    @SerialName("deletion_reason")
    val deletionReason: String? = null,
    val duration: Int = 0, // Video duration in seconds
    @SerialName("manual_likes")
    val manualLikes: Int = 0
)
