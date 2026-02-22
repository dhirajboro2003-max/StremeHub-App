package com.example.stremehube

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest

object SupabaseManager {
    private const val SUPABASE_URL = "https://awdorwvrucjgvpexuuga.supabase.co"
    private const val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImF3ZG9yd3ZydWNqZ3ZwZXh1dWdhIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NzA1MjgxNjksImV4cCI6MjA4NjEwNDE2OX0.CCosU4zvhXinR3oZC0H6bsGZvAi8tFXBOO0bnKr8wAs"

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = SUPABASE_KEY
    ) {
        install(Auth)
        install(Postgrest)
    }
}
