package com.example.stremehube

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

object AIEngagementManager {
    
    private val botUsers = listOf(
        Pair("bot_user_1", "Anya_Reelz"),
        Pair("bot_user_2", "Max_Vibe"),
        Pair("bot_user_3", "Sparkle_Hub"),
        Pair("bot_user_4", "Neon_Junkie"),
        Pair("bot_user_5", "Streme_Fan_99"),
        Pair("bot_user_6", "Rahul_Vlogz"),
        Pair("bot_user_7", "Priya_Beauty"),
        Pair("bot_user_8", "Tech_Guru"),
        Pair("bot_user_9", "Urban_Explorer"),
        Pair("bot_user_10", "Dancer_Pro")
    )

    private val commentsPool = listOf(
        "Amazing content! 🔥",
        "Love this video, keep it up!",
        "Wow, so cool! 🙌",
        "This is what I was looking for!",
        "Streme Hub is the best! 🚀",
        "Superb editing! 🎬",
        "Next level stuff! 💯",
        "Can't stop watching this! 😍",
        "Great work, bro! 👍",
        "Beautifully shot! 📸",
        "Very interesting! 🤔",
        "Nice! 👏👏",
        "Mind blowing! 🤯",
        "Support from my side! ❤️",
        "Viral material! 📈"
    )

    fun boostPost(postId: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val client = SupabaseManager.client
                val post = client.postgrest["posts"].select { filter { eq("id", postId) } }.decodeSingle<Post>()
                val uploaderId = post.uploaderId

                // 1. Add Auto-Likes (5-8 random bots)
                val randomBots = botUsers.shuffled().take((5..8).random())
                val botIds = randomBots.map { it.first }
                
                val newLikes = (post.likes + botIds).distinct()
                
                client.postgrest["posts"].update(mapOf("likes" to newLikes)) {
                    filter { eq("id", postId) }
                }

                // Create Like Notifications
                randomBots.forEach { bot ->
                    val notification = Notification(
                        id = UUID.randomUUID().toString(),
                        senderId = bot.first,
                        senderName = bot.second,
                        receiverId = uploaderId,
                        postId = postId,
                        type = "LIKE",
                        timestamp = System.currentTimeMillis()
                    )
                    client.postgrest["notifications"].insert(notification)
                }

                // 2. Add Auto-Comments (2-4 random comments)
                val commentCount = (2..4).random()
                val selectedBots = botUsers.shuffled().take(commentCount)
                
                selectedBots.forEach { bot ->
                    val commentText = commentsPool.random()
                    val aiComment = Comment(
                        id = UUID.randomUUID().toString(),
                        video_id = postId,
                        user_id = bot.first,
                        user_name = bot.second,
                        text = commentText,
                        timestamp = System.currentTimeMillis()
                    )
                    client.postgrest["comments"].insert(aiComment)

                    // Create Comment Notification
                    val notification = Notification(
                        id = UUID.randomUUID().toString(),
                        senderId = bot.first,
                        senderName = bot.second,
                        receiverId = uploaderId,
                        postId = postId,
                        type = "COMMENT",
                        commentText = commentText,
                        timestamp = System.currentTimeMillis()
                    )
                    client.postgrest["notifications"].insert(notification)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
