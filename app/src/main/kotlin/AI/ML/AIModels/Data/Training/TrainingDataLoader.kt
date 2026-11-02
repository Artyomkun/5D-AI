package AI.ML.AIModels.Data.Training

import kotlinx.serialization.json.Json
import mu.KLogger
import mu.KotlinLogging
import java.io.File
import java.nio.file.Paths

private val logger: KLogger = KotlinLogging.logger {}

class TrainingDataLoader(private val dataDir: String = defaultTrainingDataDir()) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun saveTrainingData(data: TrainingData) {
        try {
            val dir = File(dataDir)
            dir.mkdirs()

            val safeFilename = data.sourceUrl.replace(Regex("[^\\w\\-_.]"), "_").take(50)
            val filename = "training_${data.timestamp}_$safeFilename.json"
            val file = File(dir, filename)

            file.writeText(json.encodeToString(data))
            logger.info { "Saved training data: $filename (${data.contentType})" }
        } catch (e: Exception) {
            logger.error(e) { "Failed to save training data for ${data.sourceUrl}" }
        }
    }
}

private fun defaultTrainingDataDir(): String {
    val env = System.getenv("TRAINING_DATA_DIR")
    return if (!env.isNullOrBlank()) {
        env
    } else {
        Paths.get(System.getProperty("user.dir"), "AI", "data").toString()
    }
}
