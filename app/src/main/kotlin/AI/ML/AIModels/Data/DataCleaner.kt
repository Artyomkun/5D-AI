package AI.ML.AIModels.Data

import ai.utils.Data
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import java.io.File

class DataCleaner(val dataDir: String = "data") {

    fun getDataFiles(): List<File> {
        val dataDirFile = File(dataDir)
        if (!dataDirFile.exists()) {
            dataDirFile.mkdirs()
            return emptyList()
        }

        return dataDirFile.listFiles { file ->
            file.isFile && file.name.endsWith(".json")
        }?.toList() ?: emptyList()
    }

    fun cleanDataset(removeDuplicates: Boolean = true, removeLowQuality: Boolean = true): Map<String, Int> {
        val results = mutableMapOf<String, Int>()
        var removedCount = 0
        var processedCount = 0

        val dataFiles = getDataFiles()

        dataFiles.forEach { file ->
            try {
                val data = Json.decodeFromString<Data>(file.readText())

                var shouldRemove = false

                if (removeDuplicates && isDuplicate(data, file)) {
                    shouldRemove = true
                    results["duplicates_removed"] = results.getOrDefault("duplicates_removed", 0) + 1
                }

                if (removeLowQuality && isLowQuality(data)) {
                    shouldRemove = true
                    results["low_quality_removed"] = results.getOrDefault("low_quality_removed", 0) + 1
                }

                if (shouldRemove) {
                    file.delete()
                    removedCount++
                }
                processedCount++
            } catch (e: Exception) {
                results["error_files"] = results.getOrDefault("error_files", 0) + 1
            }
        }

        results["total_processed"] = processedCount
        results["total_removed"] = removedCount
        return results
    }

    private fun isDuplicate(data: Data, currentFile: File): Boolean {
        val dataFiles = getDataFiles()
        val currentHash = createContentHash(data)

        return dataFiles.any { otherFile ->
            otherFile != currentFile && try {
                val otherData = Json.decodeFromString<Data>(otherFile.readText())
                createContentHash(otherData) == currentHash
            } catch (e: Exception) {
                false
            }
        }
    }

    private fun isLowQuality(data: Data): Boolean {
        val totalText = data.data.title + data.data.paragraphs.joinToString(" ")
        return totalText.length < 50 || data.data.paragraphs.isEmpty() || data.analysis.totalTextLength < 100
    }

    fun removeOldData(daysOld: Int): Int {
        val cutoffTime = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(daysOld.toLong())
        var removedCount = 0
        var skippedCount = 0

        getDataFiles().forEach { file ->
            try {
                val data = Json.decodeFromString<Data>(file.readText())
                if (data.timestamp < cutoffTime) {
                    if (file.delete()) {
                        removedCount++
                    } else {
                        println("Failed to delete $file (locked or permission denied)")
                    }
                }
            } catch (e: Exception) {
                skippedCount++
                println("Skipped $file: ${e.message}")
            }
        }

        println("Removed $removedCount, skipped $skippedCount")
        return removedCount
    }

    fun validateDataset(): Map<String, Any> {
        val dataFiles = getDataFiles()
        val validationResults = mutableMapOf<String, Any>()
        val contentTypes = mutableMapOf<String, Int>()
        var totalTextLength = 0L
        var validFiles = 0

        dataFiles.forEach { file ->
            val data = try {
                Json.decodeFromString<Data>(file.readText())
            } catch (e: Exception) {
                println("Invalid JSON in $file: ${e.message}")
                return@forEach
            }

            try {
                contentTypes[data.contentType] = contentTypes.getOrDefault(data.contentType, 0) + 1
                totalTextLength += data.analysis.totalTextLength
                validFiles++
            } catch (e: Exception) {
                println("Failed to process $file: ${e.message}")
            }
        }

        validationResults["total_files"] = dataFiles.size
        validationResults["valid_files"] = validFiles
        validationResults["invalid_files"] = dataFiles.size - validFiles
        validationResults["content_types"] = contentTypes
        validationResults["avg_text_length"] = if (validFiles > 0) totalTextLength / validFiles else 0
        validationResults["data_quality"] = if (dataFiles.isEmpty()) "no_data" else if (validFiles.toDouble() / dataFiles.size > 0.8) "good" else "needs_improvement"

        return validationResults
    }

