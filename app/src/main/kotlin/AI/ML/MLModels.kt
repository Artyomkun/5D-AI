package AI.ML

import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import org.bson.BsonBinaryReader
import org.bson.BsonBinaryWriter
import org.bson.codecs.Codec
import org.bson.codecs.DecoderContext
import org.bson.codecs.EncoderContext
import org.bson.codecs.kotlinx.BsonConfiguration
import org.bson.codecs.kotlinx.KotlinSerializerCodec
import org.bson.io.BasicOutputBuffer
import javax.imageio.ImageIO
import java.awt.image.BufferedImage
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.exp
import kotlin.math.tanh
import kotlin.random.Random

@Serializable
data class LayerData(
    val weights: List<List<Double>>,
    val biases: List<Double>,
    val activation: String,
    val neurons: Int,
)

@Serializable
data class ModelData(
    val modelName: String,
    val layers: List<LayerData>,
    val children: List<ModelData> = emptyList(),
    val version: String = "1.0",
)

data class NeuralLayer(
    val weights: List<List<Double>>,
    val biases: List<Double>,
    val activation: String,
    val neurons: Int,
)

object ModelFactory {
    val factories = mutableMapOf<String, () -> MLModel>()

    fun register(name: String, factory: () -> MLModel) {
        factories[name] = factory
    }

    fun create(name: String): MLModel? = factories[name]?.invoke()

    init {
        register("sentiment_model") { 
            MLSentimentModel() 
        }
        register("topic_model") { 
            MLTopicModel() 
        }
        register("intent_model") { 
            MLIntentClassificationModel() 
        }
        register("spam_model") { 
            MLSpamDetectionModel() 
        }
        register("language_model") {
            MLLanguageDetectionModel() 
        }
        register("content_analyzer") {
            MLContentAnalyzer() 
        }
        register("math_model") { 
            MLMathModel() 
        }
        register("physics_model") { 
            MLPhysicsModel() 
        }
        register("biology_model") {
            MLBiologyModel() 
        }
        register("chemistry_model") { 
            MLChemistryModel() 
        }
        register("psychology_model") { 
            MLPsychologyModel() 
        }
        register("vision_model") { 
            MLVisionModel() 
        }
    }
}

interface MLModel {
    val modelName: String
    var layers: MutableList<NeuralLayer>
    var children: MutableList<MLModel>

    fun predict(input: Any): Any
    fun train(data: List<Any>) {
        save()
    }
    fun save() { BsonSerializer.save(this) }
    fun load() { BsonSerializer.load(this) }

    fun forward(input: List<Double>): List<Double> {
        var current = input
        for ((weights, biases, activation) in layers) {
            current = weights.mapIndexed { i, row ->
                val sum = row.zip(current).sumOf { (w, x) -> w * x } + biases[i]
                activate(sum, activation)
            }
        }
        return current
    }

    fun trainOnBatch(
        samples: List<Pair<List<Double>, List<Double>>>,
        epochs: Int,
        learningRate: Double,
    ) {
        if (layers.isEmpty() || samples.isEmpty()) return

        repeat(epochs) {
            for ((x, y) in samples) {
                val activations = mutableListOf(x)
                val zs = mutableListOf<List<Double>>()
                var current = x
                for ((weights, biases, activation) in layers) {
                    val z = weights.mapIndexed { i, row ->
                        row.zip(current).sumOf { (w, xi) -> w * xi } + biases[i]
                    }
                    zs.add(z)
                    current = z.map { activate(it, activation) }
                    activations.add(current)
                }

                val output = activations.last()
                var delta = output.mapIndexed { i, o -> (o - y[i]) * 2.0 / y.size }

                for (i in layers.indices.reversed()) {
                    val layer = layers[i]
                    val inputAct = activations[i]

                    val gradW = delta.map { d -> inputAct.map { a -> d * a } }
                    val gradB = delta

                    if (i > 0) {
                        val prevLayer = layers[i - 1]
                        delta = prevLayer.weights.indices.map { k ->
                            val sum = layers[i].weights.indices.sumOf { j ->
                                layers[i].weights[j][k] * delta[j]
                            }
                            sum * activationDerivative(zs[i - 1][k], prevLayer.activation)
                        }
                    }

                    layers[i] = layer.copy(
                        weights = layer.weights.mapIndexed { j, row ->
                            row.mapIndexed { k, w -> w - learningRate * gradW[j][k] }
                        },
                        biases = layer.biases.mapIndexed { j, b -> b - learningRate * gradB[j] },
                    )
                }
            }
        }
    }

    fun activationDerivative(x: Double, activation: String): Double = when (activation) {
        "sigmoid" -> { val s = 1.0 / (1.0 + exp(-x)); s * (1.0 - s) }
        "relu" -> if (x > 0) 1.0 else 0.0
        "tanh" -> 1.0 - tanh(x) * tanh(x)
        "leaky_relu" -> if (x > 0) 1.0 else 0.01
        else -> 1.0
    }

