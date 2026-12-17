package android.src.main.data

import android.src.main.ChatMessage
import android.src.main.ChatSession

class ChatRepository(
    private val dao: ChatDao
) {
    suspend fun getSessions(): List<ChatSession> =
        dao.getSessions().map { 
            it.toDomain() 
        }

    suspend fun getMessages(sessionId: String): List<ChatMessage> =
        dao.getMessages(sessionId).map { 
            it.toDomain() 
        }

    suspend fun addSession(session: ChatSession) {
        dao.insertSession(session.toEntity())
    }

    suspend fun updateSession(session: ChatSession) {
        dao.updateSession(session.toEntity())
    }

    suspend fun addMessage(sessionId: String, message: ChatMessage) {
        dao.insertMessage(message.toEntity(sessionId))
    }

    suspend fun deleteSession(sessionId: String) {
        dao.deleteSession(sessionId)
    }

    private fun ChatSessionEntity.toDomain(): ChatSession = ChatSession(
        id = id,
        title = title,
        lastMessage = lastMessage,
        timestamp = timestamp,
        messageCount = messageCount
    )

    private fun ChatSession.toEntity(): ChatSessionEntity = ChatSessionEntity(
        id = id,
        title = title,
        lastMessage = lastMessage,
        timestamp = timestamp,
        messageCount = messageCount
    )

    private fun ChatMessageEntity.toDomain(): ChatMessage = ChatMessage(
        text = text,
        isUser = isUser,
        timestamp = timestamp,
        id = id
    )

    private fun ChatMessage.toEntity(sessionId: String): ChatMessageEntity = ChatMessageEntity(
        id = id,
        sessionId = sessionId,
        text = text,
        isUser = isUser,
        timestamp = timestamp
    )
}
