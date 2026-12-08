package AI.ML

import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.JsonNode
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class MLflowClient private constructor(
    private val baseUrl: String,
    private val client: OkHttpClient,
    private val mapper: ObjectMapper,
) {

    companion object {
        private const val ENV_URI = "MLFLOW_URI"
        private const val SYS_PROP_URI = "MAMMOE_MLFLOW_URI"
        private val JSON: MediaType = "application/json".toMediaType()

        @JvmStatic
        fun fromEnv(): MLflowClient {
            val uri = System.getProperty(SYS_PROP_URI)
                ?: System.getenv(ENV_URI)
                ?: throw IllegalStateException(
                    "MLFLOW_URI not set (system property or env var required)"
                )
            return MLflowClient(
                baseUrl = uri.trimEnd('/'),
                client = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS).build(),
                mapper = ObjectMapper(),
            )
        }
    }

    private fun postJson(path: String, body: Any?): JsonNode {
        val json = mapper.writeValueAsString(body)
        val requestBody = json.toByteArray(StandardCharsets.UTF_8).toRequestBody(JSON)
        val request = Request.Builder().url("$baseUrl$path").post(requestBody).header("Content-Type", "application/json").build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw RuntimeException(
                "MLflow POST $path failed: ${response.code} ${response.body.string()}"
            )
        }
        val rb = response.body
        return mapper.readTree(rb.byteStream())
    }

    private fun postRaw(path: String, body: Any?): Response {
        val json = mapper.writeValueAsString(body)
        val requestBody = json.toByteArray(StandardCharsets.UTF_8).toRequestBody(JSON)
        val request = Request.Builder().url("$baseUrl$path").post(requestBody).header("Content-Type", "application/json").build()
        return client.newCall(request).execute()
    }

    fun setExperimentName(name: String): String {
        val existing = tryGetExperimentIdByName(name)
        if (existing != null) return existing

        val response = postRaw("/api/1.0/mlflow/experiments/create", mapOf("name" to name))
        if (!response.isSuccessful) {
            throw RuntimeException(
                "MLflow experiments/create failed: ${response.code} ${response.body.string()}"
            )
        }
        val tree = mapper.readTree(response.body.byteStream())
        return tree.get("experiment_id")?.asString() ?: throw RuntimeException("No experiment_id")
    }

    private fun tryGetExperimentIdByName(name: String): String? {
        val response = postRaw("/api/1.0/mlflow/experiments/get-by-name", mapOf("experiment_name" to name))
        if (!response.isSuccessful) return null
        val tree = mapper.readTree(response.body.byteStream())
        val experiment = tree.get("experiment")
        return if (experiment?.get("experiment_id") == null) null
        else experiment.get("experiment_id").asString()
    }

    fun startRun(experimentId: String): String {
        val body = mapOf(
            "experiment_id" to experimentId,
            "start_time" to System.currentTimeMillis(),
        )
        val tree = postJson("/api/1.0/mlflow/runs/create", body)
        return tree.get("run").get("run_id").asString()
    }

    fun logParam(runId: String, key: String, value: String) {
        postJson("/api/1.0/mlflow/runs/log-parameter",
            mapOf("run_id" to runId, "key" to key, "value" to value))
    }

    fun logBatch(
        runId: String,
        params: List<Pair<String, String>> = emptyList(),
        metrics: List<Metric> = emptyList(),
    ) {
        postJson("/api/1.0/mlflow/runs/log-batch",
            mapOf(
                "run_id" to runId,
                "params" to params.map { (k, v) -> mapOf("key" to k, "value" to v) },
                "metrics" to metrics.map { m ->
                    mapOf(
                        "key" to m.key,
                        "value" to m.value,
                        "timestamp" to m.timestamp,
                        "step" to m.step,
                    )
                },
                "tags" to emptyList<Map<String, String>>(),
            ))
    }

    fun logMetric(runId: String, key: String, value: Double, timestamp: Long, step: Long) {
        postJson("/api/1.0/mlflow/runs/log-metric",
            mapOf(
                "run_id" to runId,
                "key" to key,
                "value" to value,
                "timestamp" to timestamp,
                "step" to step,
            ))
    }

    fun getMetricHistory(runId: String, key: String): List<MetricHistory> {
        val url = HttpUrlBuilder("$baseUrl/api/1.0/mlflow/metrics/get-history").add("run_id", runId).add("metric_key", key).build()
        val request = Request.Builder().url(url).get().build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw RuntimeException(
                "MLflow get-metric-history failed: ${response.code} ${response.body.string()}"
            )
        }
        val tree = mapper.readTree(response.body.byteStream())
        val metricsNode = tree.get("metrics")
        val result = mutableListOf<MetricHistory>()
        if (metricsNode != null && metricsNode.isArray) {
            for (m in metricsNode) {
                result.add(
                    MetricHistory(
                        key = m.get("key")?.asString() ?: key,
                        value = m.get("value")?.asDouble() ?: 0.0,
                        timestamp = m.get("timestamp")?.asLong() ?: 0,
                        step = m.get("step")?.asLong() ?: 0,
                    )
                )
            }
        }
        return result
    }

    fun logArtifact(runId: String, localFile: File) {
        require(localFile.exists()) { "Artifact file not found: ${localFile.absolutePath}" }
        val bytes = localFile.readBytes()
        val contentType: MediaType = "application/octet-stream".toMediaType()
        val requestBody = MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("run_id", runId).addFormDataPart("path", localFile.name, bytes.toRequestBody(contentType)).build()
        val request = Request.Builder().url("$baseUrl/api/1.0/mlflow/runs/log-artifact").post(requestBody).build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw RuntimeException(
                "MLflow log-artifact failed: ${response.code} ${response.body.string()}"
            )
        }
    }

    fun setTag(runId: String, key: String, value: String) {
        postJson("/api/1.0/mlflow/runs/set-tag",
            mapOf("run_id" to runId, "key" to key, "value" to value))
    }

    fun setExperimentTag(experimentId: String, key: String, value: String) {
        postJson("/api/1.0/mlflow/experiments/set-experiment-tag",
            mapOf("experiment_id" to experimentId, "key" to key, "value" to value))
    }

    data class Metric(
        val key: String,
        val value: Double,
        val timestamp: Long,
        val step: Long,
    )

    data class MetricHistory(
        val key: String,
        val value: Double,
        val timestamp: Long,
        val step: Long,
    )
}

private class HttpUrlBuilder(private val base: String) {
    private val params = mutableListOf<Pair<String, String>>()

    fun add(name: String, value: String): HttpUrlBuilder {
        params += name to value
        return this
    }

    fun build(): String {
        if (params.isEmpty()) return base
        val query = params.joinToString("&") { (k, v) -> "$k=$v" }
        return "$base?$query"
    }
}
