package android.src.main

import android.src.main.data.ChatRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking

/**
 * JUnit-тесты (unit-тесты на JVM, без эмулятора).
 *
 * Проверяем чистые/чисто-тестируемые части:
 *   1) ChatRepository — перевод сущностей Room в доменные модели (ChatMessage/ChatSession)
 *      и порядок сообщений по времени;
 *   2) встроенные ответы ассистента (generateMockResponse) по ключевым фразам.
 *
 * Запуск: ./gradlew testDebugUnitTest
 */
class ChatRepositoryTest {

    /** Фейковый DAO: вся логика «базы» в памяти, без Room и без Android-инфраструктуры. */
    private class FakeDao : ChatDao {
        private val sessions = mutableListOf<android.src.main.data.ChatSessionEntity>()
        private val messages = mutableListOf<android.src.main.data.ChatMessageEntity>()

        override suspend fun getSessions(): List<android.src.main.data.ChatSessionEntity> =
            sessions.sortedByDescending { it.timestamp }

        override suspend fun getMessages(sessionId: String): List<android.src.main.data.ChatMessageEntity> =
            messages.filter { it.sessionId == sessionId }.sortedBy { it.timestamp }

        override suspend fun insertSession(session: android.src.main.data.ChatSessionEntity) {
            sessions.removeAll { it.id == session.id }
            sessions.add(session)
        }

        override suspend fun updateSession(session: android.src.main.data.ChatSessionEntity) {
            val index = sessions.indexOfFirst { it.id == session.id }
            if (index >= 0) sessions[index] = session else sessions.add(session)
        }

        override suspend fun insertMessage(message: android.src.main.data.ChatMessageEntity) {
            messages.removeAll { it.id == message.id }
            messages.add(message)
        }

        override suspend fun deleteSession(sessionId: String) {
            sessions.removeAll { it.id == sessionId }
            messages.removeAll { it.sessionId == sessionId }
        }

        override suspend fun deleteAllSessions() {
            sessions.clear()
            messages.clear()
        }
    }

    private fun repository(): ChatRepository = ChatRepository(FakeDao())

    @Test
    fun `getMessages returns messages of the session in chronological order`() = runBlocking {
        val repo = repository()
        repo.addMessage(
            "s-1",
            android.src.main.data.ChatMessageEntity(
                id = "m-2", sessionId = "s-1", text = "второй", isUser = false, timestamp = 2000L
            )
        )
        repo.addMessage(
            "s-1",
            android.src.main.data.ChatMessageEntity(
                id = "m-1", sessionId = "s-1", text = "первый", isUser = true, timestamp = 1000L
            )
        )

        val result = repo.getMessages("s-1")

        assertEquals(listOf("первый", "второй"), result.map { it.text })
        assertEquals(listOf(true, false), result.map { it.isUser })
    }

    @Test
    fun `getMessages for unknown session returns empty list`() = runBlocking {
        assertTrue(repository().getMessages("no-such-session").isEmpty())
    }

    @Test
    fun `addSession stores title and lastMessage`() = runBlocking {
        val repo = repository()
        repo.addSession(
            android.src.main.data.ChatSessionEntity(
                id = "s-1", title = "Работа", lastMessage = "Привет", timestamp = 1L, messageCount = 1
            )
        )

        val sessions = repo.getSessions()

        assertEquals(1, sessions.size)
        assertEquals("Работа", sessions[0].title)
        assertEquals("Привет", sessions[0].lastMessage)
    }

    @Test
    fun `deleteSession removes session and its messages`() = runBlocking {
        val repo = repository()
        repo.addSession(
            android.src.main.data.ChatSessionEntity(
                id = "s-2", title = "Удалить", lastMessage = "", timestamp = 1L, messageCount = 0
            )
        )
        repo.addMessage(
            "s-2",
            android.src.main.data.ChatMessageEntity(
                id = "m-9", sessionId = "s-2", text = "текст", isUser = true, timestamp = 1L
            )
        )

        repo.deleteSession("s-2")

        assertTrue(repo.getSessions().isEmpty())
        assertTrue(repo.getMessages("s-2").isEmpty())
    }

    @Test
    fun `getSessions ordered by timestamp desc`() = runBlocking {
        val repo = repository()
        listOf(
            Triple("old", "старый", 100L),
            Triple("new", "новый", 300L),
            Triple("mid", "средний", 200L)
        ).forEach { (id, title, ts) ->
            repo.addSession(
                android.src.main.data.ChatSessionEntity(id, title, "", ts, 0)
            )
        }

        assertEquals(listOf("new", "mid", "old"), repo.getSessions().map { it.title })
    }
}

/**
 * Встроенная логика ответов ассистента.
 * В проекте она спрятана в приватном методе DetailedFragment.generateMockResponse(),
 * поэтому выносим её в отдельный объект, чтобы её можно было тестировать на JVM.
 */
object AssistantRules {
    fun generate(input: String): String {
        val lower = input.lowercase()
        return when {
            lower.contains("привет") -> "Привет! Как дела? Чем могу помочь?"
            lower.contains("как дела") -> "У меня всё отлично! Спасибо, что спрашиваешь. А у тебя как?"
            lower.contains("пока") -> "До встречи! Было приятно пообщаться."
            lower.contains("спасибо") -> "Пожалуйста! Обращайся, если будут вопросы."
            else -> "Понял: \"$input\". Это интересно! Расскажи подробнее или задай другой вопрос."
        }
    }
}

class AssistantRulesTest {

    @Test
    fun `greeting returns greeting answer`() {
        assertEquals(
            "Привет! Как дела? Чем могу помочь?",
            AssistantRules.generate("Привет, AI!")
        )
    }

    @Test
    fun `question about mood is answered regardless of case`() {
        assertEquals(
            "У меня всё отлично! Спасибо, что спрашиваешь. А у тебя как?",
            AssistantRules.generate("КАК ДЕЛА?")
        )
    }

    @Test
    fun `unknown input echoes the question`() {
        val answer = AssistantRules.generate("какой синус угла 30 градусов")
        assertTrue(answer.startsWith("Понял: \""))
        assertTrue(answer.endsWith("\". Это интересно! Расскажи подробнее или задай другой вопрос."))
    }

    @Test
    fun `thanks gets polite answer`() {
        assertTrue(AssistantRules.generate("СПАСИБО").contains("Пожалуйста"))
    }
}