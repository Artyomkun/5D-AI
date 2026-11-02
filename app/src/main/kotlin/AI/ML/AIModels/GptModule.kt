package AI.ML.AIModels

import ai.hypergraph.kotlingrad.api.*
import ai.hypergraph.kotlingrad.shapes.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

class GptModule(
    private val learningRate: Double = 0.05,
    private val seed: Long = 1337L,
    private val weightsPath: String = "ai_data/gpt_weights.bin"
) {
    private val vocab: Nat<D64> = D64
    private val dim: Nat<D8> = D8
    private val headDim: Nat<D4> = D4
    private val block: Nat<D4> = D4
    private val ffn: Nat<D16> = D16

    private val vocabSize: Int = vocab.i
    private val dimSize: Int = dim.i
    private val headSize: Int = headDim.i
    private val blockSize: Int = block.i
    private val ffnSize: Int = ffn.i
    private val nHead: Int = 2
    private val nLayer: Int = 1

    private val attnScale: Double = 1.0 / sqrt(headSize.toDouble())
    private val temperature: Double = 0.8
    private val temperatureMin: Double = 1e-4

    private val rng = Random(seed)

    private val alphabet: List<Char> = buildList {
        for (c in '0'..'9') add(c)
        for (c in 'a'..'z') add(c)
        for (c in 'A'..'Z') add(c)
        addAll(listOf(' ', '.', ',', '!', '\n'))
    }

    private val charToToken: Map<Char, Int> = alphabet.withIndex().associate { (i, c) -> c to i }

    // Обязательно с уникальными именами: kotlingrad сравнивает переменные
    // ТОЛЬКО по имени (equals/hashCode смотрят на name, по умолчанию пустое).
    // С безымянными переменными любой Map/HashMap по параметрам схлопнулся
    // бы в одну запись (все MVar равны друг другу и все VVar тоже).
    private val tokEmb = MVar<DReal, D64, D8>(vocab, dim, "tokEmb")
    private val posEmb = MVar<DReal, D4, D8>(block, dim, "posEmb")

    private val wq = MVar<DReal, D8, D8>(dim, dim, "wq")
    private val wk = MVar<DReal, D8, D8>(dim, dim, "wk")
    private val wv = MVar<DReal, D8, D8>(dim, dim, "wv")
    private val wo = MVar<DReal, D8, D8>(dim, dim, "wo")

    private val w1 = MVar<DReal, D16, D8>(ffn, dim, "w1")
    private val w2 = MVar<DReal, D8, D16>(dim, ffn, "w2")

    private val b1 = VVar<DReal, D16>(ffn, "b1")
    private val b2 = VVar<DReal, D8>(dim, "b2")

    private val ln1G = VVar<DReal, D8>(dim, "ln1G")
    private val ln1B = VVar<DReal, D8>(dim, "ln1B")
    private val ln2G = VVar<DReal, D8>(dim, "ln2G")
    private val ln2B = VVar<DReal, D8>(dim, "ln2B")

    private val lmHead = MVar<DReal, D64, D8>(vocab, dim, "lmHead")
    private val lmHeadBias = VVar<DReal, D64>(vocab, "lmHeadBias")

    private val shape: Map<Variable<DReal>, Pair<Int, Int>> = mapOf(
        tokEmb to (vocabSize to dimSize),
        posEmb to (blockSize to dimSize),
        wq to (dimSize to dimSize),
        wk to (dimSize to dimSize),
        wv to (dimSize to dimSize),
        wo to (dimSize to dimSize),
        w1 to (ffnSize to dimSize),
        w2 to (dimSize to ffnSize),
        b1 to (ffnSize to 1),
        b2 to (dimSize to 1),
        ln1G to (dimSize to 1),
        ln1B to (dimSize to 1),
        ln2G to (dimSize to 1),
        ln2B to (dimSize to 1),
        lmHead to (vocabSize to dimSize),
        lmHeadBias to (vocabSize to 1)
    )

    private val p = HashMap<Variable<DReal>, Array<DoubleArray>>()

    private var trainedSteps = 0

    init {
        // mapOf молча перезаписывает запись при совпадении ключей
        // (equals/hashCode у Variable смотрят только на name), поэтому
        // совпадение имён двух параметров осталось бы незамеченным.
        require(shape.size == 16) {
            "shape: ожидалось 16 различных параметров, получено ${shape.size}; " +
                "у всех параметров должны быть уникальные имена"
        }
        seedParam(tokEmb, -0.02, 0.02)
        seedParam(posEmb, -0.02, 0.02)
        seedParam(wq, -0.02, 0.02)
        seedParam(wk, -0.02, 0.02)
        seedParam(wv, -0.02, 0.02)
        seedParam(wo, -0.02, 0.02)
        seedParam(w1, -0.02, 0.02)
        seedParam(w2, -0.02, 0.02)
        seedParam(b1, 0.0, 0.0)
        seedParam(b2, 0.0, 0.0)
        seedParam(ln1G, 1.0, 1.0)
        seedParam(ln1B, 0.0, 0.0)
        seedParam(ln2G, 1.0, 1.0)
        seedParam(ln2B, 0.0, 0.0)
        seedParam(lmHead, -0.02, 0.02)
        seedParam(lmHeadBias, 0.0, 0.0)
    }

    private val allParams: List<Variable<DReal>> = shape.keys.toList()

    private fun rowsOf(v: Variable<DReal>): Int = shape.getValue(v).first
    private fun colsOf(v: Variable<DReal>): Int = shape.getValue(v).second

    fun debugShapes(): String = allParams.joinToString("; ") { v ->
        "${v.name}:${rowsOf(v)}x${colsOf(v)}"
    }

    /**
     * Отладочный замер: символический лосс на префиксе [context] с целью
     * [target] и ОДИН обратный проход по градиенту каждого параметра.
     * Возвращает численное значение лосса. Нужен только для диагностики
     * стоимости autodiff, в обучающем цикле не используется.
     */
    fun debugOneStepLoss(context: List<Int>, target: Int): Double {
        val logitsV = logits(forward(context))
        val shift = SConst<DReal>(logitsV.evalVec().max())
        val loss: SFun<DReal> = logSumExp(logitsV, shift).ln() - (logitsV[target] - shift)
        for (param in allParams) gradientOf(loss, param)
        return loss() .let { (it as SConst<DReal>).doubleValue }
    }

    private fun seedParam(v: Variable<DReal>, lo: Double, hi: Double) {
        val r = rowsOf(v)
        val c = colsOf(v)
        p[v] = Array(r) { DoubleArray(c) { if (lo == hi) lo else lo + rng.nextDouble() * (hi - lo) } }
    }

    private fun value(v: Variable<DReal>): Array<DoubleArray> = p.getValue(v)

    private fun constMat64(v: Variable<DReal>): Mat<DReal, D64, D8> {
        val m = value(v)
        return Mat(*Array(vocabSize) { i ->
            Vec<DReal, D8>(List(dimSize) { j -> SConst<DReal>(m[i][j]) })
        })
    }

    private fun constMatPos(v: Variable<DReal>): Mat<DReal, D4, D8> {
        val m = value(v)
        return Mat(*Array(blockSize) { i ->
            Vec<DReal, D8>(List(dimSize) { j -> SConst<DReal>(m[i][j]) })
        })
    }

    private fun constMat8(v: Variable<DReal>): Mat<DReal, D8, D8> {
        val m = value(v)
        return Mat(*Array(dimSize) { i ->
            Vec<DReal, D8>(List(dimSize) { j -> SConst<DReal>(m[i][j]) })
        })
    }

    private fun constMatW1(v: Variable<DReal>): Mat<DReal, D16, D8> {
        val m = value(v)
        return Mat(*Array(ffnSize) { i ->
            Vec<DReal, D8>(List(dimSize) { j -> SConst<DReal>(m[i][j]) })
        })
    }

    private fun constMatW2(v: Variable<DReal>): Mat<DReal, D8, D16> {
        val m = value(v)
        return Mat(*Array(dimSize) { i ->
            Vec<DReal, D16>(List(ffnSize) { j -> SConst<DReal>(m[i][j]) })
        })
    }

    private fun constVec8(v: Variable<DReal>): VConst<DReal, D8> {
        val m = value(v)
        return VConst(*Array(dimSize) { SConst<DReal>(m[it][0]) })
    }

    private fun constVec16(v: Variable<DReal>): VConst<DReal, D16> {
        val m = value(v)
        return VConst(*Array(ffnSize) { SConst<DReal>(m[it][0]) })
    }

    private fun constVec64(v: Variable<DReal>): VConst<DReal, D64> {
        val m = value(v)
        return VConst(*Array(vocabSize) { SConst<DReal>(m[it][0]) })
    }

    private fun layerNorm(
        x: VFun<DReal, D8>,
        g: VFun<DReal, D8>,
        b: VFun<DReal, D8>
    ): VFun<DReal, D8> {
        val n = dimSize.toDouble()
        val mean = x.sum() / n
        val centered = x.map { it - mean }
        // varsum = Σ(x-μ)²/n ≥ 0 по построению, поэтому + 1e-5
        // гарантирует строго положительное основание для pow(-0.5).
        val varsum = centered.map { it * it }.sum() / n
        val inv = (varsum + 1e-5) pow -0.5
        return (centered.map { it * inv } ʘ g) + b
    }

    private fun tanhOf(x: SFun<DReal>): SFun<DReal> {
        val two = 2.0 * x
        val e = two.exp()
        return (e - 1.0) / (e + 1.0)
    }

    private fun gelu(x: SFun<DReal>): SFun<DReal> {
        val inner = 0.7978845608 * (x + 0.044715 * (x * x * x))
        return 0.5 * x * (1.0 + tanhOf(inner))
    }

    private fun slice4(v: VFun<DReal, D8>, offset: Int): VFun<DReal, D4> {
        val vec = v as Vec<DReal, D8>
        return Vec<DReal, D4>(vec.contents.subList(offset, offset + headSize))
    }

    private fun concat4(heads: List<VFun<DReal, D4>>): VFun<DReal, D8> {
        val contents = ArrayList<SFun<DReal>>(dimSize)
        heads.forEach { h -> (h as Vec<DReal, D4>).contents.forEach { contents.add(it) } }
        return Vec<DReal, D8>(contents)
    }

    /**
     * Гладкий максимум max(a,b) ≈ 0.5*(a+b+|a-b|), |u| ≈ u*tanh(k*u).
     *
     * Нужен для устойчивости softmax НЕ символьной, а численной:
     * граф строится символически, но при вычислении значений `exp`
     * без сдвига переполняется, как только обучение разгонит веса.
     * `k = 20` — компромисс: аппроксимация |u| достаточно точная,
     * градиент в области насыщения мал, но не ноль (в отличие от
     * точного max, у которого производная разрывна).
     */
    private fun symMax(a: SFun<DReal>, b: SFun<DReal>, k: Double = 20.0): SFun<DReal> {
        val d = a - b
        val abs = d * tanhOf(k * d)
        return 0.5 * (a + b + abs)
    }

    /**
     * Одна голова внимания по всем уже известным позициям.
     *
     * Softmax: exp(score - max) / Σexp(score - max), где максимум —
     * гладкий [symMax]. Сдвиг вычитается в самом графе, поэтому и
     * символический лосс, и численный отчёт считаются по одной и той же
     * формуле (в trainEpoch численный лосс берёт тот же максимум), и
     * расхождения «лосс падает, а генерация нет» не возникает.
     */
    private fun attentionHead(
        q: VFun<DReal, D4>,
        keys: List<VFun<DReal, D4>>,
        values: List<VFun<DReal, D4>>
    ): VFun<DReal, D4> {
        val scores: List<SFun<DReal>> = keys.map { k -> (q dot k) * attnScale }
        val maxScore = scores.reduce { a, b -> symMax(a, b) }
        val exps = scores.map { (it - maxScore).exp() }
        val denom = exps.reduce { a, b -> a + b }
        val probs = exps.map { it / denom }
        val weighted = values.indices.map { j -> values[j] * probs[j] }
        return weighted.reduce { a, b -> a + b }
    }

    private fun forward(ids: List<Int>): VFun<DReal, D8> {
        val keys = ArrayList<VFun<DReal, D8>>()
        val values = ArrayList<VFun<DReal, D8>>()
        var last: VFun<DReal, D8>? = null

        for (t in ids.indices) {
            val pos = if (t < blockSize) t else blockSize - 1
            var x = embedding(ids[t], pos)
            repeat(nLayer) { x = blockStep(x, keys, values) }
            last = x
        }

        return layerNorm(last!!, constVec8(ln1G), constVec8(ln1B))
    }

    private fun blockStep(
        x0: VFun<DReal, D8>,
        keys: MutableList<VFun<DReal, D8>>,
        values: MutableList<VFun<DReal, D8>>
    ): VFun<DReal, D8> {
        val norm1 = layerNorm(x0, constVec8(ln1G), constVec8(ln1B))
        val q = constMat8(wq) * norm1
        val k = constMat8(wk) * norm1
        val v = constMat8(wv) * norm1
        keys += k
        values += v

        val heads = (0 until nHead).map { h ->
            val off = h * headSize
            attentionHead(slice4(q, off), keys.map { slice4(it, off) }, values.map { slice4(it, off) })
        }
        val attn = concat4(heads)
        val xMid = x0 + (constMat8(wo) * attn)

        val norm2 = layerNorm(xMid, constVec8(ln2G), constVec8(ln2B))
        val hidden = (constMatW1(w1) * norm2 + constVec16(b1)).map { gelu(it) }
        val out = constMatW2(w2) * hidden + constVec8(b2)
        return xMid + out
    }

    private fun oneHot64(i: Int): VConst<DReal, D64> =
        VConst(*Array(vocabSize) { SConst<DReal>(if (it == i) 1.0 else 0.0) })

    private fun oneHot4(i: Int): VConst<DReal, D4> =
        VConst(*Array(blockSize) { SConst<DReal>(if (it == i) 1.0 else 0.0) })

    private fun embedding(token: Int, pos: Int): VFun<DReal, D8> =
        (constMat64(tokEmb).ᵀ * oneHot64(token)) + (constMatPos(posEmb).ᵀ * oneHot4(pos))

    private fun logits(hidden: VFun<DReal, D8>): Vec<DReal, D64> =
        (constMat64(lmHead) * hidden + constVec64(lmHeadBias)) as Vec<DReal, D64>

    private fun VFun<DReal, *>.evalVec(): DoubleArray {
        val v = this()
        return DoubleArray(v.size) { (v[it] as SConst<DReal>).doubleValue }
    }

    private fun MFun<DReal, *, *>.evalMat(r: Int, c: Int): Array<DoubleArray> {
        val m = this()
        return Array(r) { i ->
            val row = m[i] as Vec<DReal, *>
            DoubleArray(c) { j -> (row.contents[j] as SConst<DReal>).doubleValue }
        }
    }

    private val unknownToken: Int = charToToken.getValue(' ')

    fun encode(text: String): IntArray =
        IntArray(text.length) { charToToken[text[it]] ?: unknownToken }

    fun decode(tokens: IntArray): String = buildString(tokens.size) {
        var outOfRange = 0
        for (t in tokens) {
            if (t < 0 || t >= vocabSize) outOfRange++
            append(alphabet[t.coerceIn(0, vocabSize - 1)])
        }
        if (outOfRange > 0) {
            println("[GptModule] decode: $outOfRange токен(ов) вне словаря (0..${vocabSize - 1}) заменены")
        }
    }

    fun train(text: String, epochs: Int = 1): Double {
        val tokens = encode(text)
        if (tokens.size < 2) return 0.0

        var lastLoss = 0.0
        repeat(epochs) {
            lastLoss = trainEpoch(tokens)
            trainedSteps++
        }
        return lastLoss
    }

    private fun trainEpoch(tokens: IntArray): Double {
        val accum = HashMap<Variable<DReal>, Array<DoubleArray>>()
        var lossSum = 0.0
        var count = 0

        val limit = minOf(blockSize, tokens.size - 1)
        for (t in 0 until limit) {
            val context = tokens.take(t + 1).toList()
            val target = tokens[t + 1]

            val logitsV = logits(forward(context))

            // Численный отчёт и символический лосс считаются по ОДНОЙ
            // формуле: сдвиг — точный численный максимум логитов. Он
            // вычитается в графе как КОНСТАНТА (SConst), поэтому d() по
            // параметрам не ломается: производная (s - const) равна
            // производной s, а сдвиг лишь предотвращает переполнение exp.
            val logitList = logitsV.evalVec()
            val maxLogit = logitList.max()
            val exps = DoubleArray(vocabSize) { kotlin.math.exp(logitList[it] - maxLogit) }
            val denom = exps.sum()
            lossSum += -ln(max(exps[target] / denom, 1e-12))
            count++

            val shift = SConst<DReal>(maxLogit)
            val logDenom = logSumExp(logitsV, shift).ln()
            val loss: SFun<DReal> = logDenom - (logitsV[target] - shift)

            for (param in allParams) {
                accumulate(accum, param, gradientOf(loss, param))
            }
        }

        if (count == 0) return 0.0

        val lr = learningRate / count
        for (param in allParams) {
            val g = accum[param] ?: continue
            val w = value(param)
            for (i in w.indices) for (j in w[i].indices) w[i][j] -= lr * g[i][j]
        }
        return lossSum / count
    }

    private fun logSumExp(v: Vec<DReal, D64>, shift: SFun<DReal>): SFun<DReal> {
        var acc = (v[0] - shift).exp()
        for (i in 1 until vocabSize) acc = acc + (v[i] - shift).exp()
        return acc
    }

    private fun gradientOf(loss: SFun<DReal>, param: Variable<DReal>): Array<DoubleArray> {
        if (param is MVar<*, *, *>) {
            @Suppress("UNCHECKED_CAST")
            val m = param as MVar<DReal, D8, D8>
            return loss.d(m).evalMat(rowsOf(param), colsOf(param))
        }
        @Suppress("UNCHECKED_CAST")
        val v = param as VVar<DReal, D8>
        @Suppress("UNCHECKED_CAST")
        val grad = loss.d(v) as VFun<DReal, D8>
        return Array(1) { grad.evalVec() }
    }

    private fun accumulate(
        accum: HashMap<Variable<DReal>, Array<DoubleArray>>,
        param: Variable<DReal>,
        g: Array<DoubleArray>
    ) {
        val dest = accum.getOrPut(param) { Array(rowsOf(param)) { DoubleArray(colsOf(param)) } }
        for (i in dest.indices) for (j in dest[i].indices) dest[i][j] += g[i][j]
    }

    fun generate(prompt: String, maxTokens: Int = 64): String {
        val tokens = encode(prompt)
        if (tokens.isEmpty()) return ""

        val out = ArrayList<Int>(maxTokens)
        val context = ArrayList<Int>(tokens.toList())
        var produced = 0
        while (produced < maxTokens) {
            val next = nextToken(context)
            out.add(next)
            context.add(next)
            if (context.size > blockSize) context.removeAt(0)
            produced++
        }
        return decode(out.toIntArray())
    }

    private fun nextToken(context: List<Int>): Int {
        val window = context.takeLast(blockSize)
        val logitList = logits(forward(window)).evalVec()

        val scaled = DoubleArray(vocabSize) { logitList[it] / max(temperature, temperatureMin) }
        val m = scaled.max()
        var sum = 0.0
        for (i in 0 until vocabSize) {
            scaled[i] = kotlin.math.exp(scaled[i] - m)
            sum += scaled[i]
        }
        var r = rng.nextDouble()
        var last = vocabSize - 1
        for (i in 0 until vocabSize) {
            scaled[i] /= sum
            r -= scaled[i]
            if (r <= 0.0) return i
            last = i
        }
        return last
    }

    fun saveWeights(path: String = weightsPath) {
        val f = File(path)
        f.parentFile?.mkdirs()
        val flat = flatten()
        val bytes = ByteBuffer.allocate(flat.size * 8).order(ByteOrder.LITTLE_ENDIAN)
        flat.forEach { bytes.putDouble(it) }
        f.writeBytes(bytes.array())
        println("[GptModule] Weights saved: ${f.absolutePath} (${flat.size} params)")
    }

    fun loadWeights(path: String = weightsPath): Boolean {
        val f = File(path)
        if (!f.exists()) return false
        val raw = f.readBytes()
        val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        val data = DoubleArray(raw.size / 8) { bb.getDouble() }
        restore(data)
        println("[GptModule] Weights loaded: ${f.absolutePath}")
        return true
    }

    private fun flatten(): DoubleArray {
        val out = ArrayList<Double>(4096)
        for (param in allParams) {
            for (row in value(param)) for (v in row) out.add(v)
        }
        out.add(trainedSteps.toDouble())
        return out.toDoubleArray()
    }

    private fun restore(data: DoubleArray) {
        var idx = 0
        for (param in allParams) {
            val w = value(param)
            for (i in w.indices) for (j in w[i].indices) w[i][j] = data[idx++]
        }
        if (idx < data.size) trainedSteps = data[idx].toInt()
    }

    fun stats(): Map<String, Any> = mapOf(
        "vocabSize" to vocabSize,
        "alphabet" to String(alphabet.toCharArray()),
        "dim" to dimSize,
        "nHead" to nHead,
        "nLayer" to nLayer,
        "blockSize" to blockSize,
        "ffnSize" to ffnSize,
        "trainedSteps" to trainedSteps,
        "backend" to "kotlingrad (autodiff)",
        "parameters" to allParams.sumOf { rowsOf(it) * colsOf(it) }
    )
}