    fun createContentHash(data: Data): String {
        val content = data.data.title + data.data.paragraphs.joinToString("") + data.contentType
        return content.hashCode().toString()
    }

    fun batchClean(operations: List<CleaningOperation>): BatchCleaningResult {
        val results = BatchCleaningResult()

        operations.forEach { operation ->
            when (operation) {
                is CleaningOperation.RemoveDuplicates -> {
                    val result = cleanDataset(removeDuplicates = true, removeLowQuality = false)
                    results.operations[operation.name] = result
                }
                is CleaningOperation.RemoveLowQuality -> {
                    val result = cleanDataset(removeDuplicates = false, removeLowQuality = true)
                    results.operations[operation.name] = result
                }
                is CleaningOperation.RemoveOld -> {
                    val removed = removeOldData(operation.daysOld)
                    results.operations[operation.name] = removed
                }
                is CleaningOperation.Validate -> {
                    val result = validateDataset()
                    results.operations[operation.name] = result
                }
            }
        }

        return results
    }

    fun analyzeDuplicates(): DuplicateAnalysis {
        val dataFiles = getDataFiles()
        val contentMap = mutableMapOf<String, MutableList<String>>()

        var validFiles = 0
        var invalidFiles = 0

        dataFiles.forEach { file ->
            val data = try {
                Json.decodeFromString<Data>(file.readText())
            } catch (e: Exception) {
                invalidFiles++
                println("Skipped $file: ${e.message}")
                return@forEach
            }

            val contentHash = createContentHash(data)
            if (contentHash.isEmpty()) {
                println("Empty hash for $file")
                invalidFiles++
                return@forEach
            }

            contentMap.getOrPut(contentHash) { mutableListOf() }.add(file.name)
            validFiles++
        }

        println("Processed $validFiles files, skipped $invalidFiles")

        val duplicates = contentMap.filter { it.value.size > 1 }

        return DuplicateAnalysis(
            totalFiles = dataFiles.size,
            uniqueFiles = contentMap.size,
            duplicateGroups = duplicates.size,
            duplicateFiles = duplicates.values.sumOf { it.size - 1 },
            duplicateGroupsDetail = duplicates
        )
    }

    fun fixCommonIssues(): FixResult {
        val dataFiles = getDataFiles()
        val result = FixResult()

        dataFiles.forEach { file ->
            try {
                val data = Json.decodeFromString<Data>(file.readText())
                var fixedData = data

                if (data.contentType.isEmpty() || data.contentType == "unknown") {
                    fixedData = fixedData.copy(contentType = "general")
                    result.fixedContentTypes++
                }

                if (data.data.title.length > 200) {
                    fixedData = fixedData.copy(
                        data = fixedData.data.copy(
                            title = data.data.title.take(197) + "..."
                        )
                    )
                    result.fixedTitles++
                }

                if (fixedData != data) {
                    file.writeText(Json.encodeToString(fixedData))
                    result.fixedFiles++
                }

            } catch (e: Exception) {
                result.errors.add("Error fixing ${file.name}: ${e.message}")
            }
        }

        return result
    }
}

sealed class CleaningOperation {
    abstract val name: String

    object RemoveDuplicates : CleaningOperation() {
        override val name: String = "remove_duplicates"
    }

    object RemoveLowQuality : CleaningOperation() {
        override val name: String = "remove_low_quality"
    }

    data class RemoveOld(val daysOld: Int) : CleaningOperation() {
        override val name: String = "remove_old"
    }

    object Validate : CleaningOperation() {
        override val name: String = "validate"
    }
}

data class BatchCleaningResult(
    val operations: MutableMap<String, Any> = mutableMapOf()
)

data class DuplicateAnalysis(
    val totalFiles: Int,
    val uniqueFiles: Int,
    val duplicateGroups: Int,
    val duplicateFiles: Int,
    val duplicateGroupsDetail: Map<String, List<String>>
)

class FixResult {
    var fixedFiles: Int = 0
    var fixedContentTypes: Int = 0
    var fixedTitles: Int = 0
    val errors: MutableList<String> = mutableListOf()
}
