package com.example.stremehube

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.stremehube.databinding.ActivityNotificationsBinding
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNotificationsBinding
    private val client = SupabaseManager.client

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.notificationsToolbar.setNavigationOnClickListener { finish() }

        val currentUser = client.auth.currentUserOrNull()
        if (currentUser != null) {
            fetchNotifications(currentUser.id)
        } else {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun fetchNotifications(userId: String) {
        lifecycleScope.launch {
            try {
                val notifications = client.postgrest["notifications"]
                    .select {
                        filter { eq("receiver_id", userId) }
                        order("timestamp", Order.DESCENDING)
                    }.decodeList<Notification>()

                withContext(Dispatchers.Main) {
                    if (notifications.isEmpty()) {
                        binding.rvNotifications.visibility = View.GONE
                        binding.tvNoNotifications.visibility = View.VISIBLE
                    } else {
                        binding.rvNotifications.visibility = View.VISIBLE
                        binding.tvNoNotifications.visibility = View.GONE
                        binding.rvNotifications.layoutManager = LinearLayoutManager(this@NotificationsActivity)
                        binding.rvNotifications.adapter = NotificationAdapter(notifications)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.rvNotifications.visibility = View.GONE
                    binding.tvNoNotifications.text = "Error loading notifications"
                    binding.tvNoNotifications.visibility = View.VISIBLE
                }
            }
        }
    }
}
