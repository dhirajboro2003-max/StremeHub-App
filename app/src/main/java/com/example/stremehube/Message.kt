package com.example.stremehube

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: String = "",
    @SerialName("sender_id")
    val senderId: String = "",
    @SerialName("receiver_id")
    val receiverId: String = "",
    val text: String = "",
    @SerialName("media_url")
    val mediaUrl: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    @SerialName("is_read")
    val isRead: Boolean = false
)

@Serializable
data class Conversation(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "", // The other user
    @SerialName("last_message")
    val lastMessage: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    @SerialName("unread_count")
    val unreadCount: Int = 0,
    // Extra fields for UI convenience
    @SerialName("other_user_name")
    val otherUserName: String = "",
    @SerialName("other_user_image")
    val otherUserProfileImage: String = ""
)
