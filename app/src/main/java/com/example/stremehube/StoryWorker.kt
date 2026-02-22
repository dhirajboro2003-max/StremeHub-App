package com.example.stremehube

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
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

class StoryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val filePath = inputData.getString("filePath") ?: return@withContext Result.failure()
        val userId = inputData.getString("userId") ?: ""
        val mediaType = inputData.getString("mediaType") ?: "IMAGE"

        try {
            val file = File(filePath)
            if (!file.exists()) return@withContext Result.failure()

            val url = suspendCancellableCoroutine<String?> { continuation ->
                MediaManager.get().upload(filePath)
                    .option("resource_type", "auto")
                    .callback(object : UploadCallback {
                        override fun onSuccess(requestId: String?, resultData: Map<*, *>) {
                            continuation.resume(resultData["secure_url"] as? String)
                        }
                        override fun onError(requestId: String?, error: ErrorInfo?) {
                            continuation.resume(null)
                        }
                        override fun onStart(requestId: String?) {}
                        override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}
                        override fun onReschedule(requestId: String?, error: ErrorInfo?) {
                            continuation.resume(null)
                        }
                    }).dispatch()
            }

            if (url == null) return@withContext Result.failure()

            // Get User Info for Story
            val user = SupabaseManager.client.postgrest["users"].select {
                filter { eq("uid", userId) }
            }.decodeSingle<User>()

            val story = Story(
                id = UUID.randomUUID().toString(),
                userId = userId,
                userName = user.username,
                userProfileImage = user.profileImageUrl,
                mediaUrl = url,
                mediaType = mediaType,
                timestamp = System.currentTimeMillis(),
                expiresAt = System.currentTimeMillis() + (24 * 60 * 60 * 1000)
            )

            SupabaseManager.client.postgrest["stories"].insert(story)
            if (file.exists()) file.delete()
            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }
}
