package com.example.stremehube

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.stremehube.databinding.ActivitySearchBinding
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch
import java.util.Locale

class SearchActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySearchBinding
    private lateinit var adapter: PostAdapter
    private val allPosts = mutableListOf<Post>()
    private val filteredPosts = mutableListOf<Post>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySearchBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        fetchAllPosts()

        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                if (query?.startsWith("@") == true) {
                    searchUser(query.substring(1))
                }
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                filterPosts(newText)
                return true
            }
        })
    }

    private fun setupRecyclerView() {
        adapter = PostAdapter(filteredPosts)
        binding.rvSearchResults.layoutManager = LinearLayoutManager(this)
        binding.rvSearchResults.adapter = adapter
    }

    private fun fetchAllPosts() {
        lifecycleScope.launch {
            try {
                val posts = SupabaseManager.client.postgrest["posts"]
                    .select().decodeList<Post>()
                allPosts.clear()
                allPosts.addAll(posts)
                filteredPosts.clear()
                filteredPosts.addAll(allPosts)
                adapter.notifyDataSetChanged()
            } catch (e: Exception) {}
        }
    }

    private fun filterPosts(text: String?) {
        val query = text?.lowercase(Locale.ROOT) ?: ""
        filteredPosts.clear()
        if (query.isEmpty()) {
            filteredPosts.addAll(allPosts)
        } else {
            for (post in allPosts) {
                if (post.title.lowercase(Locale.ROOT).contains(query)) {
                    filteredPosts.add(post)
                }
            }
        }
        adapter.notifyDataSetChanged()
    }

    private fun searchUser(username: String) {
        lifecycleScope.launch {
            try {
                val user = SupabaseManager.client.postgrest["users"]
                    .select {
                        filter {
                            eq("username", username)
                        }
                    }.decodeSingleOrNull<User>()
                
                if (user != null) {
                    val intent = Intent(this@SearchActivity, ProfileActivity::class.java)
                    intent.putExtra("USER_ID", user.uid)
                    startActivity(intent)
                } else {
                    Toast.makeText(this@SearchActivity, "User not found", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@SearchActivity, "Search error", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
