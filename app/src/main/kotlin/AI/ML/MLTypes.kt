package AI.ML

data class MemoryUsage(
    val totalGB: Double,
    val availableGB: Double,
    val usedPercent: Double,
    val modelsInMemory: Int,
)

data class ModelStatus(
    val categoriesLoaded: List<String>,
    val trainingHistoryCount: Int,
    val memoryUsage: MemoryUsage,
    val lastTraining: Map<String, Any>,
)

data class MLModelItem(
    var name: String = "",
    var type: String = "",
    var status: String = "",
    var accuracy: Double = 0.0,
    var description: String = "",
    var accuracyPercent: String = "",
)

interface MLModelService {
    val modelName: String
    fun predict(input: Any): Any
    fun train(data: List<Any>): Boolean
    fun getStatus(): ModelStatus
}

class MLModelServiceAdapter(private val model: AI.ML.MLModel) : MLModelService {
    override val modelName: String = model.modelName
    override fun predict(input: Any): Any = model.predict(input)
    override fun train(data: List<Any>): Boolean {
        try {
            model.train(data)
            model.save()
            return true
        } catch (e: Exception) {
            println("[MLModelServiceAdapter] train error: ${e.message}")
            return false
        }
    }
    override fun getStatus(): ModelStatus {
        val runtime = Runtime.getRuntime()
        val totalGB = runtime.maxMemory() / 1024.0 / 1024.0 / 1024.0
        val availableGB = runtime.freeMemory() / 1024.0 / 1024.0 / 1024.0
        val usedPercent = ((runtime.totalMemory() - runtime.freeMemory()) / runtime.maxMemory().toDouble()) * 100.0
        return ModelStatus(
            categoriesLoaded = listOf("default"),
            trainingHistoryCount = 0,
            memoryUsage = MemoryUsage(totalGB, availableGB, usedPercent, 1),
            lastTraining = mapOf("timestamp" to System.currentTimeMillis()),
        )
    }
}
