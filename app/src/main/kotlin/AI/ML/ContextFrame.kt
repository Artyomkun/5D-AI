package AI.ML

import java.util.concurrent.ConcurrentHashMap

class ContextFrame(
    val requestId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val input: Any,
    val results: MutableMap<String, Any> = mutableMapOf(),
    val expertsConsulted: MutableList<String> = mutableListOf(),
    val metadata: MutableMap<String, Any> = mutableMapOf(),
) {
    fun put(key: String, value: Any) {
        results[key] = value
    }

    fun get(key: String): Any? = results[key]

    fun addExpert(name: String) {
        if (!expertsConsulted.contains(name)) {
            expertsConsulted.add(name)
        }
    }

    fun toMap(): Map<String, Any> {
        return mapOf(
            "requestId" to requestId,
            "timestamp" to timestamp,
            "input" to input,
            "results" to results,
            "expertsConsulted" to expertsConsulted,
            "metadata" to metadata,
        )
    }
}

object ContextFrameManager {
    private val frames = ConcurrentHashMap<String, ContextFrame>()

    fun getOrCreate(requestId: String, input: Any): ContextFrame {
        return frames.getOrPut(requestId) {
            ContextFrame(requestId = requestId, input = input)
        }
    }

    fun getFrame(requestId: String): ContextFrame? = frames[requestId]

    fun remove(requestId: String) {
        frames.remove(requestId)
    }

    fun activeCount(): Int = frames.size
}