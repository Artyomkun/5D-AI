package AI.Utils

import AI.Core.UniversalAIApp
import AI.ML.MLService
import io.modelcontextprotocol.json.McpJsonDefaults
import io.modelcontextprotocol.server.McpServer as SdkMcpServer
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification
import io.modelcontextprotocol.server.McpSyncServerExchange
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider
import io.modelcontextprotocol.spec.McpSchema
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.modelcontextprotocol.spec.McpSchema.GetPromptRequest
import io.modelcontextprotocol.spec.McpSchema.GetPromptResult
import io.modelcontextprotocol.spec.McpSchema.Prompt
import io.modelcontextprotocol.spec.McpSchema.PromptMessage
import io.modelcontextprotocol.spec.McpSchema.ReadResourceRequest
import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult
import io.modelcontextprotocol.spec.McpSchema.Resource
import io.modelcontextprotocol.spec.McpSchema.Role
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities
import io.modelcontextprotocol.spec.McpSchema.TextContent
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents
import org.slf4j.LoggerFactory
import kotlin.concurrent.thread
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class McpServerConfig(
    val name: String = "universal-ai-server",
    val version: String = "1.0.0",
    val instructions: String = "Universal AI MCP server — chat, learning, knowledge resources and prompts.",
    val enableTools: Boolean = true,
    val enableResources: Boolean = true,
    val enablePrompts: Boolean = true
)

