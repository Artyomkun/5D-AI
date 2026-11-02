package AI.ML

import kotlin.math.*

object PsychologicalConstants {
    const val IQ_MEAN = 100.0
    const val IQ_STD = 15.0
    const val T_SCORE_MEAN = 50.0
    const val T_SCORE_STD = 10.0
    const val Z_SCORE_MEAN = 0.0
    const val Z_SCORE_STD = 1.0

    const val CRONBACH_ALPHA_THRESHOLD = 0.7
    const val FACTOR_LOADING_THRESHOLD = 0.4
    const val EFFECT_SIZE_SMALL = 0.2
    const val EFFECT_SIZE_MEDIUM = 0.5
    const val EFFECT_SIZE_LARGE = 0.8

    const val REACTION_TIME_NORMAL = 250.0
    const val ATTENTION_SPAN_ADULT = 20.0
}

object StatisticsUtils {
    fun mean(data: List<Double>): Double = if (data.isEmpty()) 0.0 else data.average()

    fun variance(data: List<Double>, isSample: Boolean = true): Double {
        if (data.size < 2) return 0.0
        val m = mean(data)
        val sumSquares = data.sumOf { (it - m).pow(2) }
        val denom = if (isSample) data.size - 1 else data.size
        return sumSquares / denom
    }

    fun standardDeviation(data: List<Double>, isSample: Boolean = true): Double = sqrt(variance(data, isSample))

    fun correlation(x: List<Double>, y: List<Double>): Double {
        if (x.size != y.size || x.size < 2) return 0.0
        val meanX = mean(x)
        val meanY = mean(y)
        val stdX = standardDeviation(x)
        val stdY = standardDeviation(y)
        if (stdX == 0.0 || stdY == 0.0) return 0.0
        val covariance = x.zip(y).sumOf { (xi, yi) -> (xi - meanX) * (yi - meanY) } / (x.size - 1)
        return covariance / (stdX * stdY)
    }

    fun erf(x: Double): Double {
        val a1 = 0.254829592
        val a2 = -0.284496736
        val a3 = 1.421413741
        val a4 = -1.453152027
        val a5 = 1.061405429
        val p = 0.3275911
        val sign = if (x < 0) -1 else 1
        val absX = abs(x)
        val t = 1.0 / (1.0 + p * absX)
        val y = 1.0 - (((((a5 * t + a4) * t) + a3) * t + a2) * t + a1) * t * exp(-absX * absX)
        return sign * y
    }

    fun normalQuantile(p: Double, mean: Double = 0.0, std: Double = 1.0): Double {
        require(p in 0.0..1.0) { "p must be in [0,1]" }
        if (p == 0.0) return Double.NEGATIVE_INFINITY
        if (p == 1.0) return Double.POSITIVE_INFINITY
        val t = sqrt(-2.0 * ln(1 - p))
        val c0 = 2.515517
        val c1 = 0.802853
        val c2 = 0.010328
        val d1 = 1.432788
        val d2 = 0.189269
        val d3 = 0.001308
        val numerator = c0 + c1 * t + c2 * t * t
        val denominator = 1.0 + d1 * t + d2 * t * t + d3 * t * t * t
        val z = t - numerator / denominator
        return mean + z * std
    }
}

object Psychometrics {
    fun cronbachAlpha(itemScores: List<List<Double>>): Double {
        if (itemScores.size < 2) return 0.0
        val k = itemScores.size
        val nPersons = itemScores[0].size
        val totalScores = DoubleArray(nPersons) { i -> itemScores.sumOf { it[i] } }
        val itemVariances = itemScores.map { StatisticsUtils.variance(it) }
        val totalVariance = StatisticsUtils.variance(totalScores.toList())
        if (totalVariance == 0.0) return 0.0
        return (k.toDouble() / (k - 1)) * (1 - itemVariances.sum() / totalVariance)
    }

    fun standardErrorMeasurement(std: Double, reliability: Double): Double = std * sqrt(1 - reliability)

    fun kuderRichardson20(scores: List<List<Int>>): Double {
        if (scores.isEmpty()) return 0.0
        val k = scores.size
        val n = scores[0].size
        val totalScores = IntArray(n) { i -> scores.sumOf { it[i] } }
        val totalVariance = StatisticsUtils.variance(totalScores.map { it.toDouble() })
        if (totalVariance == 0.0) return 0.0
        val pValues = scores.map { item -> item.average() }
        val sumPq = pValues.sumOf { p -> p * (1 - p) }
        return (k.toDouble() / (k - 1)) * (1 - sumPq / totalVariance)
    }
}

object ClinicalPsychology {
    data class BDIResult(val totalScore: Int, val severity: String)

    fun beckDepressionInventory(scores: List<Int>): BDIResult {
        val total = scores.sum()
        val severity = when {
            total <= 13 -> "Minimal"
            total <= 19 -> "Mild"
            total <= 28 -> "Moderate"
            else -> "Severe"
        }
        return BDIResult(total, severity)
    }

    fun miniMentalStateExamination(scores: List<Int>): Pair<Int, String> {
        val total = scores.sum()
        val interpretation = when {
            total >= 24 -> "Normal"
            total >= 18 -> "Mild cognitive impairment"
            total >= 10 -> "Moderate cognitive impairment"
            else -> "Severe cognitive impairment"
        }
        return Pair(total, interpretation)
    }
}

object CognitivePsychology {
    fun stroopEffectTime(congruent: Double, incongruent: Double) = incongruent - congruent

    fun memoryRecognitionDPrime(hits: Int, falseAlarms: Int, signalTrials: Int, noiseTrials: Int): Double {
        val hitRate = (hits + 0.5) / (signalTrials + 1)
        val faRate = (falseAlarms + 0.5) / (noiseTrials + 1)
        return StatisticsUtils.normalQuantile(hitRate) - StatisticsUtils.normalQuantile(faRate)
    }
}

object Psychophysiology {
    data class HRVResult(val meanRR: Double, val sdnn: Double, val rmssd: Double, val hrvIndex: Double)

    fun heartRateVariabilityTime(rr: List<Double>): HRVResult {
        if (rr.isEmpty()) return HRVResult(0.0, 0.0, 0.0, 0.0)
        val mean = StatisticsUtils.mean(rr)
        val sdnn = StatisticsUtils.standardDeviation(rr)
        val diffs = (0 until rr.size - 1).map { rr[it + 1] - rr[it] }
        val rmssd = if (diffs.isNotEmpty()) sqrt(diffs.map { it * it }.average()) else 0.0
        val hrvIndex = if (mean != 0.0) sdnn / mean else 0.0
        return HRVResult(mean, sdnn, rmssd, hrvIndex)
    }
}