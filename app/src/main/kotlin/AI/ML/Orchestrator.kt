package AI.ML

import AI.ML.AIModels.ModelManager

object Router {
    private val keywordExperts = mapOf(
        "sentiment" to "sentiment_model",
        "topic" to "topic_model",
        "intent" to "intent_model",
        "spam" to "spam_model",
        "language" to "language_model",
        "math" to "math_model",
    )

    fun select(input: String): List<String> {
        val lower = input.lowercase()
        val chosen = keywordExperts.entries.filter {
            (k, _) -> lower.contains(k)
        }.map {
            it.value
        }.toMutableList()
        if (chosen.isEmpty()) chosen.add("content_analyzer")
        return chosen.distinct()
    }
}

object Aggregator {
    fun aggregate(results: List<Pair<String, Any>>): Map<String, Any> {
        val merged = linkedMapOf<String, Any>()
        merged["experts"] = results.map { 
            it.first 
        }
        merged["count"] = results.size
        merged["outputs"] = results.map { 
            mapOf("expert" to it.first, "result" to it.second) 
        }
        return merged
    }
}

class Orchestrator {
    private val modelManager = ModelManager()

    fun process(input: Any, requestId: String = "default"): Map<String, Any> {
        val frame = ContextFrameManager.getOrCreate(requestId, input)
        val text = input.toString()
        val expertNames = Router.select(text)
        val allModels = modelManager.getAllModels()

        val results = expertNames.mapNotNull { name ->
            val model = allModels[name] ?: return@mapNotNull null
            val result = model.predict(input)
            frame.put(name, result)
            frame.addExpert(name)
            name to result
        }
        val aggregated = Aggregator.aggregate(results)
        frame.put("aggregated", aggregated)
        println("[Orchestrator] Active context frames: ${ContextFrameManager.activeCount()}")
        val savedFrame = ContextFrameManager.getFrame(requestId)
        if (savedFrame != null) {
            frame.put("frame_retrieved", true)
        }
        ContextFrameManager.remove(requestId)
        val modelStatusList = MLService().getModelStatus()
        println("[Orchestrator] Model status count: ${modelStatusList.size}")

        return aggregated
    }

    fun getModelStatusForRequest(modelName: String): ModelStatus? {
        return MLService().getModelStatusInfo(modelName)
    }

    fun trainModelOnRequest(modelName: String, data: List<Any>): Boolean {
        return MLService().trainModel(modelName, data)
    }

    fun getModelManager(): ModelManager = modelManager
}