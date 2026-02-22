package com.example.stremehube

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppConfig(
    @SerialName("latest_version")
    val latestVersion: Int = 1,
    @SerialName("update_url")
    val updateUrl: String = "",
    @SerialName("release_date")
    val releaseDate: Long = 0L
)
