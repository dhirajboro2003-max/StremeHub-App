package com.example.stremehube

import android.app.Activity
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.stremehube.databinding.ActivityUploadBinding
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class UploadActivity : AppCompatActivity() {
    private lateinit var binding: ActivityUploadBinding
    private var mediaUri: Uri? = null
    private var mediaType: String = "VIDEO"
    private var videoDuration: Int = 0
    private var maxAllowedDuration: Int = 95
    private var isStory: Boolean = false

    private val selectMediaLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            mediaUri = result.data?.data
            if (mediaUri != null) {
                val type = contentResolver.getType(mediaUri!!)
                if (type?.contains("video") == true) {
                    mediaType = "VIDEO"
                    val duration = getVideoDuration(mediaUri!!)
                    videoDuration = (duration / 1000).toInt()
                    
                    if (videoDuration > maxAllowedDuration) {
                        Toast.makeText(this, "Video too long! Max $maxAllowedDuration seconds allowed.", Toast.LENGTH_LONG).show()
                        mediaUri = null
                        binding.btnSelectMedia.text = "Select Video"
                    } else {
                        binding.btnSelectMedia.text = "Video Selected ($videoDuration seconds)"
                    }
                } else {
                    mediaType = "IMAGE"
                    videoDuration = 0
                    binding.btnSelectMedia.text = "Image Selected"
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUploadBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isStory = intent.getBooleanExtra("IS_STORY", false)
        maxAllowedDuration = intent.getIntExtra("MAX_DURATION", if (isStory) 30 else 95)
        
        if (isStory) {
            binding.btnUpload.text = "Share to Story"
            binding.etVideoTitle.visibility = View.GONE
            binding.btnSelectMedia.text = "Select Photo or Video for Story"
        } else {
            when(maxAllowedDuration) {
                30 -> binding.btnSelectMedia.text = "Select 30s Reel"
                60 -> binding.btnSelectMedia.text = "Select 60s Reel"
                else -> binding.btnSelectMedia.text = "Select Photo or Video"
            }
        }

        binding.spinnerCategory.visibility = View.GONE

        binding.btnSelectMedia.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK)
            intent.type = "*/*"
            intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            selectMediaLauncher.launch(intent)
        }

        binding.btnUpload.setOnClickListener {
            if (mediaUri == null) {
                Toast.makeText(this, "Please select media first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            binding.btnUpload.isEnabled = false
            binding.btnUpload.text = "Preparing..."
            
            if (isStory) startStoryUpload() else startBackgroundUpload()
        }
    }

    private fun startStoryUpload() {
        val user = SupabaseManager.client.auth.currentUserOrNull()
        if (user == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show()
            binding.btnUpload.isEnabled = true
            return
        }

        lifecycleScope.launch {
            val localFile = withContext(Dispatchers.IO) { createTempFileFromUri(mediaUri!!) }
            if (localFile == null) {
                Toast.makeText(this@UploadActivity, "Failed to process file", Toast.LENGTH_SHORT).show()
                binding.btnUpload.isEnabled = true
                binding.btnUpload.text = "Share to Story"
                return@launch
            }

            val uploadData = Data.Builder()
                .putString("filePath", localFile.absolutePath)
                .putString("userId", user.id)
                .putString("mediaType", mediaType)
                .build()

            val storyWorkRequest = OneTimeWorkRequestBuilder<StoryWorker>()
                .setInputData(uploadData)
                .build()

            WorkManager.getInstance(applicationContext).enqueue(storyWorkRequest)
            Toast.makeText(this@UploadActivity, "Uploading story in background...", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun startBackgroundUpload() {
        val title = binding.etVideoTitle.text.toString().trim()
        val user = SupabaseManager.client.auth.currentUserOrNull()

        if (title.isEmpty()) {
            Toast.makeText(this, "Please enter a caption", Toast.LENGTH_SHORT).show()
            binding.btnUpload.isEnabled = true
            binding.btnUpload.text = "Upload"
            return
        }

        if (user == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show()
            binding.btnUpload.isEnabled = true
            return
        }

        lifecycleScope.launch {
            val localFile = withContext(Dispatchers.IO) { createTempFileFromUri(mediaUri!!) }
            if (localFile == null) {
                Toast.makeText(this@UploadActivity, "Failed to process file", Toast.LENGTH_SHORT).show()
                binding.btnUpload.isEnabled = true
                binding.btnUpload.text = "Upload"
                return@launch
            }

            val uploadData = Data.Builder()
                .putString("filePath", localFile.absolutePath)
                .putString("title", title)
                .putString("mediaType", mediaType)
                .putString("uploaderId", user.id)
                .putInt("duration", videoDuration)
                .build()

            val uploadWorkRequest = OneTimeWorkRequestBuilder<UploadWorker>()
                .setInputData(uploadData)
                .build()

            WorkManager.getInstance(applicationContext).enqueue(uploadWorkRequest)
            Toast.makeText(this@UploadActivity, "Upload started in background.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun createTempFileFromUri(uri: Uri): File? {
        return try {
            val inputStream = contentResolver.openInputStream(uri)
            val mimeType = contentResolver.getType(uri)
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
            val tempFile = File(cacheDir, "upload_temp_${UUID.randomUUID()}.${extension ?: "tmp"}")
            val outputStream = FileOutputStream(tempFile)
            inputStream?.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            tempFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun getVideoDuration(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, uri)
            val time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            time?.toLong() ?: 0
        } catch (e: Exception) {
            0
        } finally {
            retriever.release()
        }
    }
}