class McpServer private constructor(
    private val ai: UniversalAIApp,
    private val config: McpServerConfig = McpServerConfig()
) {

    private val logger = LoggerFactory.getLogger(McpServer::class.java)
    private val running = AtomicBoolean(false)
    private var serverThread: Thread? = null

    private val knowledgeBase = ConcurrentHashMap<String, String>()

    companion object {
        @Volatile private var instance: McpServer? = null

        fun getInstance(ai: UniversalAIApp): McpServer =
            instance ?: synchronized(this) {
                instance ?: McpServer(ai).also { instance = it }
            }
    }

    fun start() {
        if (running.getAndSet(true)) {
            logger.warn("MCP server already running")
            return
        }

        seedKnowledgeBase()

        serverThread = thread(name = "mcp-stdio-server", isDaemon = false) {
            try {
                runServer()
            } catch (e: Exception) {
                logger.error("MCP STDIO server crashed", e)
                running.set(false)
            }
        }

        logger.info("[McpServer] MCP STDIO server starting (name={}, version={})", config.name, config.version)
    }

    fun stop() {
        if (!running.get()) return
        running.set(false)
        serverThread?.interrupt()
        serverThread = null
        logger.info("[McpServer] MCP server stopped")
    }

    private fun runServer() {
        val transport = StdioServerTransportProvider(McpJsonDefaults.getMapper())

        SdkMcpServer.sync(transport)
            .serverInfo(config.name, config.version)
            .instructions(config.instructions)
            .capabilities(
                ServerCapabilities.builder()
                    .tools(config.enableTools)
                    .resources(config.enableResources, config.enableResources)
                    .prompts(config.enablePrompts)
                    .build()
            )
            .toolCall(buildChatTool()) { _: McpSyncServerExchange, request: CallToolRequest ->
                handleChat(request)
            }
            .toolCall(buildLearnTool()) { _: McpSyncServerExchange, request: CallToolRequest ->
                handleLearn(request)
            }
            .toolCall(buildSystemInfoTool()) { _: McpSyncServerExchange, _: CallToolRequest ->
                handleSystemInfo()
            }
            .toolCall(buildAnalyzeTool()) { _: McpSyncServerExchange, request: CallToolRequest ->
                handleAnalyze(request)
            }
            .resources(
                listOf(
                    SyncResourceSpecification(
                        Resource.builder("knowledge://{topic}", "База знаний")
                            .description("Ресурс базы знаний моего ИИ")
                            .build()
                    ) { _: McpSyncServerExchange, readRequest: ReadResourceRequest ->
                        handleReadResource(readRequest)
                    }
                )
            )
            .prompts(
                listOf(
                    SyncPromptSpecification(
                        Prompt.builder("chat-prompt")
                            .description("Шаблон промпта для чата с ИИ")
                            .build()
                    ) { _: McpSyncServerExchange, getPromptRequest: GetPromptRequest ->
                        handleGetPrompt(getPromptRequest)
                    }
                )
            )
            .build()

        logger.info("[McpServer] STDIO MCP server started ({} {})", config.name, config.version)

        while (running.get()) {
            Thread.sleep(1000)
        }
    }

    private fun buildChatTool(): McpSchema.Tool =
        McpSchema.Tool.builder(
            "chat",
            mapOf(
                "type" to "object",
                "properties" to mapOf(
                    "message" to mapOf(
                        "type" to "string",
                        "description" to "Сообщение для ИИ"
                    ),
                    "context" to mapOf(
                        "type" to "string",
                        "description" to "Дополнительный контекст (опционально)"
                    )
                ),
                "required" to listOf("message")
            )
        )
        .title("Чат с ИИ")
        .description("Отправить сообщение ИИ и получить ответ с анализом")
        .build()

    private fun handleChat(request: CallToolRequest): CallToolResult {
        return try {
            val message = request.arguments["message"]?.toString()
                ?: throw IllegalArgumentException("Поле 'message' обязательно")
            val context = request.arguments["context"]?.toString()
            val fullMessage = if (context?.isNotBlank() == true) "[$context] $message" else message
            val response = ai.processMessage(fullMessage)

            CallToolResult.builder()
                .content(listOf(TextContent.builder(response).build()))
                .structuredContent(mapOf(
                    "response" to response,
                    "timestamp" to System.currentTimeMillis(),
                    "tool" to "chat"
                ))
                .isError(false)
                .build()
        } catch (e: Exception) {
            logger.error("Chat tool error", e)
            CallToolResult.builder()
                .content(listOf(TextContent.builder("Ошибка обработки чата: ${e.message}").build()))
                .isError(true)
                .build()
        }
    }

    private fun buildLearnTool(): McpSchema.Tool =
        McpSchema.Tool.builder(
            "learn",
            mapOf(
                "type" to "object",
                "properties" to mapOf(
                    "topic" to mapOf(
                        "type" to "string",
                        "description" to "Тема для обучения"
                    ),
                    "information" to mapOf(
                        "type" to "string",
                        "description" to "Информация для запоминания"
                    )
                ),
                "required" to listOf("topic", "information")
            )
        )
        .title("Обучить ИИ")
        .description("Запомнить новую информацию по теме в базе знаний")
        .build()

    private fun handleLearn(request: CallToolRequest): CallToolResult {
        return try {
            val topic = request.arguments["topic"]?.toString()
                ?: throw IllegalArgumentException("Поле 'topic' обязательно")
            val information = request.arguments["information"]?.toString()
                ?: throw IllegalArgumentException("Поле 'information' обязательно")

            knowledgeBase[topic] = information
            ai.learnNewInformation(topic, information)

            CallToolResult.builder()
                .content(listOf(TextContent.builder("Изучено и сохранено: $topic").build()))
                .structuredContent(mapOf("status" to "learned", "topic" to topic))
                .isError(false)
                .build()
        } catch (e: Exception) {
            logger.error("Learn tool error", e)
            CallToolResult.builder()
                .content(listOf(TextContent.builder("Ошибка обучения: ${e.message}").build()))
                .isError(true)
                .build()
        }
    }

    private fun buildSystemInfoTool(): McpSchema.Tool =
        McpSchema.Tool.builder(
            "system_info",
            mapOf(
                "type" to "object",
                "properties" to mapOf<String, Any?>(),
                "required" to emptyList<String>()
            )
        )
        .title("Системная информация")
        .description("Получить информацию о состоянии ИИ-системы")
        .build()

    private fun handleSystemInfo(): CallToolResult {
        return try {
            val info = ai.getSystemInfo()
            CallToolResult.builder().content(listOf(TextContent.builder(info.toString()).build())).structuredContent(info).isError(false).build()
        } catch (e: Exception) {
            logger.error("System info tool error", e)
            CallToolResult.builder().content(listOf(TextContent.builder("Ошибка получения системной информации: ${e.message}").build())).isError(true).build()
        }
    }


    private fun buildAnalyzeTool(): McpSchema.Tool =
        McpSchema.Tool.builder(
            "analyze",
            mapOf(
                "type" to "object",
                "properties" to mapOf(
                    "text" to mapOf(
                        "type" to "string",
                        "description" to "Текст для ML-анализа"
                    )
                ),
                "required" to listOf("text")
            )
        )
        .title("ML-анализ текста")
        .description("Анализировать текст через MLService (sentiment, spam, язык, контент)")
        .build()

    private fun handleAnalyze(request: CallToolRequest): CallToolResult {
        return try {
            val text = request.arguments["text"]?.toString() ?: throw IllegalArgumentException("Поле 'text' обязательно")
            val mlService = MLService()
            val analysis = mlService.analyzeText(text)

            CallToolResult.builder().content(listOf(TextContent.builder(analysis.toString()).build())).structuredContent(mapOf("analysis" to analysis, "timestamp" to System.currentTimeMillis(), "tool" to "analyze")).isError(false).build()
        } catch (e: Exception) {
            logger.error("Analyze tool error", e)
            CallToolResult.builder().content(listOf(TextContent.builder("Ошибка ML-анализа: ${e.message}").build())).isError(true).build()
        }
    }
    private fun seedKnowledgeBase() {
        knowledgeBase["welcome"] = "Добро пожаловать в Universal AI. Доступные инструменты: chat, learn, system_info."
        knowledgeBase["mcp"] = "MCP (Model Context Protocol) — стандарт для подключения ИИ к инструментам и данным."
        knowledgeBase["kotlin"] = "Kotlin — современный язык программирования для JVM, используется в этом проекте."
    }

    private fun handleReadResource(readRequest: ReadResourceRequest): ReadResourceResult {
        val uri = readRequest.uri
        val topic = uri.removePrefix("knowledge://")

        val content = knowledgeBase[topic]
            ?: "Информация по теме '$topic' не найдена в базе знаний."

        return ReadResourceResult.builder(listOf(TextResourceContents.builder(uri, content).build())).build()
    }

    private fun handleGetPrompt(getPromptRequest: GetPromptRequest): GetPromptResult {
        val message = getPromptRequest.arguments["message"]?.toString()
            ?: "Пользователь не указал сообщение."

        return GetPromptResult.builder(
            listOf(
                PromptMessage.builder(
                    Role.USER,
                    TextContent.builder("Пользователь спрашивает: $message").build()
                ).build()
            )
        ).build()
    }
}
