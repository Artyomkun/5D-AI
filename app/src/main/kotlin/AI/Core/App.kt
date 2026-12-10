package AI.Core

import AI.ML.MLService
import AI.Utils.AppUpdater
import AI.Utils.McpServer
import kotlinx.coroutines.*

class UniversalAIApp {
    private val updater = AppUpdater()

    external fun autoDiscoverAndInitialize()

    init {
        System.loadLibrary("bridge")
        autoDiscoverAndInitialize()
    }

    @OptIn(DelicateCoroutinesApi::class)
    fun startMcpServer() {
        GlobalScope.launch {
            try {
                println("[UniversalAIApp] Starting MCP server...")
                McpServer.getInstance(this@UniversalAIApp).start()
            } catch (e: Exception) {
                println("[UniversalAIApp] MCP server error: ${e.message}")
            }
        }
    }

    fun processMessage(message: String): String {
        return try {
            val mlService = MLService()
            val analysis = mlService.analyzeText(message)
            analysis.toString()
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }

    fun learnNewInformation(topic: String, information: String) {
        try {
            val mlService = MLService()
            val model = mlService.getModel("sentiment_model")
            model?.train(listOf("$topic: $information"))
            println("[UniversalAIApp] Learned: $topic")
        } catch (e: Exception) {
            println("[UniversalAIApp] Learn error: ${e.message}")
        }
    }

    fun checkUpdates() {
        updater.checkForUpdates { updated ->
            if (updated) {
                println("[UniversalAIApp] Updates available")
            } else {
                updater.startBackgroundAutoUpdate()
            }
        }
    }

    fun getSystemInfo(): Map<String, Any> {
        val mlService = MLService()
        return mlService.getSystemInfo()
    }

    fun shutdown() {
        println("[UniversalAIApp] Shutting down...")
        McpServer.getInstance(this).stop()
    }
}

fun main() {
    println("[App] Starting UniversalAIApp...")

    val app = UniversalAIApp()
    app.startMcpServer()
    app.checkUpdates()

    Runtime.getRuntime().addShutdownHook(Thread {
        app.shutdown()
    })

    println("[App] Running. Press Ctrl+C to stop.")
    Thread.currentThread().join()
}
