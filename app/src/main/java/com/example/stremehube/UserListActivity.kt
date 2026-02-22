package com.example.stremehube

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.stremehube.databinding.ActivityUserListBinding
import com.example.stremehube.databinding.ItemUserBinding
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UserListActivity : AppCompatActivity() {
    private lateinit var binding: ActivityUserListBinding
    private val client = SupabaseManager.client
    private val userList = mutableListOf<User>()
    private lateinit var adapter: UserAdapter
    private val ADMIN_EMAIL = "dhirajboro2003@gmail.com"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val userId = intent.getStringExtra("USER_ID") ?: ""
        val listType = intent.getStringExtra("LIST_TYPE") ?: "Users"
        val username = intent.getStringExtra("USERNAME") ?: ""

        binding.tvToolbarTitle.text = if (username.isNotEmpty()) "$username's $listType" else listType
        binding.listToolbar.setNavigationOnClickListener { finish() }

        setupRecyclerView()
        fetchUsers(userId, listType)
    }

    private fun setupRecyclerView() {
        adapter = UserAdapter(userList, ADMIN_EMAIL) { user ->
            val intent = Intent(this, ProfileActivity::class.java)
            intent.putExtra("USER_ID", user.uid)
            startActivity(intent)
        }
        binding.rvUserList.layoutManager = LinearLayoutManager(this)
        binding.rvUserList.adapter = adapter
    }

    private fun fetchUsers(userId: String, type: String) {
        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val user = client.postgrest["users"].select {
                    filter { eq("uid", userId) }
                }.decodeSingle<User>()

                val uidsToFetch = if (type == "Followers") user.followers else user.following

                if (uidsToFetch.isNotEmpty()) {
                    val fetchedUsers = client.postgrest["users"].select {
                        filter {
                            isIn("uid", uidsToFetch)
                        }
                    }.decodeList<User>()

                    withContext(Dispatchers.Main) {
                        userList.clear()
                        userList.addAll(fetchedUsers)
                        adapter.notifyDataSetChanged()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                }
            }
        }
    }

    class UserAdapter(
        private val users: List<User>,
        private val adminEmail: String,
        private val onClick: (User) -> Unit
    ) : RecyclerView.Adapter<UserAdapter.ViewHolder>() {

        class ViewHolder(val binding: ItemUserBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(ItemUserBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val user = users[position]
            holder.binding.tvUsername.text = user.username
            holder.binding.tvFullName.text = user.name
            
            // Show blue tick for admin
            holder.binding.ivVerified.visibility = if (user.email == adminEmail) View.VISIBLE else View.GONE

            if (user.profileImageUrl.isNotEmpty()) {
                Glide.with(holder.itemView.context).load(user.profileImageUrl).circleCrop().into(holder.binding.ivUserImage)
            } else {
                holder.binding.ivUserImage.setImageResource(android.R.drawable.ic_menu_myplaces)
            }
            holder.itemView.setOnClickListener { onClick(user) }
        }

        override fun getItemCount() = users.size
    }
}
