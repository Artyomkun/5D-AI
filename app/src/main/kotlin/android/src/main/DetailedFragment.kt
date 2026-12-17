package android.src.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import android.speech.RecognizerIntent
import androidx.appcompat.widget.Toolbar
import androidx.constraintlayout.motion.widget.MotionLayout
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import android.src.main.auth.AuthRepository
import android.src.main.data.AppDatabase
import android.src.main.data.ChatRepository
import androidx.activity.result.contract.ActivityResultContracts
import com.github.florent37.expectanim.ExpectAnim
import com.github.florent37.expectanim.core.Expectations
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

class DetailedFragment: Fragment() {
    private lateinit var adapter: ChatAdapter
    private lateinit var chatListAdapter: ChatListAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var chatListRecyclerView: RecyclerView
    private lateinit var messageInput: EditText
    private lateinit var sendButton: ImageButton
    private lateinit var btnAdd: ImageButton
    private lateinit var btnMic: ImageButton
    private lateinit var btnThinking: ImageButton
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toolbar: Toolbar
    private lateinit var motionLayout: MotionLayout
    private lateinit var avatarView: View

    private val authRepository: AuthRepository by lazy {
        (requireActivity() as MainActivity).authRepository
    }

    private var animAtEnd = true
    private var drawerAnimating = false