    fun activate(x: Double, activation: String): Double = when (activation) {
        "sigmoid" -> 1.0 / (1.0 + exp(-x))
        "relu" -> maxOf(0.0, x)
        "tanh" -> tanh(x)
        "leaky_relu" -> if (x > 0) x else 0.01 * x
        else -> x
    }

    fun toModelData(): ModelData = ModelData(
        modelName = modelName,
        layers = layers.map {
            LayerData(it.weights, it.biases, it.activation, it.neurons)
        },
        children = children.map { it.toModelData() },
    )

    fun applyModelData(data: ModelData) {
        layers = data.layers.map {
            NeuralLayer(it.weights, it.biases, it.activation, it.neurons)
        }.toMutableList()

        children = data.children.mapNotNull { childData ->
            val child = ModelFactory.create(childData.modelName) ?: return@mapNotNull null
            child.applyModelData(childData)
            child
        }.toMutableList()
    }

    fun initLayers(vararg sizes: Int, activation: String = "sigmoid") {
        layers.clear()
        for (i in 0 until sizes.size - 1) {
            val inSize = sizes[i]
            val outSize = sizes[i + 1]
            layers.add(
                NeuralLayer(
                    weights = List(outSize) { List(inSize) { Random.nextDouble(-1.0, 1.0) } },
                    biases = List(outSize) { Random.nextDouble(-0.5, 0.5) },
                    activation = activation,
                    neurons = outSize,
                )
            )
        }
    }
}

object BsonSerializer {
    private val codec: Codec<ModelData> = KotlinSerializerCodec.create(
        ModelData::class,
        ModelData.serializer(),
        SerializersModule {},
        BsonConfiguration()
    )

    fun save(model: MLModel) {
        val path = "${model.modelName}.bson"
        val data = model.toModelData()

        File(path).outputStream().use { out ->
            val buffer = BasicOutputBuffer()
            BsonBinaryWriter(buffer).use { writer ->
                codec.encode(writer, data, EncoderContext.builder().build())
            }
            buffer.pipe(out)
        }
        println("Model '${model.modelName}' saved to $path")
    }

    fun load(model: MLModel) {
        val path = "${model.modelName}.bson"
        val file = File(path)
        if (!file.exists()) {
        println("Model file $path not found")
            return
        }

        val bytes = file.readBytes()
        val reader = BsonBinaryReader(ByteBuffer.wrap(bytes))
        val data = codec.decode(reader, DecoderContext.builder().build())
        model.applyModelData(data)
        println("Model '${model.modelName}' loaded from $path")
    }
}

class MLSentimentModel(override val modelName: String = "sentiment_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    init {
        if (layers.isEmpty()) {
            initLayers(32, 16, 1)
        }
    }

    override fun predict(input: Any): Any {
        val text = input.toString()
        val out = forward(textToVector(text))
        val positive = out.firstOrNull() ?: 0.5
        return mapOf(
            "sentiment" to if (positive > 0.5) "positive" else "negative",
            "confidence" to positive,
            "score" to positive,
        )
    }

    override fun train(data: List<Any>) {
        val samples = data.mapNotNull { item ->
            val pair = item as? Pair<*, *> ?: return@mapNotNull null
            val text = pair.first?.toString() ?: return@mapNotNull null
            val label = (pair.second as? Number)?.toInt() ?: return@mapNotNull null
            textToVector(text) to listOf(if (label == 1) 1.0 else 0.0)
        }
        trainOnBatch(samples, epochs = 100, learningRate = 0.01)
    }

    private fun textToVector(text: String): List<Double> {
        val v = MutableList(32) { 0.0 }
        text.lowercase().forEachIndexed {
            i, c -> v[i % 32] += c.code / 1000.0
        }
        return v
    }
}

class MLTopicModel(override val modelName: String = "topic_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    override fun predict(input: Any): Any = listOf("technology", "science", "education")
}

class MLIntentClassificationModel(override val modelName: String = "intent_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    init { if (layers.isEmpty()) initLayers(32, 16, 5) }

    override fun predict(input: Any): Any {
        val out = forward(MutableList(32) { 0.5 })
        return mapOf("intent" to "question", "confidence" to (out.maxOrNull() ?: 0.5))
    }
}

class MLSpamDetectionModel(override val modelName: String = "spam_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    init { if (layers.isEmpty()) initLayers(32, 16, 1) }

    override fun predict(input: Any): Any {
        val out = forward(MutableList(32) { 0.5 })
        val prob = out.firstOrNull() ?: 0.0
        return mapOf("is_spam" to (prob > 0.5), "confidence" to prob)
    }
}

class MLLanguageDetectionModel(override val modelName: String = "language_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    override fun predict(input: Any): Any = mapOf("language" to "russian", "confidence" to 0.98)
}

class MLContentAnalyzer(override val modelName: String = "content_analyzer") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    override fun predict(input: Any): Any = mapOf("analysis" to "not implemented")
}

