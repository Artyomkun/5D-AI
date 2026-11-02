package AI.ML

import kotlin.math.*

open class BaseMathematicsModel {

    open fun basicArithmetic(a: Double, b: Double): Map<String, Double> {
        return mapOf(
            "addition" to (a + b),
            "subtraction" to (a - b),
            "multiplication" to (a * b),
            "division" to (a / b),
            "exponentiation" to a.pow(b)
        )
    }

    open fun trigonometricFunctions(x: Double): Map<String, Double> {
        return mapOf(
            "sin" to sin(x),
            "cos" to cos(x),
            "tan" to tan(x)
        )
    }

    open fun complexAddition(a: Complex, b: Complex): Complex {
        return a + b
    }

    open fun complexMultiplication(a: Complex, b: Complex): Complex {
        return a * b
    }

    open fun matrixAddition(a: List<List<Double>>, b: List<List<Double>>): List<List<Double>> {
        require(a.size == b.size) { "Matrix row counts must match: ${a.size} vs ${b.size}" }
        require(a.isNotEmpty() && b.isNotEmpty()) { "Matrices must not be empty" }
        require(a.all { it.size == a[0].size } && b.all { it.size == b[0].size }) { "All rows must have equal length" }
        require(a[0].size == b[0].size) { "Matrix column counts must match: ${a[0].size} vs ${b[0].size}" }

        return a.mapIndexed { i, row ->
            row.mapIndexed { j, value -> value + b[i][j] }
        }
    }

    open fun matrixMultiplication(a: List<List<Double>>, b: List<List<Double>>): List<List<Double>> {
        require(a.isNotEmpty() && b.isNotEmpty()) { "Matrices must not be empty" }
        require(a.all { it.size == a[0].size } && b.all { it.size == b[0].size }) { "All rows must have equal length" }
        require(a[0].size == b.size) { "Inner dimensions must match: a.columns=${a[0].size} vs b.rows=${b.size}" }

        return a.map { rowA ->
            (0 until b[0].size).map { colB ->
                (0 until a[0].size).sumOf { k -> rowA[k] * b[k][colB] }
            }
        }
    }

    open fun integrateTrapezoid(f: (Double) -> Double, a: Double, b: Double): Double {
        val n = 1000
        val h = (b - a) / n
        var sum = 0.5 * (f(a) + f(b))
        for (i in 1 until n) {
            val x = a + i * h
            sum += f(x)
        }
        return sum * h
    }

    open fun integrateSimpson(f: (Double) -> Double, a: Double, b: Double): Double {
        val n = 1000
        val h = (b - a) / n
        var sum = f(a) + f(b)
        for (i in 1 until n) {
            val x = a + i * h
            sum += if (i % 2 == 0) 2.0 * f(x) else 4.0 * f(x)
        }
        return sum * h / 3.0
    }

    open fun solveEuler(f: (Double, Double) -> Double, y0: Double, x0: Double, xEnd: Double, n: Int): List<Pair<Double, Double>> {
        val h = (xEnd - x0) / n
        val result = mutableListOf<Pair<Double, Double>>()
        var x = x0
        var y = y0
        result.add(Pair(x, y))
        for (i in 1..n) {
            y += h * f(x, y)
            x += h
            result.add(Pair(x, y))
        }
        return result
    }
}

open class MathematicsMLModel : BaseMathematicsModel() {

    open fun predict(input: Any): Any {
        return mapOf("result" to "base prediction not implemented")
    }

    override fun basicArithmetic(a: Double, b: Double): Map<String, Double> {
        println("Выполняется базовая арифметика: $a, $b")
        return super.basicArithmetic(a, b)
    }

    override fun trigonometricFunctions(x: Double): Map<String, Double> {
        println("Вычисляются тригонометрические функции для: $x")
        return super.trigonometricFunctions(x)
    }

    fun calculateFactorial(n: Int): Long {
        if (n < 0) throw IllegalArgumentException("Факториал определен только для неотрицательных чисел")
        return if (n <= 1) 1 else n * calculateFactorial(n - 1)
    }

    fun solveQuadratic(a: Double, b: Double, c: Double): Pair<Double, Double> {
        val discriminant = b * b - 4 * a * c
        if (discriminant < 0) throw IllegalArgumentException("Дискриминант отрицательный")
        val sqrtD = sqrt(discriminant)
        val x1 = (-b + sqrtD) / (2 * a)
        val x2 = (-b - sqrtD) / (2 * a)
        return Pair(x1, x2)
    }
}

class Complex(val real: Double, val imaginary: Double) {
    operator fun plus(other: Complex): Complex {
        return Complex(real + other.real, imaginary + other.imaginary)
    }

    operator fun times(other: Complex): Complex {
        return Complex(
            real * other.real - imaginary * other.imaginary,
            real * other.imaginary + imaginary * other.real
        )
    }

    override fun toString(): String {
        return if (imaginary >= 0) "$real + ${imaginary}i" else "$real - ${-imaginary}i"
    }
}