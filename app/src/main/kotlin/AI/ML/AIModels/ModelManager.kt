package AI.ML.AIModels

import AI.ML.MLModel
import AI.ML.ModelFactory
import java.time.format.DateTimeFormatter
import java.time.LocalDateTime
import kotlinx.serialization.json.*
import java.io.File

class JsonUtils {
    fun toJson(obj: Any) = Json.encodeToString(obj)
    inline fun <reified T> fromJson(json: String) = Json.decodeFromString<T>(json)
}

class TextAnalysisUtils {
    fun analyzeContent(text: String) = mapOf(
        "word_count" to text.split("\\s+".toRegex()).size,
        "sentence_count" to text.split('.').count { it.isNotBlank() },
        "content_quality" to when {
            text.length > 1000 -> "high"
            text.length > 500 -> "medium"
            else -> "low"
        }
    )

    fun extractKeywords(text: String): List<String> {
        return text.split("\\s+".toRegex())
            .filter { it.length > 3 }
            .take(10)
            .distinct()
    }
}

class DataProcessor {
    fun processWebData(data: Map<String, Any>): Map<String, Any> {
        val title = data["title"] as? String ?: ""
        val content = data["content"] as? String ?: ""
        val url = data["url"] as? String ?: ""

        val analysis = TextAnalysisUtils().analyzeContent(content)
        val keywords = TextAnalysisUtils().extractKeywords("$title $content")

        return mapOf(
            "source" to url,
            "title" to title,
            "content_preview" to content.take(200) + if (content.length > 200) "..." else "",
            "analysis" to analysis,
            "keywords" to keywords,
            "processed_at" to LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            "content_length" to content.length
        )
    }

    fun processMultipleData(dataList: List<Map<String, Any>>): List<Map<String, Any>> {
        return dataList.map { processWebData(it) }
    }
}

class ContentClassifier {
    private val categories = listOf("technology", "science", "business", "health", "entertainment")

    fun classifyContent(content: String): String {
        val text = content.lowercase()
        return when {
            text.contains("tech") || text.contains("ai") || text.contains("software") -> "technology"
            text.contains("research") || text.contains("study") || text.contains("scient") -> "science"
            text.contains("business") || text.contains("market") || text.contains("company") -> "business"
            text.contains("health") || text.contains("medical") || text.contains("doctor") -> "health"
            text.contains("movie") || text.contains("music") || text.contains("game") -> "entertainment"
            else -> "general"
        }
    }

    fun getContentStats(processedData: List<Map<String, Any>>): Map<String, Any> {
        val categoriesCount = mutableMapOf<String, Int>()
        var totalContentLength = 0

        processedData.forEach { data ->
            val content = data["content_preview"] as? String ?: ""
            val category = classifyContent(content)
            categoriesCount[category] = categoriesCount.getOrDefault(category, 0) + 1
            totalContentLength += content.length
        }

        return mapOf(
            "total_items" to processedData.size,
            "categories_distribution" to categoriesCount,
            "average_content_length" to if (processedData.isNotEmpty()) totalContentLength / processedData.size else 0,
            "processed_at" to LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        )
    }
}

class ModelManager(val dataDir: String = "ai_data") {

    private val prettyJson = Json { prettyPrint = true }
    val dataProcessor = DataProcessor()
    val contentClassifier = ContentClassifier()
    val processedData = mutableListOf<Map<String, Any>>()

    init { File(dataDir).takeIf { !it.exists() }?.mkdirs() }

    fun processWebData(webData: Map<String, Any>): Map<String, Any> {
        val result = dataProcessor.processWebData(webData)
        processedData.add(result)
        saveProcessedData()
        return result
    }

    fun processBatchData(dataList: List<Map<String, Any>>): Map<String, Any> {
        val results = dataProcessor.processMultipleData(dataList)
        processedData.addAll(results)
        saveProcessedData()

        return mapOf(
            "processed_count" to results.size,
            "stats" to contentClassifier.getContentStats(results),
            "status" to "completed"
        )
    }

    fun getDataStats(): Map<String, Any> {
        return contentClassifier.getContentStats(processedData) + mapOf(
            "total_processed" to processedData.size,
            "data_directory" to dataDir
        )
    }

    fun exportData(format: String = "json"): String {
        return when (format) {
            "json" -> prettyJson.encodeToString(processedData)
            "csv" -> convertToCsv()
            else -> "Unsupported format: $format"
        }
    }

    private fun convertToCsv(): String {
        if (processedData.isEmpty()) return ""

        val headers = listOf("title", "source", "content_length", "keywords")
        val csv = StringBuilder(headers.joinToString(",") + "\n")

        processedData.forEach { data ->
            val row = listOf(
                "\"${(data["title"] as? String ?: "").replace("\"", "\"\"")}\"",
                "\"${(data["source"] as? String ?: "").replace("\"", "\"\"")}\"",
                data["content_length"].toString(),
                "\"${(data["keywords"] as? List<*> ?: emptyList<List<*>>()).joinToString(";")}\""
            )
            csv.append(row.joinToString(",") + "\n")
        }

        return csv.toString()
    }

    private fun saveProcessedData() {
        val dataFile = File("$dataDir/processed_data.json")
        dataFile.writeText(prettyJson.encodeToString(processedData))
    }

    fun loadProcessedData() {
        val dataFile = File("$dataDir/processed_data.json")
        if (dataFile.exists()) {
            processedData.clear()
            processedData.addAll(Json.decodeFromString<List<Map<String, Any>>>(dataFile.readText()))
        }
    }

    fun clearData() {
        processedData.clear()
        File("$dataDir/processed_data.json").takeIf { it.exists() }?.delete()
    }

    /** Возвращает все зарегистрированные ML-модели */
    fun getAllModels(): Map<String, Any> {
        return ModelFactory.create("sentiment_model")?.let { 
            mapOf(
                "sentiment_model" to it,
                "spam_model" to ModelFactory.create("spam_model")!!,
                "language_model" to ModelFactory.create("language_model")!!,
                "content_analyzer" to ModelFactory.create("content_analyzer")!!,
                "topic_model" to ModelFactory.create("topic_model")!!,
                "intent_model" to ModelFactory.create("intent_model")!!,
                "math_model" to ModelFactory.create("math_model")!!,
                "physics_model" to ModelFactory.create("physics_model")!!,
                "biology_model" to ModelFactory.create("biology_model")!!,
                "chemistry_model" to ModelFactory.create("chemistry_model")!!,
                "sub_model" to ModelFactory.create("sub_model")!!,
            )
        } ?: emptyMap()
    }

    /** Инициализировать всю систему моделей */
    fun initializeFullSystem(): Map<String, Any> {
        val models = getAllModels()
        models.values.forEach { model ->
            if (model is MLModel) {
                if (model.layers.isEmpty()) {
                    model.initLayers(32, 16, 1)
                }
            }
        }
        return mapOf("initialized" to true, "models" to models.keys)
    }}