    private val chatSessions = mutableListOf<ChatSession>()
    private var currentSessionId: String? = null
    private val filePickerLauncher =
        registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            uri?.let {
                handleSelectedFile(it)
            }
        }

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) 
        { isGranted ->
            if (isGranted) {
                startVoiceInput()
            } else {
                showToast("Доступ к микрофону запрещён")
            }
        }

    private val voiceInputLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) 
        { result ->
            when (result.resultCode) {
                android.app.Activity.RESULT_OK -> {
                    val data = result.data
                    if (data != null) {
                        val matches = data.getStringArrayListExtra(
                            RecognizerIntent.EXTRA_RESULTS
                        )
                        matches?.firstOrNull()?.let { text ->
                            messageInput.setText(text)
                        }
                    }
                }
            }
        }

    private val chatRepository by lazy {
        ChatRepository(AppDatabase.getInstance(requireContext(),).chatDao())
    }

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
        btnAdd = view.findViewById(R.id.btnAdd)
        btnMic = view.findViewById(R.id.btnMic)
        btnThinking = view.findViewById(R.id.btnThinking)

        setupToolbar()
        setupChatList()
        setupChat()
        setupDrawerAnimation()
        setupMotionLayout()
        setupLogout(view)
        viewLifecycleOwner.lifecycleScope.launch {
            val guestMessage = arguments?.getString("guest_message")
            if (!guestMessage.isNullOrEmpty()) {
                openGuestChat(guestMessage)
            } else {
                val savedSessions = chatRepository.getSessions()
                if (savedSessions.isNotEmpty()) {
                    chatSessions.addAll(savedSessions)
                    chatListAdapter.setSessions(chatSessions)
                    selectChat(chatSessions[0])
                } else {
                    createNewChat()
                }
            }
        }
    }

    private fun setupLogout(view: View) {
        view.findViewById<View>(R.id.btnLogout).setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Выход из профиля").setMessage("Все токены сессии и локальные данные чата будут удалены. Продолжить?").setPositiveButton("Выйти") { _, _ ->
                val appContext = requireContext().applicationContext
                lifecycleScope.launch {
                    val dao = AppDatabase.getInstance(appContext,).chatDao()
                    dao.deleteAllSessions()
                    authRepository.logoutAndClearAll()
                    if (!isAdded) return@launch
                    parentFragmentManager.beginTransaction().setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out).replace(R.id.container, StartFragment()).commitAllowingStateLoss()
                }
            }.setNegativeButton("Отмена") { _, _ -> }.create().show()
        }
    }

    private fun setupMotionLayout() {
        motionLayout = requireView().findViewById(R.id.motionLayout)
        avatarView = requireView().findViewById(R.id.image)

        avatarView.setOnClickListener {
            animAtEnd = !animAtEnd
            if (animAtEnd) {
                motionLayout.transitionToEnd()
            } else {
                motionLayout.transitionToStart()
            }
        }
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
        drawerLayout.setScrimColor(0x99000000.toInt())
        drawerLayout.addDrawerListener(object : DrawerLayout.DrawerListener {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {}
            override fun onDrawerOpened(drawerView: View) {
                drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED, GravityCompat.START)
            }
            override fun onDrawerClosed(drawerView: View) {
                drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED, GravityCompat.START)
            }
            override fun onDrawerStateChanged(newState: Int) {
                drawerAnimating = newState != DrawerLayout.STATE_IDLE
                if (newState == DrawerLayout.STATE_IDLE) {
                    drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED, GravityCompat.START)
                }
            }
        })
    }

    private fun toggleDrawer() {
        if (drawerAnimating) return
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, GravityCompat.START)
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

        btnAdd.setOnClickListener {
            showAttachmentMenu()
        }

        btnMic.setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
            ) {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                startVoiceInput()
            }
        }

        btnThinking.setOnClickListener {
            // TODO: реализовать режим размышления (флаг + передача в processAiResponse)
            showToast("Режим размышления включён")
        }
    }

    private fun openFilePicker() {
        filePickerLauncher.launch(arrayOf("*/*"))
    }

    private fun handleSelectedFile(uri: Uri) {
        val fileName = uri.lastPathSegment?.let { Uri.decode(it) } ?: "файл"
        val message = ChatMessage("📎 Файл: $fileName", true)

        adapter.addMessage(message)
        scrollToBottom()

        currentSessionId?.let { sessionId ->
            viewLifecycleOwner.lifecycleScope.launch {
                chatRepository.addMessage(sessionId, message)
                updateSession(sessionId, "Файл: $fileName", true)
                processAiResponse("Файл отправлен: $fileName")
            }
        }
    }

    private fun showAttachmentMenu() {
        if (!isAdded) return
        androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Прикрепить").setItems(arrayOf("Файл", "Голосовой ввод")) { _, which ->
            when (which) {
                0 -> {
                    openFilePicker()
                }

                1 -> {
                    if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        startVoiceInput()
                    }
                }
            }
        }.show()
    }

    private fun startVoiceInput() {
        if (!isAdded) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Говорите...")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }

        try {
            voiceInputLauncher.launch(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            showToast("Распознавание речи недоступно")
        } catch (e: Exception) {
            showToast("Ошибка голосового ввода: ${e.message}")
        }
    }

    private fun createNewChat() {
        val session = ChatSession.createNew("Чат ${chatSessions.size + 1}")
        chatSessions.add(0, session)
        chatListAdapter.setSessions(chatSessions)
        viewLifecycleOwner.lifecycleScope.launch {
            chatRepository.addSession(session)
        }
        selectChat(session)
    }

    private fun selectChat(session: ChatSession) {
        currentSessionId = session.id
        chatListAdapter.selectSession(session.id)
        adapter.clearMessages()
        viewLifecycleOwner.lifecycleScope.launch {
            val savedMessages = chatRepository.getMessages(session.id)
            if (currentSessionId != session.id) return@launch
            if (savedMessages.isEmpty()) {
                val greeting = ChatMessage("Привет! Я AI-ассистент. Чем могу помочь?", false)
                adapter.addMessage(greeting)
                chatRepository.addMessage(session.id, greeting)
            } else {
                savedMessages.forEach { 
                    adapter.addMessage(it)
                }
            }
            scrollToBottom()
        }
    }

    private fun openGuestChat(guestMessage: String) {
        val session = ChatSession.createNew("Гость")
        chatSessions.add(0, session)
        chatListAdapter.setSessions(chatSessions)
        currentSessionId = session.id
        chatListAdapter.selectSession(session.id)
        adapter.clearMessages()

        val userMsg = ChatMessage(guestMessage, true)
        adapter.addMessage(userMsg)
        scrollToBottom()

        viewLifecycleOwner.lifecycleScope.launch {
            chatRepository.addSession(session)
            chatRepository.addMessage(session.id, userMsg)
            updateSession(session.id, guestMessage, true)
            processAiResponse(guestMessage)
        }
    }

    private fun deleteChat(session: ChatSession) {
        chatSessions.removeAll { 
            it.id == session.id 
        }
        chatListAdapter.removeSession(session.id)
        viewLifecycleOwner.lifecycleScope.launch {
            chatRepository.deleteSession(session.id)
        }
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

        val message = ChatMessage(text, true)
        adapter.addMessage(message)
        messageInput.text.clear()
        scrollToBottom()

        currentSessionId?.let { sessionId ->
            viewLifecycleOwner.lifecycleScope.launch { 
                chatRepository.addMessage(sessionId, message)
            }
        }
        updateSession(currentSessionId, text, true)
        processAiResponse(text)
    }

    private fun updateSession(sessionId: String?, lastMessage: String, isUser: Boolean) {
        sessionId?.let { id ->
            val index = chatSessions.indexOfFirst { it.id == id }
            if (index >= 0) {
                val updated = chatSessions[index].copy(
                    lastMessage = if (isUser) "Вы: $lastMessage" else lastMessage,
                    timestamp = System.currentTimeMillis(),
                    messageCount = chatSessions[index].messageCount + 1
                )
                chatSessions[index] = updated
                chatListAdapter.updateSession(updated)
                viewLifecycleOwner.lifecycleScope.launch { 
                    chatRepository.updateSession(updated) 
                }
            }
        }
    }

    private fun processAiResponse(userMessage: String) {
        val sessionId = currentSessionId ?: return

        val typingMessage = ChatMessage("...", false)
        adapter.addMessage(typingMessage)
        scrollToBottom()

        viewLifecycleOwner.lifecycleScope.launch {
            delay(600.milliseconds)
            val response = generateMockResponse(userMessage)
            val botMessage = ChatMessage(response, false)
            chatRepository.addMessage(sessionId, botMessage)

            updateSession(sessionId, response, false)

            if (currentSessionId != sessionId) return@launch

            val index = adapter.indexOfMessageId(typingMessage.id)
            val currentMessages = adapter.getMessages()
            if (index in currentMessages.indices && currentMessages[index].id == typingMessage.id) {
                adapter.replaceMessage(index, botMessage)
                revealMessage(index)
                scrollToBottom()
            }
        }
    }

    private fun generateMockResponse(input: String): String {
        return when {
            input.lowercase(Locale.ROOT).contains("привет") -> "Привет! Как дела? Чем могу помочь?"
            input.lowercase(Locale.ROOT).contains("как дела") -> "У меня всё отлично! Спасибо, что спрашиваешь. А у тебя как?"
            input.lowercase(Locale.ROOT).contains("пока") -> "До встречи! Было приятно пообщаться."
            input.lowercase(Locale.ROOT).contains("спасибо") -> "Пожалуйста! Обращайся, если будут вопросы."
            else -> "Понял: \"$input\". Это интересно! Расскажи подробнее или задай другой вопрос."
        }
    }

    private fun scrollToBottom() {
        recyclerView.post {
            recyclerView.smoothScrollToPosition(adapter.itemCount - 1)
        }
    }

    private fun revealMessage(position: Int) {
        recyclerView.post {
            val holder = recyclerView.findViewHolderForAdapterPosition(position) ?: return@post
            val view = holder.itemView
            view.scaleX = 0.4f
            view.scaleY = 0.4f
            view.alpha = 0f
            ExpectAnim().expect(view).toBe(
                Expectations.scale(1f, 1f),
                Expectations.alpha(1f)
            ).toAnimation().setDuration(500).start()
        }
    }

    private fun showToast(message: String) {
        if (!isAdded) return
        Toast.makeText(requireContext().applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}
