package com.projectmediapro.core.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

object MotionCurves {
    fun smoothstep(t: Float): Float {
        if (!t.isFinite()) return 0f
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun easeOutCubic(t: Float): Float {
        if (!t.isFinite()) return 0f
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    fun easeInCubic(t: Float): Float {
        if (!t.isFinite()) return 0f
        val x = t.coerceIn(0f, 1f)
        return x * x * x
    }

    fun easeOutBack(t: Float, overshoot: Float = 1.70158f): Float {
        if (!t.isFinite()) return 0f
        val safeOvershoot = if (overshoot.isFinite()) overshoot else 1.70158f
        val x = t.coerceIn(0f, 1f) - 1f
        val c3 = safeOvershoot + 1f
        return 1f + c3 * x * x * x + safeOvershoot * x * x
    }

    fun cubicBezier(t: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        if (!t.isFinite() || !x1.isFinite() || !y1.isFinite() || !x2.isFinite() || !y2.isFinite()) return 0f
        val x = t.coerceIn(0f, 1f)
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        val u = solveBezierU(x, x1.coerceIn(0f, 1f), x2.coerceIn(0f, 1f))
        return bezierAxis(u, y1, y2)
    }

    /**
     * Normalized speed magnitude `|dy/dt|` of a cubic Bezier easing curve at time [t] in `[0, 1]`.
     * Clamped to `[0f, 8f]` so near-vertical segments remain renderable in the Speed Graph.
     */
    fun cubicBezierSpeed(t: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        if (!t.isFinite() || !x1.isFinite() || !y1.isFinite() || !x2.isFinite() || !y2.isFinite()) return 0f
        val x = t.coerceIn(0.001f, 0.999f)
        val cx1 = x1.coerceIn(0f, 1f)
        val cx2 = x2.coerceIn(0f, 1f)
        val u = solveBezierU(x, cx1, cx2)
        val dx = bezierAxisDerivative(u, cx1, cx2)
        val dy = bezierAxisDerivative(u, y1, y2)
        if (abs(dx) < 1e-4f) return 8f
        val raw = abs(dy / dx)
        return if (raw.isFinite()) raw.coerceIn(0f, 8f) else 8f
    }

    /**
     * Deterministic, frame-rate-independent 1D fractal value noise in `[-1f, 1f]`
     * for organic After Effects-style `wiggle(freq, amp)` and handheld camera shake.
     * Identical across live preview and exported MP4 frames.
     */
    fun wiggleNoise(
        timeSec: Double,
        frequencyHz: Double,
        seed: Int,
        octaves: Int = 2,
    ): Float {
        if (!timeSec.isFinite() || !frequencyHz.isFinite() || frequencyHz <= 0.0) return 0f
        val safeOctaves = octaves.coerceIn(1, 4)
        var sum = 0.0
        var amplitude = 1.0
        var totalAmp = 0.0
        var freq = frequencyHz
        var octSeed = seed
        for (i in 0 until safeOctaves) {
            val sample = valueNoise1D(timeSec * freq, octSeed)
            sum += sample * amplitude
            totalAmp += amplitude
            amplitude *= 0.5
            freq *= 2.03 // Slightly non-integer lacunarity prevents periodic lock-in.
            octSeed = octSeed * 1664525 + 1013904223
        }
        val normalized = if (totalAmp > 0.0) (sum / totalAmp) else 0.0
        return normalized.toFloat().coerceIn(-1f, 1f)
    }

    fun lyricPopIn(t: Float): Float = cubicBezier(t, 0.16f, 1.0f, 0.3f, 1.0f)

    fun spring(t: Float, damping: Float = 0.55f, frequency: Float = 3.2f): Float {
        if (!t.isFinite()) return 0f
        val x = t.coerceIn(0f, 1f)
        if (x >= 1f) return 1f
        val safeDamping = if (damping.isFinite()) damping else 0.55f
        val safeFreq = if (frequency.isFinite()) frequency else 3.2f
        val zeta = safeDamping.coerceIn(0.1f, 0.95f)
        val omega = safeFreq.coerceAtLeast(0.5f) * 2f * PI.toFloat()
        val wd = omega * sqrt(1f - zeta * zeta)
        val decay = exp(-zeta * omega * x)
        val osc = cos(wd * x) + (zeta * omega / wd) * sin(wd * x)
        val raw = 1f - decay * osc
        val endDecay = exp(-zeta * omega)
        val endOsc = cos(wd) + (zeta * omega / wd) * sin(wd)
        val endRaw = 1f - endDecay * endOsc
        return if (abs(endRaw) < 1e-4f) raw else raw / endRaw
    }

    private fun valueNoise1D(x: Double, seed: Int): Double {
        val i0 = floor(x).toLong()
        val frac = (x - i0.toDouble()).coerceIn(0.0, 1.0)
        // Quintic C2-continuous fade curve (Perlin improved smoothstep) avoids acceleration kinks.
        val u = frac * frac * frac * (frac * (frac * 6.0 - 15.0) + 10.0)
        val v0 = hashLattice(i0, seed)
        val v1 = hashLattice(i0 + 1L, seed)
        return v0 + (v1 - v0) * u
    }

    private fun hashLattice(lattice: Long, seed: Int): Double {
        var h = lattice xor (seed.toLong() * -7046029254386353131L)
        h = (h xor (h ushr 30)) * -4658895280553007687L
        h = (h xor (h ushr 27)) * -7723592293110705685L
        h = h xor (h ushr 31)
        // Map top 24 bits deterministically to [-1.0, 1.0].
        val bits = ((h ushr 40) and 0xFFFFFFL).toDouble() / 16777215.0
        return bits * 2.0 - 1.0
    }

    private fun solveBezierU(x: Float, x1: Float, x2: Float): Float {
        var u = x
        var i = 0
        while (i < 8) {
            val xu = bezierAxis(u, x1, x2) - x
            if (abs(xu) < 1e-5f) return u
            val dxu = bezierAxisDerivative(u, x1, x2)
            if (abs(dxu) < 1e-6f) break
            u = (u - xu / dxu).coerceIn(0f, 1f)
            i++
        }
        var lo = 0f
        var hi = 1f
        var b = 0
        while (b < 24) {
            val mid = (lo + hi) / 2f
            val xm = bezierAxis(mid, x1, x2)
            if (xm < x) lo = mid else hi = mid
            b++
        }
        return (lo + hi) / 2f
    }

    private fun bezierAxis(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * u * p1 + 3f * inv * u * u * p2 + u * u * u
    }

    private fun bezierAxisDerivative(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * p1 + 6f * inv * u * (p2 - p1) + 3f * u * u * (1f - p2)
    }
}
