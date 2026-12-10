package android.src.main

import java.util.*

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val lastMessage: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val messageCount: Int = 0
) {
    companion object {
        fun createNew(title: String = "Новый чат"): ChatSession {
            return ChatSession(title = title)
        }
    }
}