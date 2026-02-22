package com.example.stremehube

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.stremehube.databinding.ActivityAdminRegisterBinding
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch

class AdminRegisterActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAdminRegisterBinding
    private val SECRET_KEY = "DHIRAJ@HUB"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnRegisterAdmin.setOnClickListener {
            val key = binding.etAdminKey.text.toString()
            val email = binding.etAdminEmail.text.toString()
            val password = binding.etAdminPassword.text.toString()

            if (key != SECRET_KEY) {
                Toast.makeText(this, "Invalid Admin Key!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.progressBar.visibility = View.VISIBLE
            lifecycleScope.launch {
                try {
                    SupabaseManager.client.auth.signUpWith(Email) {
                        this.email = email
                        this.password = password
                    }
                    
                    val uid = SupabaseManager.client.auth.currentUserOrNull()?.id ?: ""
                    val user = User(
                        uid = uid,
                        name = "Stream Hub Official",
                        email = email,
                        phoneNumber = "Official",
                        isAdmin = true
                    )
                    
                    SupabaseManager.client.postgrest["users"].insert(user)
                    
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@AdminRegisterActivity, "Admin Registration Successful!", Toast.LENGTH_LONG).show()
                    startActivity(Intent(this@AdminRegisterActivity, MainActivity::class.java))
                    finish()
                } catch (e: Exception) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@AdminRegisterActivity, "Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
