package android.src.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.EditText
import android.widget.ImageButton
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import AI.Core.UniversalAIApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DetailedFragment: Fragment() {

    private val aiApp: UniversalAIApp? by lazy {
        try {
            UniversalAIApp()
        } catch (e: UnsatisfiedLinkError) {
            null
        } catch (e: Exception) {
            null
        }
    }

    private lateinit var adapter: ChatAdapter
    private lateinit var chatListAdapter: ChatListAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var chatListRecyclerView: RecyclerView
    private lateinit var messageInput: EditText
    private lateinit var sendButton: ImageButton
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toolbar: Toolbar

    private val chatSessions = mutableListOf<ChatSession>()
    private var currentSessionId: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_detailed, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        drawerLayout = view.findViewById(R.id.drawerLayout)
        toolbar = view.findViewById(R.id.toolbar)
        recyclerView = view.findViewById(R.id.chatRecyclerView)
        chatListRecyclerView = view.findViewById(R.id.chatListRecyclerView)
        messageInput = view.findViewById(R.id.messageInput)
        sendButton = view.findViewById(R.id.sendButton)

        setupToolbar()
        setupChatList()
        setupChat()
        setupDrawerAnimation()

        createNewChat()
    }

    private fun setupToolbar() {
        toolbar.setNavigationOnClickListener {
            toggleDrawer()
        }
        toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_new_chat -> createNewChat()
                R.id.action_settings -> {}
            }
            true
        }
    }

    private fun setupDrawerAnimation() {
        drawerLayout.addDrawerListener(object : DrawerLayout.DrawerListener {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {
                val contentView = drawerLayout.getChildAt(0)
                val scale = 1 - slideOffset * 0.15f
                val translationX = slideOffset * drawerView.width * 0.85f
                contentView.scaleX = scale
                contentView.scaleY = scale
                contentView.translationX = translationX
                contentView.alpha = 1 - slideOffset * 0.3f
            }

            override fun onDrawerOpened(drawerView: View) {}
            override fun onDrawerClosed(drawerView: View) {}
            override fun onDrawerStateChanged(newState: Int) {}
        })

        drawerLayout.setScrimColor(0x99000000.toInt())
    }

    private fun toggleDrawer() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START)
        } else {
            drawerLayout.openDrawer(GravityCompat.START)
        }
    }

    private fun setupChatList() {
        chatListAdapter = ChatListAdapter(
            onChatClick = { session ->
                selectChat(session)
                drawerLayout.closeDrawer(GravityCompat.START)
            },
            onNewChatClick = {
                createNewChat()
                drawerLayout.closeDrawer(GravityCompat.START)
            },
            onDeleteChat = { session ->
                deleteChat(session)
            }
        )
        chatListRecyclerView.apply {
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
            adapter = chatListAdapter
        }
    }

    private fun setupChat() {
        adapter = ChatAdapter()
        recyclerView.adapter = adapter

        sendButton.setOnClickListener { sendMessage() }
        messageInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else false
        }
    }

    private fun createNewChat() {
        val session = ChatSession.createNew("Чат ${chatSessions.size + 1}")
        chatSessions.add(0, session)
        chatListAdapter.setSessions(chatSessions)
        selectChat(session)
    }

    private fun selectChat(session: ChatSession) {
        currentSessionId = session.id
        chatListAdapter.selectSession(session.id)
        adapter.clearMessages()
        adapter.addMessage(ChatMessage("Привет! Я AI-ассистент. Чем могу помочь?", false))
    }

    private fun deleteChat(session: ChatSession) {
        chatSessions.remove(session)
        chatListAdapter.removeSession(session.id)
        if (session.id == currentSessionId) {
            if (chatSessions.isNotEmpty()) {
                selectChat(chatSessions[0])
            } else {
                createNewChat()
            }
        }
    }

    private fun sendMessage() {
        val text = messageInput.text.toString().trim()
        if (text.isEmpty()) return

        adapter.addMessage(ChatMessage(text, true))
        messageInput.text.clear()
        scrollToBottom()

        updateCurrentSession(text, true)
        processAiResponse(text)
    }

    private fun updateCurrentSession(lastMessage: String, isUser: Boolean) {
        currentSessionId?.let { id ->
            val index = chatSessions.indexOfFirst { it.id == id }
            if (index >= 0) {
                val updated = chatSessions[index].copy(
                    lastMessage = if (isUser) "Вы: $lastMessage" else lastMessage,
                    timestamp = System.currentTimeMillis(),
                    messageCount = chatSessions[index].messageCount + 1
                )
                chatSessions[index] = updated
                chatListAdapter.updateSession(updated)
            }
        }
    }

    private fun processAiResponse(userMessage: String) {
        val typingMessage = ChatMessage("...", false)
        adapter.addMessage(typingMessage)
        scrollToBottom()

        CoroutineScope(Dispatchers.IO).launch {
            val response = if (aiApp != null) {
                try {
                    aiApp!!.processMessage(userMessage)
                } catch (e: Exception) {
                    "Модель сейчас может не отвечать, подождите..."
                }
            } else {
                "Модель сейчас может не отвечать, подождите...\n\n" + generateMockResponse(userMessage)
            }
            requireActivity().runOnUiThread {
                adapter.getMessages().lastIndex.let { index ->
                    if (index >= 0 && !adapter.getMessages()[index].isUser) {
                        val messages = adapter.getMessages().toMutableList()
                        messages[index] = ChatMessage(response, false)
                        adapter.notifyItemChanged(index)
                    }
                }
                updateCurrentSession(response, false)
                scrollToBottom()
            }
        }
    }

    private fun generateMockResponse(input: String): String {
        return when {
            input.lowercase().contains("привет") -> "Привет! Как дела? Чем могу помочь?"
            input.lowercase().contains("как дела") -> "У меня всё отлично! Спасибо, что спрашиваешь. А у тебя как?"
            input.lowercase().contains("пока") -> "До встречи! Было приятно пообщаться."
            input.lowercase().contains("спасибо") -> "Пожалуйста! Обращайся, если будут вопросы."
            else -> "Понял: \"$input\". Это интересно! Расскажи подробнее или задай другой вопрос."
        }
    }

    private fun scrollToBottom() {
        recyclerView.post {
            recyclerView.smoothScrollToPosition(adapter.itemCount - 1)
        }
    }
}