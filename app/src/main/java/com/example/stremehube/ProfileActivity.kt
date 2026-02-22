package com.example.stremehube

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.bumptech.glide.Glide
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.example.stremehube.databinding.ActivityProfileBinding
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class ProfileActivity : AppCompatActivity() {
    private lateinit var binding: ActivityProfileBinding
    private val client = SupabaseManager.client
    
    private val ADMIN_EMAIL = "dhirajboro2003@gmail.com"
    private var profileUserId: String? = null
    private var profileUserName: String = ""
    private var profileUserImage: String = ""
    private var hasActiveStory: Boolean = false
    private val userPosts = mutableListOf<Post>()
    private lateinit var gridAdapter: ProfileGridAdapter

    companion object {
        var currentPosts: List<Post> = emptyList()
    }

    private val selectImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val imageUri = result.data?.data
            if (imageUri != null) {
                uploadProfileImage(imageUri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        profileUserId = intent.getStringExtra("USER_ID") ?: client.auth.currentUserOrNull()?.id

        setupRecyclerView()

        if (profileUserId != null) {
            loadUserProfile(profileUserId!!)
            loadUserPosts(profileUserId!!)
            checkActiveStory(profileUserId!!)
        } else {
            finish()
        }

        binding.swipeRefreshProfile.setOnRefreshListener {
            if (profileUserId != null) {
                loadUserProfile(profileUserId!!)
                loadUserPosts(profileUserId!!)
                checkActiveStory(profileUserId!!)
            } else {
                binding.swipeRefreshProfile.isRefreshing = false
            }
        }

        binding.ivProfile.setOnClickListener {
            val currentId = client.auth.currentUserOrNull()?.id
            if (profileUserId == currentId) {
                // For self: Just change profile picture as requested
                val intent = Intent(Intent.ACTION_PICK)
                intent.type = "image/*"
                selectImageLauncher.launch(intent)
            } else {
                // For others: Insta-style dialog (View Story / View Pic)
                if (hasActiveStory) {
                    showProfileImageOptions()
                } else {
                    val intent = Intent(this, ProfileImageViewActivity::class.java)
                    intent.putExtra("IMAGE_URL", profileUserImage)
                    startActivity(intent)
                }
            }
        }

        // Click listeners for Followers and Following lists
        binding.tvFollowersCount.setOnClickListener { openUserList("Followers") }
        binding.tvFollowingCount.setOnClickListener { openUserList("Following") }
        (binding.tvFollowersCount.parent as? View)?.setOnClickListener { openUserList("Followers") }
        (binding.tvFollowingCount.parent as? View)?.setOnClickListener { openUserList("Following") }

        val currentUser = client.auth.currentUserOrNull()
        if (currentUser != null) {
            // 3-dot Settings menu
            binding.btnSettings.setOnClickListener {
                showProfileMenuDialog()
            }
            
            if (profileUserId == currentUser.id) {
                binding.llSelfOptions.visibility = View.VISIBLE
                binding.llOtherOptions.visibility = View.GONE
                // Edit Profile button now ONLY handles editing fields
                binding.btnEditProfile.setOnClickListener { showEditOnlyDialog() }
            } else {
                binding.llSelfOptions.visibility = View.GONE
                binding.llOtherOptions.visibility = View.VISIBLE
                
                binding.btnMessage.setOnClickListener {
                    val intent = Intent(this, ChatActivity::class.java)
                    intent.putExtra("OTHER_USER_ID", profileUserId)
                    intent.putExtra("OTHER_USER_NAME", profileUserName)
                    intent.putExtra("OTHER_USER_IMAGE", profileUserImage)
                    startActivity(intent)
                }
            }
        }
    }

    private fun openUserList(type: String) {
        val intent = Intent(this, UserListActivity::class.java)
        intent.putExtra("USER_ID", profileUserId)
        intent.putExtra("LIST_TYPE", type)
        intent.putExtra("USERNAME", profileUserName)
        startActivity(intent)
    }

    private fun checkActiveStory(uid: String) {
        lifecycleScope.launch {
            try {
                val stories = client.postgrest["stories"].select {
                    filter {
                        eq("user_id", uid)
                        gt("expires_at", System.currentTimeMillis())
                    }
                }.decodeList<Story>()
                hasActiveStory = stories.isNotEmpty()
            } catch (e: Exception) {
                hasActiveStory = false
            }
        }
    }

    private fun showProfileImageOptions() {
        val options = arrayOf("View Story", "View Profile Picture")
        AlertDialog.Builder(this)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val intent = Intent(this, StoryViewActivity::class.java)
                        intent.putExtra("USER_ID", profileUserId)
                        startActivity(intent)
                    }
                    1 -> {
                        val intent = Intent(this, ProfileImageViewActivity::class.java)
                        intent.putExtra("IMAGE_URL", profileUserImage)
                        startActivity(intent)
                    }
                }
            }
            .show()
    }

    private fun showEditOnlyDialog() {
        val options = arrayOf("Update Name", "Update Username", "Update Phone Number")
        AlertDialog.Builder(this)
            .setTitle("Edit Profile")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showUpdateFieldDialog("name")
                    1 -> showUpdateFieldDialog("username")
                    2 -> showUpdateFieldDialog("phone_number")
                }
            }
            .show()
    }

    private fun showProfileMenuDialog() {
        val currentUser = client.auth.currentUserOrNull()
        val isAdmin = currentUser?.email == ADMIN_EMAIL
        val isOwnProfile = profileUserId == currentUser?.id
        
        val optionsList = mutableListOf<String>()
        
        if (isOwnProfile) {
            optionsList.add("Create New Post")
            optionsList.add("Share My Profile")
            optionsList.add("App Settings")
            optionsList.add("Logout")
        } else {
            optionsList.add("Share Profile")
        }

        if (isAdmin && !isOwnProfile) {
            optionsList.add("Admin: Ban User")
            optionsList.add("Admin: Unban User")
            optionsList.add("Admin: Add Followers")
        }

        AlertDialog.Builder(this)
            .setTitle("Options")
            .setItems(optionsList.toTypedArray()) { _, which ->
                val selected = optionsList[which]
                when (selected) {
                    "Create New Post" -> {
                        val intent = Intent(this, UploadActivity::class.java)
                        intent.putExtra("MAX_DURATION", 600)
                        startActivity(intent)
                    }
                    "Admin: Ban User" -> showBanDialog(true)
                    "Admin: Unban User" -> showBanDialog(false)
                    "Admin: Add Followers" -> showAddFollowersDialog()
                    "Share My Profile", "Share Profile" -> shareProfile()
                    "App Settings" -> startActivity(Intent(this, SettingsActivity::class.java))
                    "Logout" -> logout()
                }
            }
            .show()
    }

    private fun shareProfile() {
        val shareIntent = Intent(Intent.ACTION_SEND)
        shareIntent.type = "text/plain"
        shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out this profile on Streme Hub: https://stremehub.com/profile/${profileUserId}")
        startActivity(Intent.createChooser(shareIntent, "Share Profile via"))
    }

    private fun showAddFollowersDialog() {
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER
        input.hint = "Number of followers to add"
        AlertDialog.Builder(this)
            .setTitle("Add Manual Followers")
            .setView(input)
            .setPositiveButton("Add") { _, _ ->
                val number = input.text.toString().toIntOrNull()
                if (number != null && number > 0) {
                    updateManualFollowers(number)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateManualFollowers(count: Int) {
        lifecycleScope.launch {
            try {
                val user = client.postgrest["users"].select { filter { eq("uid", profileUserId!!) } }.decodeSingle<User>()
                val newCount = user.manualFollowers + count

                client.postgrest["users"].update(mapOf("manual_followers" to newCount)) {
                    filter { eq("uid", profileUserId!!) }
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ProfileActivity, "$count followers added!", Toast.LENGTH_SHORT).show()
                    loadUserProfile(profileUserId!!)
                }
            } catch (e: Exception) {
                 withContext(Dispatchers.Main) {
                    Toast.makeText(this@ProfileActivity, "Failed to add followers", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun logout() {
        lifecycleScope.launch {
            client.auth.signOut()
            val intent = Intent(this@ProfileActivity, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }

    private fun showUpdateFieldDialog(field: String) {
        val input = EditText(this)
        input.hint = "Enter new ${field.replace("_", " ")}"
        AlertDialog.Builder(this)
            .setTitle("Update ${field.replace("_", " ").replaceFirstChar { it.uppercase() }}")
            .setView(input)
            .setPositiveButton("Update") { _, _ ->
                val newValue = input.text.toString().trim()
                if (newValue.isNotEmpty()) {
                    updateProfileField(field, newValue)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateProfileField(field: String, value: String) {
        lifecycleScope.launch {
            try {
                val currentUser = client.auth.currentUserOrNull()
                if (currentUser != null) {
                    client.postgrest["users"].update(mapOf(field to value)) {
                        filter { eq("uid", currentUser.id) }
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ProfileActivity, "Profile Updated", Toast.LENGTH_SHORT).show()
                        loadUserProfile(currentUser.id)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ProfileActivity, "Update Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showBanDialog(isBan: Boolean) {
        val input = EditText(this)
        input.hint = "User UID"
        input.setText(profileUserId)
        AlertDialog.Builder(this)
            .setTitle(if (isBan) "Ban User" else "Unban User")
            .setView(input)
            .setPositiveButton("Confirm") { _, _ ->
                val uid = input.text.toString()
                if (uid.isNotEmpty()) {
                    lifecycleScope.launch {
                        try {
                            if (isBan) {
                                client.postgrest["banned_users"].insert(mapOf("user_id" to uid))
                            } else {
                                client.postgrest["banned_users"].delete { filter { eq("user_id", uid) } }
                            }
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@ProfileActivity, "Action Successful", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@ProfileActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupRecyclerView() {
        gridAdapter = ProfileGridAdapter(userPosts) { position ->
            currentPosts = userPosts
            val intent = Intent(this, PostDetailActivity::class.java)
            intent.putExtra("POSITION", position)
            startActivity(intent)
        }
        binding.rvUserVideos.layoutManager = GridLayoutManager(this, 3)
        binding.rvUserVideos.adapter = gridAdapter
    }

    private fun loadUserProfile(uid: String) {
        lifecycleScope.launch {
            try {
                val user = client.postgrest["users"].select {
                    filter { eq("uid", uid) }
                }.decodeSingle<User>()
                
                profileUserName = user.username
                profileUserImage = user.profileImageUrl

                withContext(Dispatchers.Main) {
                    binding.tvHeaderUsername.text = user.username
                    
                    if (user.email == ADMIN_EMAIL) {
                        binding.tvUserName.text = "Stream Hub Official"
                        binding.tvFollowersCount.text = "113k"
                        binding.ivVerifiedHeader.visibility = View.VISIBLE
                        binding.ivVerifiedName.visibility = View.VISIBLE
                    } else {
                        binding.tvUserName.text = user.name
                        val totalFollowers = user.followers.size + user.manualFollowers
                        binding.tvFollowersCount.text = Utils.formatNumber(totalFollowers.toLong())
                        binding.ivVerifiedHeader.visibility = View.GONE
                        binding.ivVerifiedName.visibility = View.GONE
                    }
                    
                    binding.tvFollowingCount.text = Utils.formatNumber(user.following.size.toLong())

                    val currentUser = client.auth.currentUserOrNull()
                    val isViewerAdmin = currentUser?.email == ADMIN_EMAIL
                    val isOwnProfile = currentUser?.id == uid

                    if (isViewerAdmin || isOwnProfile) {
                        binding.tvUserEmail.visibility = View.VISIBLE
                        binding.tvUserPhone.visibility = View.VISIBLE
                        binding.tvUserEmail.text = user.email
                        binding.tvUserPhone.text = user.phoneNumber
                    } else {
                        binding.tvUserEmail.visibility = View.GONE
                        binding.tvUserPhone.visibility = View.GONE
                    }

                    if (user.profileImageUrl.isNotEmpty()) {
                        Glide.with(this@ProfileActivity).load(user.profileImageUrl).circleCrop().into(binding.ivProfile)
                    }

                    if (currentUser != null && currentUser.id != uid) {
                        val isFollowing = user.followers.contains(currentUser.id)
                        
                        if (user.email == ADMIN_EMAIL) {
                            binding.btnFollow.text = "Following (Official)"
                            binding.btnFollow.isEnabled = false
                        } else {
                            binding.btnFollow.isEnabled = true
                            binding.btnFollow.text = if (isFollowing) "Unfollow" else "Follow"
                            
                            binding.btnFollow.setOnClickListener {
                                toggleFollow(uid, currentUser.id, isFollowing)
                            }
                        }
                    }
                    binding.swipeRefreshProfile.isRefreshing = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.swipeRefreshProfile.isRefreshing = false
                    val currentUser = client.auth.currentUserOrNull()
                    if (uid == currentUser?.id && currentUser.email == ADMIN_EMAIL) {
                        binding.tvUserName.text = "Stream Hub Official"
                        binding.tvHeaderUsername.text = "official_stremehub"
                        binding.tvFollowersCount.text = "113k"
                        binding.ivVerifiedHeader.visibility = View.VISIBLE
                        binding.ivVerifiedName.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun loadUserPosts(uid: String) {
        lifecycleScope.launch {
            try {
                val posts = client.postgrest["posts"].select {
                    filter { eq("uploader_id", uid) }
                    order("timestamp", Order.DESCENDING)
                }.decodeList<Post>()
                withContext(Dispatchers.Main) {
                    userPosts.clear()
                    userPosts.addAll(posts)
                    binding.tvPostCount.text = Utils.formatNumber(userPosts.size.toLong())
                    gridAdapter.notifyDataSetChanged()
                }
            } catch (e: Exception) {}
        }
    }

    private fun uploadProfileImage(uri: Uri) {
        MediaManager.get().upload(uri)
            .unsigned("streme_hub")
            .callback(object : UploadCallback {
                override fun onSuccess(requestId: String?, resultData: Map<*, *>?) {
                    val imageUrl = resultData?.get("secure_url") as? String
                    if (imageUrl != null) {
                        lifecycleScope.launch {
                            try {
                                val currentUser = client.auth.currentUserOrNull()
                                if (currentUser != null) {
                                    client.postgrest["users"].update(mapOf("profile_image_url" to imageUrl)) {
                                        filter { eq("uid", currentUser.id) }
                                    }
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(this@ProfileActivity, "Profile Photo Updated", Toast.LENGTH_SHORT).show()
                                        loadUserProfile(currentUser.id)
                                    }
                                }
                            } catch (e: Exception) {}
                        }
                    }
                }
                override fun onStart(requestId: String?) {}
                override fun onError(requestId: String?, error: ErrorInfo?) {}
                override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}
                override fun onReschedule(requestId: String?, error: ErrorInfo?) {}
            }).dispatch()
    }

    private fun toggleFollow(targetUid: String, currentUid: String, isCurrentlyFollowing: Boolean) {
        // Optimistic UI update
        val followersCount = binding.tvFollowersCount.text.toString().toIntOrNull() ?: 0
        if (isCurrentlyFollowing) {
            binding.btnFollow.text = "Follow"
            binding.tvFollowersCount.text = (followersCount - 1).coerceAtLeast(0).toString()
        } else {
            binding.btnFollow.text = "Unfollow"
            binding.tvFollowersCount.text = (followersCount + 1).toString()
        }

        lifecycleScope.launch {
            try {
                val targetUser = client.postgrest["users"].select { filter { eq("uid", targetUid) } }.decodeSingle<User>()
                val currentUser = client.postgrest["users"].select { filter { eq("uid", currentUid) } }.decodeSingle<User>()

                val newTargetFollowers = if (isCurrentlyFollowing) {
                    targetUser.followers.filter { it != currentUid }
                } else {
                    targetUser.followers + currentUid
                }

                val newCurrentUserFollowing = if (isCurrentlyFollowing) {
                    currentUser.following.filter { it != targetUid }
                } else {
                    currentUser.following + targetUid
                }

                // Launch these updates in parallel for speed
                launch { client.postgrest["users"].update(mapOf("followers" to newTargetFollowers)) { filter { eq("uid", targetUid) } } }
                launch { client.postgrest["users"].update(mapOf("following" to newCurrentUserFollowing)) { filter { eq("uid", currentUid) } } }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ProfileActivity, "Follow Action Failed", Toast.LENGTH_SHORT).show()
                    // Revert UI on failure
                    loadUserProfile(targetUid)
                }
            }
        }
    }
}
