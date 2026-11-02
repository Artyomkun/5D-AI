package AI.ML.AIModels.Data.Training

import ai.utils.AnalysisSection
import ai.utils.DataSection
import kotlinx.serialization.SerialName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import mu.KotlinLogging
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.math.abs

@Serializable
data class TrainingData(
    val data: DataSection,
    val analysis: AnalysisSection = deriveAnalysis(data),
    @SerialName("content_type") val contentType: String,
    @SerialName("source_url") val sourceUrl: String,
    val timestamp: Long
) {
    val textContent: String get() = TrainingDataManager.extractTextContent(data)

    fun isValid(minContentLength: Int = MIN_CONTENT_LENGTH): Boolean =
        textContent.trim().length >= minContentLength

    companion object {
        const val MIN_CONTENT_LENGTH: Int = 50
    }
}

private fun deriveAnalysis(data: DataSection): AnalysisSection = AnalysisSection(
    headingCount = data.headings.size,
    paragraphCount = data.paragraphs.size,
    linkCount = data.links.size,
    imageCount = data.images.size,
    totalTextLength = TrainingDataManager.extractTextContent(data).length
)

@Serializable
data class TrainingDataStatistics(
    val totalFiles: Int,
    val validFiles: Int,
    val invalidFiles: Int,
    val contentTypeDistribution: Map<String, Int>,
    val averageTextLength: Int
)

object TrainingDataManager {
    private const val TRAINING_PREFIX = "training_"
    private const val JSON_EXTENSION = ".json"
    private const val SAMPLES_RESOURCE = "/training_samples.json"
    private const val MAX_HEADINGS = 10
    private const val MAX_PARAGRAPHS = 5
    private const val DEFAULT_CONTENT_TYPE = "general"
    private val logger = KotlinLogging.logger {}
    private val REQUIRED_FIELDS = listOf("timestamp", "source_url", "content_type", "data")
    private val CONTENT_TYPE_HINTS = linkedMapOf(
        "news" to listOf("новости", "news", "события", "политика"),
        "ecommerce" to listOf("купить", "цена", "товар", "продажа", "магазин"),
        "blog" to listOf("блог", "статья", "автор", "мнение"),
        "technical" to listOf("технич", "программир", "код", "developer"),
        "educational" to listOf("обучен", "курс", "образован", "учеб")
    )

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private sealed interface FileOutcome {
        data object Valid : FileOutcome
        data class Fixed(val repaired: List<String>) : FileOutcome
        data class Corrupted(val reason: String, val cause: Throwable? = null) : FileOutcome
    }

    private sealed interface TextResult {
        data class Success(val text: String) : TextResult
        data class Failure(val reason: String, val cause: Throwable? = null) : TextResult
    }

    private val SAMPLES: List<TrainingData> by lazy { loadSamples() }

    fun defaultDataDir(): Path {
        val env = System.getenv("TRAINING_DATA_DIR")
        return if (!env.isNullOrBlank()) {
            Paths.get(env)
        } else {
            Paths.get(System.getProperty("user.dir"), "AI", "data")
        }
    }

    @JvmStatic
    fun fixTrainingData(dataDir: Path = defaultDataDir(), minValidFiles: Int = 10): Boolean {
        val dir = dataDir.toFile()
        if (!dir.isDirectory) {
            logger.error { "Директория данных не найдена: $dataDir" }
            return false
        }

        val files = trainingFiles(dataDir)
        if (files.isEmpty()) {
            logger.error { "Нет тренировочных файлов!" }
            return false
        }

        logger.info { "Найдено ${files.size} тренировочных файлов" }

        var validFiles = 0
        var fixedFiles = 0
        val corruptedByReason = linkedMapOf<String, Int>()

        for (file in files) {
            when (val outcome = processFile(file)) {
                is FileOutcome.Valid -> validFiles++

                is FileOutcome.Fixed -> {
                    fixedFiles++
                    validFiles++
                    logger.info { "Файл ${file.name}: исправлен, дописано ${outcome.repaired}" }
                }

                is FileOutcome.Corrupted -> {
                    corruptedByReason.merge(outcome.reason, 1, Int::plus)
                    val cause = outcome.cause
                    val errorType = if (cause == null) "—" else cause.javaClass.simpleName
                    logger.warn {
                        "Файл ${file.name} (${file.length()} байт) непригоден: ${outcome.reason} " +
                            "[тип ошибки: $errorType]"
                    }
                    if (cause != null) logger.debug(cause) { "Детали по ${file.name}" }
                }
            }
        }

        logger.info { "РЕЗУЛЬТАТЫ ПРОВЕРКИ:" }
        logger.info { "  Изначально валидных: ${validFiles - fixedFiles}" }
        logger.info { "  Исправленных:        $fixedFiles" }
        logger.info { "  Итого валидных:      $validFiles/${files.size}" }
        logger.info { "  Поврежденных:        ${corruptedByReason.values.sum()}" }
        corruptedByReason.forEach { (reason, count) -> logger.info { "    • $reason — $count" } }

        val success = validFiles >= minValidFiles
        if (success) {
            logger.info { "Проверка пройдена: достаточно валидных файлов ($validFiles >= $minValidFiles)" }
        } else {
            logger.warn { "Проверка не пройдена: недостаточно валидных файлов ($validFiles < $minValidFiles)" }
        }
        return success
    }

