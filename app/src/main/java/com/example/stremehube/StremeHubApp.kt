package com.example.stremehube

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.cloudinary.android.MediaManager

class StremeHubApp : Application() {
    override fun onCreate() {
        super.onCreate()
        
        createNotificationChannel()

        // Initialize Cloudinary with your credentials
        val config = mapOf(
            "cloud_name" to "dszr1kg8d",
            "api_key" to "678763613413372",
            "api_secret" to "SH6cp9Xe-gc1-Wi11mU6qgjWlMw",
            "secure" to true
        )
        MediaManager.init(this, config)

        // Initialize Supabase
        SupabaseManager.client
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Upload Channel"
            val descriptionText = "Shows progress of media uploads"
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel("upload_channel", name, importance).apply {
                description = descriptionText
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
}
