package AI.ML

import kotlin.math.*

object PhysicsConstants {
    const val c = 299792458.0
    const val G = 6.67430e-11
    const val R = 8.314462618
    const val g = 9.80665
    const val eps0 = 8.8541878128e-12
}

object AngleUtils {
    fun deg2rad(d: Double) = d * PI / 180.0
}

object PhysicsFormulas {
    fun uniformMotion(s0: Double, v: Double, t: Double) = s0 + v * t

    fun acceleratedMotion(s0: Double, v0: Double, a: Double, t: Double) = mapOf(
        "position" to (s0 + v0 * t + 0.5 * a * t * t),
        "velocity" to (v0 + a * t),
        "acceleration" to a
    )

    fun projectile(v0: Double, angleDeg: Double, t: Double): Map<String, Double> {
        val a = AngleUtils.deg2rad(angleDeg)
        val v0x = v0 * cos(a)
        val v0y = v0 * sin(a)
        return mapOf(
            "x" to v0x * t,
            "y" to (v0y * t - 0.5 * PhysicsConstants.g * t * t),
            "vx" to v0x,
            "vy" to (v0y - PhysicsConstants.g * t)
        )
    }

    fun freeFallHeight(h0: Double, t: Double) = h0 - 0.5 * PhysicsConstants.g * t * t
    fun gravForce(m1: Double, m2: Double, r: Double) = PhysicsConstants.G * m1 * m2 / (r * r)
    fun pressure(F: Double, A: Double) = F / A
    fun idealGas_n_from_PVT(P: Double, V: Double, T: Double) = (P * V) / (PhysicsConstants.R * T)
}

object BiologicalFormulas {
    fun michaelisMenten(vmax: Double, km: Double, substrate: Double) = (vmax * substrate) / (km + substrate)
    fun henderson(pKa: Double, acid: Double, base: Double) = pKa + log10(base / acid)
    fun bodyMassIndex(weightKg: Double, heightCm: Double) = weightKg / (heightCm / 100.0).pow(2.0)
    fun populationGrowth(n0: Double, r: Double, t: Double) = n0 * exp(r * t)
}

object ChemicalFormulas {
    fun idealGas_n(P: Double, V: Double, T: Double) = (P * V) / (PhysicsConstants.R * T)
    fun reactionHeatQ(m: Double, c: Double, dT: Double) = m * c * dT
}