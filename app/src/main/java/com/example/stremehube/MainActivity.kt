package com.example.stremehube

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.example.stremehube.databinding.ActivityMainBinding
import com.google.android.material.appbar.AppBarLayout
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: PostAdapter
    private val postList = mutableListOf<Post>()
    private val filteredList = mutableListOf<Post>()
    private val snapHelper = PagerSnapHelper()
    
    private val ADMIN_EMAIL = "dhirajboro2003@gmail.com"
    private val CURRENT_VERSION_CODE = 1
    private var currentMode = "REELS"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Notification Button (Heart icon)
        binding.btnMainHeart.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }

        // Message Button (Instagram Style Chat)
        binding.btnMainMessage.setOnClickListener {
            startActivity(Intent(this, MessagesListActivity::class.java))
        }

        // Normal Upload for Home Screen (Plus icon on top right)
        binding.btnMainAdd.setOnClickListener {
            val user = SupabaseManager.client.auth.currentUserOrNull()
            if (user == null) {
                Toast.makeText(this, "Please login to upload", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, LoginActivity::class.java))
            } else {
                val intent = Intent(this, UploadActivity::class.java)
                intent.putExtra("MAX_DURATION", 600) // 10 mins for normal posts
                startActivity(intent)
            }
        }
        
        // Reels Specific Upload Options
        binding.btnReelsAdd.setOnClickListener {
            showReelUploadOptions()
        }

        setupRecyclerView()
        setupBottomNavigation()
        checkForUpdates()
        loadCurrentUserProfile()
        setupStoryRecyclerView()

        // Default to Reels
        binding.bottomNavigation.selectedItemId = R.id.nav_reels
        switchToReelsMode()

        binding.swipeRefresh.setOnRefreshListener {
            fetchPosts()
            fetchStories()
        }

        // Fix: Enable SwipeRefresh only when AppBar is fully expanded
        binding.appBar.addOnOffsetChangedListener { _, verticalOffset ->
            binding.swipeRefresh.isEnabled = currentMode == "HOME" && verticalOffset == 0
        }
    }

    override fun onPause() {
        super.onPause()
        PostAdapter.releaseAll()
    }

    override fun onStop() {
        super.onStop()
        PostAdapter.releaseAll()
    }

    private fun setupStoryRecyclerView() {
        binding.rvStories.layoutManager = LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
        fetchStories()
    }

    private fun fetchStories() {
        val currentUser = SupabaseManager.client.auth.currentUserOrNull()
        if (currentUser == null) {
            binding.rvStories.visibility = View.GONE
            binding.storyDivider.visibility = View.GONE
            return
        }

        lifecycleScope.launch {
            try {
                val stories = SupabaseManager.client.postgrest["stories"]
                    .select {
                        filter { gt("expires_at", System.currentTimeMillis()) }
                    }.decodeList<Story>()

                withContext(Dispatchers.Main) {
                    val storyItems = mutableListOf<StoryAdapter.StoryItem>()
                    val myStory = stories.any { it.userId == currentUser.id }
                    
                    val dbUser = SupabaseManager.client.postgrest["users"].select {
                        filter { eq("uid", currentUser.id) }
                    }.decodeSingleOrNull<User>()

                    storyItems.add(
                        StoryAdapter.StoryItem(
                            userId = currentUser.id,
                            username = "Your story",
                            profileImage = dbUser?.profileImageUrl ?: "",
                            hasStory = myStory,
                            isMe = true
                        )
                    )

                    val otherStories = stories.filter { it.userId != currentUser.id }
                        .distinctBy { it.userId }
                        .map { story ->
                            StoryAdapter.StoryItem(
                                userId = story.userId,
                                username = story.userName,
                                profileImage = story.userProfileImage,
                                hasStory = true
                            )
                        }
                    
                    storyItems.addAll(otherStories)

                    if (storyItems.isNotEmpty()) {
                        binding.rvStories.visibility = if (currentMode == "HOME") View.VISIBLE else View.GONE
                        binding.storyDivider.visibility = if (currentMode == "HOME") View.VISIBLE else View.GONE
                        binding.rvStories.adapter = StoryAdapter(storyItems, { item ->
                            if (item.hasStory) {
                                val intent = Intent(this@MainActivity, StoryViewActivity::class.java)
                                intent.putExtra("USER_ID", item.userId)
                                startActivity(intent)
                            } else {
                                Toast.makeText(this@MainActivity, "No active story", Toast.LENGTH_SHORT).show()
                            }
                        }, {
                            val intent = Intent(this@MainActivity, UploadActivity::class.java)
                            intent.putExtra("IS_STORY", true)
                            startActivity(intent)
                        })
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.rvStories.visibility = if (currentMode == "HOME") View.VISIBLE else View.GONE
                    binding.storyDivider.visibility = if (currentMode == "HOME") View.VISIBLE else View.GONE
                    
                    val dbUser = SupabaseManager.client.postgrest["users"].select {
                        filter { eq("uid", currentUser.id) }
                    }.decodeSingleOrNull<User>()

                    val storyItems = listOf(
                        StoryAdapter.StoryItem(
                            userId = currentUser.id,
                            username = "Your story",
                            profileImage = dbUser?.profileImageUrl ?: "",
                            hasStory = false,
                            isMe = true
                        )
                    )
                    binding.rvStories.adapter = StoryAdapter(storyItems, {}, {
                        val intent = Intent(this@MainActivity, UploadActivity::class.java)
                        intent.putExtra("IS_STORY", true)
                        startActivity(intent)
                    })
                }
            }
        }
    }

    private fun showReelUploadOptions() {
        val user = SupabaseManager.client.auth.currentUserOrNull()
        if (user == null) {
            Toast.makeText(this, "Please login to upload", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java))
            return
        }

        val options = arrayOf("30 Seconds Reel", "60 Seconds Reel")
        AlertDialog.Builder(this)
            .setTitle("Create New Reel")
            .setItems(options) { _, which ->
                val intent = Intent(this, UploadActivity::class.java)
                when (which) {
                    0 -> intent.putExtra("MAX_DURATION", 30)
                    1 -> intent.putExtra("MAX_DURATION", 60)
                }
                startActivity(intent)
            }
            .show()
    }

    private fun loadCurrentUserProfile() {
        val user = SupabaseManager.client.auth.currentUserOrNull()
        if (user != null) {
            lifecycleScope.launch {
                try {
                    val dbUser = SupabaseManager.client.postgrest["users"].select {
                        filter { eq("uid", user.id) }
                    }.decodeSingleOrNull<User>()
                    
                    withContext(Dispatchers.Main) {
                    }
                } catch (e: Exception) {}
            }
        }
    }

    private fun checkForUpdates() {
        lifecycleScope.launch {
            try {
                val result = SupabaseManager.client.postgrest["app_config"]
                    .select().decodeSingleOrNull<AppConfig>()
                
                if (result != null) {
                    if (result.latestVersion > CURRENT_VERSION_CODE) {
                        val currentTime = System.currentTimeMillis()
                        val threeDaysInMillis = 3 * 24 * 60 * 60 * 1000L
                        val isForceUpdate = (currentTime - result.releaseDate) > threeDaysInMillis
                        
                        withContext(Dispatchers.Main) {
                            showUpdateDialog(result.updateUrl, isForceUpdate)
                            sendUpdateNotification()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Update check failed: ${e.message}")
            }
        }
    }

    private fun showUpdateDialog(url: String, isForceUpdate: Boolean) {
        val builder = AlertDialog.Builder(this)
            .setTitle("New Update Available")
            .setMessage(if (isForceUpdate) "This update is required to continue using the app." else "A new version of Streme Hub is available. Please update for the best experience.")
            .setCancelable(!isForceUpdate)
            .setPositiveButton("Update Now") { _, _ ->
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        
        if (!isForceUpdate) {
            builder.setNegativeButton("Later", null)
        }
        
        builder.show()
    }

    private fun sendUpdateNotification() {
        val user = SupabaseManager.client.auth.currentUserOrNull() ?: return
        lifecycleScope.launch {
            try {
                // Get Admin (Official Account) UID
                val adminUser = SupabaseManager.client.postgrest["users"].select {
                    filter { eq("email", ADMIN_EMAIL) }
                }.decodeSingleOrNull<User>() ?: return@launch

                val notification = Notification(
                    id = UUID.randomUUID().toString(),
                    senderId = adminUser.uid,
                    senderName = "Stream Hub Official",
                    receiverId = user.id,
                    type = "UPDATE",
                    commentText = "New update available! Please update the app to enjoy new features.",
                    timestamp = System.currentTimeMillis()
                )
                
                SupabaseManager.client.postgrest["notifications"].insert(notification)
            } catch (e: Exception) {}
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    switchToHomeMode()
                    true
                }
                R.id.nav_search -> {
                    startActivity(Intent(this, SearchActivity::class.java))
                    false 
                }
                R.id.nav_reels -> {
                    switchToReelsMode()
                    true
                }
                R.id.nav_categories -> {
                    Toast.makeText(this, "Shop - Coming Soon!", Toast.LENGTH_SHORT).show()
                    false
                }
                R.id.nav_profile -> {
                    val user = SupabaseManager.client.auth.currentUserOrNull()
                    if (user != null) {
                        val intent = Intent(this, ProfileActivity::class.java)
                        intent.putExtra("USER_ID", user.id)
                        startActivity(intent)
                    } else {
                        startActivity(Intent(this, LoginActivity::class.java))
                    }
                    false
                }
                else -> false
            }
        }
    }

    private fun switchToHomeMode() {
        currentMode = "HOME"
        snapHelper.attachToRecyclerView(null)
        binding.rlReelsTopBar.visibility = View.GONE
        binding.mainToolbar.visibility = View.VISIBLE
        binding.rvStories.visibility = View.VISIBLE
        binding.storyDivider.visibility = View.VISIBLE
        binding.swipeRefresh.isEnabled = true
        fetchPosts()
        fetchStories()
    }

    private fun switchToReelsMode() {
        currentMode = "REELS"
        snapHelper.attachToRecyclerView(null)
        snapHelper.attachToRecyclerView(binding.recyclerView)
        binding.rlReelsTopBar.visibility = View.VISIBLE
        binding.mainToolbar.visibility = View.GONE
        binding.rvStories.visibility = View.GONE
        binding.storyDivider.visibility = View.GONE
        binding.swipeRefresh.isEnabled = false
        fetchPosts()
    }

    private fun setupRecyclerView() {
        adapter = PostAdapter(filteredList, currentMode == "REELS")
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
    }

    private fun fetchPosts() {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val posts = SupabaseManager.client.postgrest["posts"]
                    .select {
                        order("timestamp", Order.DESCENDING)
                    }.decodeList<Post>()
                
                postList.clear()
                postList.addAll(posts)
                
                filteredList.clear()
                val filtered = if (currentMode == "REELS") {
                    postList.filter { it.mediaType == "VIDEO" && it.duration <= 95 }
                } else {
                    postList.filter { it.mediaType == "IMAGE" || (it.mediaType == "VIDEO" && it.duration > 95) }
                }
                
                filteredList.addAll(filtered)
                
                withContext(Dispatchers.Main) {
                    adapter = PostAdapter(filteredList, currentMode == "REELS")
                    binding.recyclerView.adapter = adapter
                    adapter.notifyDataSetChanged()
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Fetch posts failed: ${e.message}")
            } finally {
                withContext(Dispatchers.Main) {
                    binding.swipeRefresh.isRefreshing = false
                }
            }
        }
    }
}