class MLMathModel(override val modelName: String = "math_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    override fun predict(input: Any): Any {
        return when (input) {
            is FloatArray -> calc(input)
            is DoubleArray -> calc(input.map { it.toFloat() }.toFloatArray())
            else -> mapOf("error" to "Unsupported input type")
        }
    }

    private fun calc(input: FloatArray): Map<String, Any> = mapOf(
        "sum" to input.sum().toDouble(),
        "average" to input.average(),
        "max" to (input.maxOrNull() ?: 0.0f).toDouble(),
        "min" to (input.minOrNull() ?: 0.0f).toDouble(),
        "model" to modelName,
        "count" to input.size,
    )
}

class MLPhysicsModel(override val modelName: String = "physics_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    override fun predict(input: Any): Any = mapOf("result" to "not implemented")
}

class MLBiologyModel(override val modelName: String = "biology_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    private val bio = BiologyMLModel()

    override fun predict(input: Any): Any {
        val text = input.toString()
        return mapOf(
            "dna" to bio.analyzeDNA("ATGCGTACGT"),
            "protein" to bio.predictProteinStructure("MKWVTFISLLFLFSSAYS"),
            "gc_content" to bio.calculateGCContent("ATGCGTACGT"),
            "prediction" to bio.predict(text),
            "all_methods" to bio.calculateAllMethods(10.0, 20.0, 30.0),
            "model" to modelName,
        )
    }
}

class MLChemistryModel(override val modelName: String = "chemistry_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    private val chem = ChemicalCalculatorModel()

    override fun predict(input: Any): Any {
        val text = input.toString()
        return mapOf(
            "molar_mass_h2o" to chem.calculateMolarMass("H2O"),
            "ph" to chem.calculatePH(0.001, isAcid = true),
            "calculate" to chem.calculate("Стехиометрия", "Molar-Mass", listOf("CO2")),
            "balanced_equation" to chem.balanceEquation("H2+O2->H2O"),
            "reaction_prediction" to chem.predictReaction(listOf("H2", "O2")),
            "model" to modelName,
        )
    }
}

class MLPsychologyModel(override val modelName: String = "psychology_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    override fun predict(input: Any): Any {
        val iqZ = StatisticsUtils.normalQuantile(0.85, PsychologicalConstants.IQ_MEAN, PsychologicalConstants.IQ_STD)
        val bdi = ClinicalPsychology.beckDepressionInventory(listOf(2, 3, 1, 4, 0, 2, 3, 1))
        val mmse = ClinicalPsychology.miniMentalStateExamination(listOf(3, 5, 3, 4, 5, 2, 3))
        val stroop = CognitivePsychology.stroopEffectTime(450.0, 620.0)
        val dPrime = CognitivePsychology.memoryRecognitionDPrime(24, 3, 30, 30)
        val hrv = Psychophysiology.heartRateVariabilityTime(listOf(800.0, 850.0, 780.0, 820.0, 790.0))
        val alpha = Psychometrics.cronbachAlpha(listOf(listOf(3.0, 4.0, 3.0), listOf(4.0, 3.0, 4.0), listOf(3.0, 3.0, 4.0)))
        return mapOf(
            "iq_z_score" to iqZ,
            "bdi" to bdi,
            "mmse" to mmse,
            "stroop_effect_ms" to stroop,
            "d_prime" to dPrime,
            "hrv" to hrv,
        "cronbach_alpha" to alpha,
        "model" to modelName,
        )
    }
}

class MLVisionModel(override val modelName: String = "vision_model") : MLModel {
    override var layers: MutableList<NeuralLayer> = mutableListOf()
    override var children: MutableList<MLModel> = mutableListOf()

    private val supportedExtensions = setOf("png", "jpg", "jpeg", "bmp", "gif", "webp")

    override fun predict(input: Any): Any {
        val filePath = input.toString()
        val file = File(filePath)

        if (!file.exists()) {
            return mapOf(
                "error" to "Image file not found: $filePath",
                "model" to modelName,
            )
        }

        val ext = filePath.substringAfterLast('.').lowercase()
        if (ext !in supportedExtensions) {
            return mapOf(
                "error" to "Unsupported image format: .$ext. Supported: ${supportedExtensions.sorted().joinToString(", ")}",
                "model" to modelName,
            )
        }

        return try {
            val image: BufferedImage? = ImageIO.read(file)
            image?.let { img ->
                mapOf(
                    "width" to img.width,
                    "height" to img.height,
                    "format" to ext.uppercase(),
                    "type" to img.getType(),
                    "size_bytes" to file.length(),
                    "model" to modelName,
                )
            } ?: mapOf(
                "error" to "Cannot read image: $filePath (this model does not support image input)",
                "model" to modelName,
            )
        } catch (e: Exception) {
            mapOf(
                "error" to "Failed to read image: $filePath (${e.message})",
                "model" to modelName,
            )
        }
    }
}