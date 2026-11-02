package ai.utils

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.concurrent.thread

@Serializable
data class UpdateManifest(
    val version: String,
    val releaseDate: String,
    val files: List<String>,
    val changelog: String = "",
    val minRequiredVersion: String? = null,
    val critical: Boolean = false,
    val fileSizes: Map<String, Long> = emptyMap(),
    val checksums: Map<String, String> = emptyMap()
)

@Serializable
data class UpdateStatus(
    val available: Boolean,
    val currentVersion: String,
    val newVersion: String? = null,
    val critical: Boolean = false,
    val changelog: String = "",
    val filesToUpdate: Int = 0,
    val totalSize: Long = 0L
)

class AppUpdater(
    private val currentVersion: String = "1.0.0",
    private val updateUrl: String? = null,
    private val autoCheckEnabled: Boolean = true,
    private val checkIntervalMinutes: Int = 30,
    private val appName: String = "Universal AI System"
) {
    val updateVersions = mutableMapOf<String, String>()
    val componentDirectories = mutableMapOf<String, String>()
    var lastUpdateCheck = 0L
    val componentsBasePath = "ai_components"

    var onUpdateAvailable: ((String, String) -> Unit)? = null
    var onUpdateProgress: ((Int, String) -> Unit)? = null
    var onUpdateComplete: ((Boolean, String?) -> Unit)? = null
    var onUpdateMessage: ((String, String) -> Unit)? = null

    init {
        logSystemInfo()
    }

    fun logSystemInfo() {
        println("=== $appName Update System ===")
        println("Current Version: $currentVersion")
        println("Update URL: $updateUrl")
        println("Auto-check: $autoCheckEnabled")
        println("Check Interval: $checkIntervalMinutes minutes")
        sendUpdateMessage("system_start", "Update system initialized: v$currentVersion")
    }

    fun sendUpdateMessage(type: String, message: String) {
        println("[UpdateMessage][$type] $message")
        onUpdateMessage?.invoke(type, message)
    }

    fun checkForUpdates(callback: (Boolean) -> Unit) {
        thread(isDaemon = true) {
            try {
                sendUpdateMessage("check_started", "Starting update check for $appName v$currentVersion")
                println("Checking for $appName updates...")

                val currentTime = System.currentTimeMillis()
                if (currentTime - lastUpdateCheck < checkIntervalMinutes * 60 * 1000) {
                    sendUpdateMessage("check_skipped", "Update check skipped - too frequent")
                    callback(false)
                    return@thread
                }

                lastUpdateCheck = currentTime
                val hasUpdates = performUpdateCheck()

                if (hasUpdates) {
                    sendUpdateMessage("updates_available", "New updates available for $appName")
                    println("$appName updates available")
                    callback(true)
                } else {
                    callback(false)
                }
            } catch (e: Exception) {
                println("Update check error: ${e.message}")
                callback(false)
            }
        }
    }

    private fun performUpdateCheck(): Boolean {
        return if (updateUrl.isNullOrBlank()) false else true
    }

    fun startBackgroundAutoUpdate() {
        thread(isDaemon = true) {
            sendUpdateMessage("background_update", "Starting background auto-update")
            println("Background auto-update started")
        }
    }

    fun shutdown() {
        println("[AppUpdater] Shutting down...")
    }
}

data class WebResult(val title: String, val snippet: String, val link: String)

data class AIResponse(
    val summaries: Map<String, String> = mutableMapOf(),
    val errors: Map<String, String> = mutableMapOf(),
    val results: Map<String, List<WebResult>> = mutableMapOf()
)

@Serializable
data class Heading(val level: Int, val text: String)

@Serializable
data class DataSection(
    val title: String,
    val headings: List<Heading>,
    val paragraphs: List<String>,
    val links: List<String> = emptyList(),
    val images: List<String> = emptyList(),
    @SerialName("meta_description")
    val metaDescription: String? = null
)

@Serializable
data class AnalysisSection(
    val headingCount: Int,
    val paragraphCount: Int,
    val linkCount: Int,
    val imageCount: Int,
    val totalTextLength: Int
)

@Serializable
data class Data(
    val data: DataSection,
    val analysis: AnalysisSection,
    val contentType: String,
    val sourceUrl: String,
    val timestamp: Long
)

class DataLoader(private val dataDir: String) {
    fun saveDataToZip(dataList: List<Data>, targetDir: String = dataDir) {
        println("[DataLoader] Saving ${dataList.size} items to $targetDir")
    }
}
