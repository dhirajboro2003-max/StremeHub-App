package com.example.stremehube

import android.content.Context
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

class UploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    private val notificationId = 101

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val filePath = inputData.getString("filePath") ?: return@withContext Result.failure()
        val title = inputData.getString("title") ?: "Untitled"
        val mediaType = inputData.getString("mediaType") ?: "VIDEO"
        val uploaderId = inputData.getString("uploaderId") ?: ""
        val duration = inputData.getInt("duration", 0)

        setForeground(createForegroundInfo("Preparing upload..."))

        try {
            val file = File(filePath)
            if (!file.exists()) {
                Log.e("UploadWorker", "File does not exist: $filePath")
                return@withContext Result.failure()
            }

            Log.d("UploadWorker", "Starting upload to Cloudinary. Type: $mediaType, Path: $filePath")
            
            val url = suspendCancellableCoroutine<String?> { continuation ->
                val request = MediaManager.get().upload(filePath)
                
                // Explicitly set resource type for reliability
                if (mediaType == "VIDEO") {
                    request.option("resource_type", "video")
                } else {
                    request.option("resource_type", "image")
                }

                request.callback(object : UploadCallback {
                    override fun onStart(requestId: String?) {
                        updateNotification("Uploading $mediaType...", 0)
                    }

                    override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {
                        val progress = if (totalBytes > 0) (bytes.toDouble() / totalBytes * 100).toInt() else 0
                        updateNotification("Uploading $mediaType ($progress%)", progress)
                    }

                    override fun onSuccess(requestId: String?, resultData: Map<*, *>) {
                        val secureUrl = resultData["secure_url"] as? String
                        Log.d("UploadWorker", "Cloudinary Upload Success: $secureUrl")
                        continuation.resume(secureUrl)
                    }

                    override fun onError(requestId: String?, error: ErrorInfo?) {
                        Log.e("UploadWorker", "Cloudinary Error: ${error?.description} (Code: ${error?.code})")
                        continuation.resume(null)
                    }

                    override fun onReschedule(requestId: String?, error: ErrorInfo?) {
                        Log.w("UploadWorker", "Cloudinary Upload Rescheduled")
                        continuation.resume(null)
                    }
                }).dispatch()
            }

            if (url == null) {
                showFinalNotification("Upload Failed", "Cloudinary error. Check connection or file size.")
                return@withContext Result.failure()
            }

            updateNotification("Saving to database...", 95)

            // Save to Supabase
            try {
                val postId = UUID.randomUUID().toString()
                val post = Post(
                    id = postId,
                    title = title,
                    mediaUrl = url,
                    mediaType = mediaType,
                    uploaderId = uploaderId,
                    category = "General",
                    duration = duration,
                    timestamp = System.currentTimeMillis()
                )

                SupabaseManager.client.postgrest["posts"].insert(post)
                Log.d("UploadWorker", "Supabase Insert Success for Post ID: $postId")
                
                // AI Engagement Boost
                try {
                    AIEngagementManager.boostPost(postId)
                } catch (e: Exception) {
                    Log.e("UploadWorker", "AI Boost failed, but post was uploaded: ${e.message}")
                }

            } catch (e: Exception) {
                Log.e("UploadWorker", "Supabase Error: ${e.message}")
                showFinalNotification("Database Error", "Media uploaded, but could not save post info.")
                return@withContext Result.failure()
            }

            // Cleanup
            if (file.exists()) file.delete()

            showFinalNotification("Upload Successful", "Your $mediaType has been posted!")
            Result.success()
        } catch (e: Exception) {
            Log.e("UploadWorker", "Unexpected Error: ${e.message}")
            showFinalNotification("Upload Failed", "An unexpected error occurred.")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    private fun createForegroundInfo(progressText: String): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, "upload_channel")
            .setContentTitle("Streme Hub Upload")
            .setTicker("Streme Hub Upload")
            .setContentText(progressText)
            .setSmallIcon(android.R.drawable.stat_sys_upload) 
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, 0, true)
            .build()
        return ForegroundInfo(notificationId, notification)
    }

    private fun updateNotification(text: String, progress: Int) {
        val notification = NotificationCompat.Builder(applicationContext, "upload_channel")
            .setContentTitle("Uploading to Streme Hub")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, progress, false)
            .build()
        notificationManager.notify(notificationId, notification)
    }

    private fun showFinalNotification(title: String, text: String) {
        val notification = NotificationCompat.Builder(applicationContext, "upload_channel")
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(notificationId + 1, notification)
    }
}