    fun extractTextContent(data: DataSection): String =
        joinText(
            title = data.title,
            description = data.metaDescription,
            headings = data.headings.map { it.text },
            paragraphs = data.paragraphs
        )

    internal fun fixMissingFields(obj: JsonObject, filename: String): Pair<JsonObject, List<String>> {
        val fields = LinkedHashMap<String, JsonElement>(obj)
        val repaired = mutableListOf<String>()

        if (!fields.fieldIsPresent("timestamp")) {
            fields["timestamp"] = JsonPrimitive(System.currentTimeMillis())
            repaired += "timestamp"
        }

        if (fields.stringOrNull("source_url").isNullOrBlank()) {
            fields["source_url"] = JsonPrimitive("unknown_${abs(filename.hashCode()) % 10_000}")
            repaired += "source_url"
        }

        if (fields.stringOrNull("content_type").isNullOrBlank()) {
            val text = (fields["data"] as? JsonObject)?.let { extractTextContent(it) }.orEmpty()
            val url = fields.stringOrNull("source_url").orEmpty()
            fields["content_type"] = JsonPrimitive(inferContentType(url, text))
            repaired += "content_type"
        }

        if (!fields.fieldIsPresent("data")) {
            fields["data"] = JsonObject(emptyMap())
            repaired += "data"
        }

        return JsonObject(fields) to repaired
    }

    internal fun inferContentType(sourceUrl: String, text: String): String {
        val haystack = "$sourceUrl $text".lowercase()
        for ((contentType, hints) in CONTENT_TYPE_HINTS) {
            if (hints.any(haystack::contains)) return contentType
        }
        return DEFAULT_CONTENT_TYPE
    }

    fun createSampleTrainingData(dataDir: Path = defaultDataDir(), numberOfSamples: Int = 5) {
        val samples = SAMPLES.take(numberOfSamples)
        if (samples.isEmpty()) {
            logger.warn { "Образцы недоступны: ресурс $SAMPLES_RESOURCE не загружен" }
            return
        }

        Files.createDirectories(dataDir)
        val now = System.currentTimeMillis()

        samples.forEachIndexed { index, sample ->
            val record = sample.copy(timestamp = now, sourceUrl = "sample_$index")
            val file = dataDir.resolve("training_sample_$index$JSON_EXTENSION").toFile()
            file.writeText(json.encodeToString(TrainingData.serializer(), record), Charsets.UTF_8)
            logger.info { "Создан образцовый файл: ${file.name}" }
        }

        logger.info { "Создано ${samples.size} образцовых файлов данных" }
    }

    fun analyzeTrainingData(dataDir: Path = defaultDataDir()): TrainingDataStatistics {
        val files = trainingFiles(dataDir)
        val distribution = mutableMapOf<String, Int>()
        var totalTextLength = 0
        var validFiles = 0
        var invalidFiles = 0

        files.forEach { file ->
            val text = when (val read = readText(file)) {
                is TextResult.Failure -> {
                    invalidFiles++
                    logger.warn { "Пропущен ${file.name}: ${read.reason}" }
                    return@forEach
                }
                is TextResult.Success -> read.text
            }

            val record = try {
                json.decodeFromString(TrainingData.serializer(), text)
            } catch (ex: SerializationException) {
                invalidFiles++
                logger.warn { "Пропущен ${file.name}: не соответствует схеме TrainingData (${ex.message})" }
                return@forEach
            }

            distribution.merge(record.contentType, 1, Int::plus)
            totalTextLength += record.textContent.length
            validFiles++
        }

        logger.info { "Обработано $validFiles файлов, пропущено $invalidFiles" }

        return TrainingDataStatistics(
            totalFiles = files.size,
            validFiles = validFiles,
            invalidFiles = invalidFiles,
            contentTypeDistribution = distribution,
            averageTextLength = if (validFiles > 0) totalTextLength / validFiles else 0
        )
    }

