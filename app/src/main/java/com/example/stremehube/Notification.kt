package com.example.stremehube

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Notification(
    val id: String = "",
    @SerialName("sender_id")
    val senderId: String = "",
    @SerialName("sender_name")
    val senderName: String = "",
    @SerialName("receiver_id")
    val receiverId: String = "",
    @SerialName("post_id")
    val postId: String = "",
    val type: String = "", // "LIKE" or "COMMENT"
    @SerialName("comment_text")
    val commentText: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    @SerialName("is_read")
    val isRead: Boolean = false
)
