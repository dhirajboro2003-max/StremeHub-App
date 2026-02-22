package com.example.stremehube

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class Video(
    val id: String = "",
    val title: String = "",
    @SerialName("video_url")
    val videoUrl: String = "",
    @SerialName("uploader_id")
    val uploaderId: String = "",
    val category: String = "Straight",
    val likes: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)