    private fun loadSamples(): List<TrainingData> {
        val stream = TrainingDataManager::class.java.getResourceAsStream(SAMPLES_RESOURCE)
        if (stream == null) {
            logger.warn { "Ресурс $SAMPLES_RESOURCE не найден — образцы недоступны" }
            return emptyList()
        }

        return try {
            stream.use { input ->
                json.decodeFromString(ListSerializer(TrainingData.serializer()), input.readBytes().decodeToString())
            }
        } catch (ex: SerializationException) {
            logger.error(ex) { "Ресурс $SAMPLES_RESOURCE повреждён: ${ex.message}" }
            emptyList()
        }
    }

    private fun trainingFiles(dataDir: Path): List<File> {
        val matched = dataDir.toFile().listFiles { f: File ->
            f.isFile && f.name.startsWith(TRAINING_PREFIX) && f.name.endsWith(JSON_EXTENSION)
        }
        return if (matched == null) emptyList() else matched.toList()
    }

    private fun processFile(file: File): FileOutcome = try {
        processFileChecked(file)
    } catch (ex: Exception) {
        FileOutcome.Corrupted("непредвиденная ошибка (${ex.javaClass.name}: ${ex.message})", ex)
    }

    private fun processFileChecked(file: File): FileOutcome {
        val text = when (val read = readText(file)) {
            is TextResult.Failure -> return FileOutcome.Corrupted(read.reason, read.cause)
            is TextResult.Success -> read.text
        }

        val element = try {
            json.parseToJsonElement(text)
        } catch (ex: SerializationException) {
            return FileOutcome.Corrupted("невалидный JSON (${ex.message})", ex)
        }

        val obj = element as? JsonObject
        if (obj == null) {
            return FileOutcome.Corrupted("корень — ${jsonKind(element)}, ожидался JSON-объект")
        }

        val missing = REQUIRED_FIELDS.filterNot { obj.fieldIsPresent(it) }
        if (missing.isEmpty()) {
            val data = obj["data"] as? JsonObject
            val textLength = if (data == null) 0 else extractTextContent(data).trim().length
            return if (textLength >= TrainingData.MIN_CONTENT_LENGTH) {
                FileOutcome.Valid
            } else {
                FileOutcome.Corrupted("мало текста в data: $textLength < ${TrainingData.MIN_CONTENT_LENGTH} символов")
            }
        }

        val (fixed, repaired) = fixMissingFields(obj, file.name)
        return try {
            file.writeText(json.encodeToString(JsonElement.serializer(), fixed), Charsets.UTF_8)
            FileOutcome.Fixed(repaired)
        } catch (ex: IOException) {
            FileOutcome.Corrupted("не удалось записать исправленный файл (${ex.javaClass.simpleName}: ${ex.message})", ex)
        } catch (ex: SecurityException) {
            FileOutcome.Corrupted("нет прав на запись исправленного файла (${ex.message})", ex)
        }
    }

    private fun readText(file: File): TextResult {
        val text = try {
            file.readText(Charsets.UTF_8)
        } catch (ex: IOException) {
            return TextResult.Failure("не читается (${ex.javaClass.simpleName}: ${ex.message})", ex)
        } catch (ex: SecurityException) {
            return TextResult.Failure("нет доступа на чтение (${ex.message})", ex)
        }

        if (text.isBlank()) {
            return TextResult.Failure("файл пуст")
        }

        return TextResult.Success(text.removePrefix("\uFEFF"))
    }

    private fun jsonKind(element: JsonElement): String = when (element) {
        is JsonObject -> "JSON-объект"
        is JsonArray -> "JSON-массив"
        is JsonNull -> "null"
        is JsonPrimitive -> if (element.isString) "строка" else "примитив"
    }

    private fun extractTextContent(data: JsonObject): String =
        joinText(
            title = data.stringOrNull("title"),
            description = data.stringOrNull("meta_description"),
            headings = (data["headings"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonObject)?.stringOrNull("text") },
            paragraphs = (data["paragraphs"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        )

    private fun joinText(
        title: String?,
        description: String?,
        headings: List<String>,
        paragraphs: List<String>
    ): String {
        val parts = mutableListOf<String>()

        title?.takeIf { it.isNotBlank() }?.let(parts::add)
        description?.takeIf { it.isNotBlank() }?.let(parts::add)

        headings.asSequence().take(MAX_HEADINGS)
            .filter { it.isNotBlank() }
            .forEach(parts::add)

        paragraphs.asSequence().take(MAX_PARAGRAPHS)
            .filter { it.isNotBlank() }
            .forEach(parts::add)

        return parts.joinToString(" ")
    }

    private fun Map<String, JsonElement>.fieldIsPresent(key: String): Boolean {
        val value = this[key]
        return value != null && value !is JsonNull
    }

    private fun Map<String, JsonElement>.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
