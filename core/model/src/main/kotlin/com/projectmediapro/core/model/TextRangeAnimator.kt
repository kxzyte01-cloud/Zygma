package com.projectmediapro.core.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import java.text.BreakIterator
import kotlinx.serialization.Serializable

/** Granularity unit for per-range kinetic text animation. */
@Serializable
enum class TextAnimatorUnit {
    WORD,
    CHARACTER,
}

/** Kinetic per-word / per-character animation preset. */
@Serializable
enum class TextAnimatorPreset {
    NONE,
    FADE_UP,
    POP_SCALE,
    SLIDE_LEFT,
    TYPEWRITER,
    WAVE_BOUNCE,
    TRACKING_EXPAND,
    DROP_IN,
}

/** Order in which tokens reveal across the stagger sequence. */
@Serializable
enum class TextAnimatorOrder {
    FORWARD,
    REVERSE,
    CENTER_OUT,
}

/**
 * Per-word / per-character Text Range Animator configuration attached to [TextOverlayStyle].
 * All fields carry schema-v1 safe defaults so existing projects load untouched.
 */
@Serializable
data class TextRangeAnimatorConfig(
    val preset: TextAnimatorPreset = TextAnimatorPreset.NONE,
    val unit: TextAnimatorUnit = TextAnimatorUnit.WORD,
    val order: TextAnimatorOrder = TextAnimatorOrder.FORWARD,
    val staggerMs: Long = DEFAULT_STAGGER_MS,
    val elementDurationMs: Long = DEFAULT_ELEMENT_DURATION_MS,
    val easing: KeyframeEasing = KeyframeEasing.EASE_OUT,
) {
    val isActive: Boolean get() = preset != TextAnimatorPreset.NONE

    fun sanitized(): TextRangeAnimatorConfig = copy(
        staggerMs = staggerMs.coerceIn(MIN_STAGGER_MS, MAX_STAGGER_MS),
        elementDurationMs = elementDurationMs.coerceIn(MIN_ELEMENT_DURATION_MS, MAX_ELEMENT_DURATION_MS),
    )

    companion object {
        const val MIN_STAGGER_MS: Long = 15L
        const val DEFAULT_STAGGER_MS: Long = 65L
        const val MAX_STAGGER_MS: Long = 400L

        const val MIN_ELEMENT_DURATION_MS: Long = 80L
        const val DEFAULT_ELEMENT_DURATION_MS: Long = 320L
        const val MAX_ELEMENT_DURATION_MS: Long = 1_500L

        /** Safety cap so giant multi-paragraph text blocks stay 60fps on 4 GB RAM devices. */
        const val MAX_ANIMATED_TOKENS: Int = 240
    }
}

/**
 * Single substring span inside a line of text ready for per-token canvas rendering.
 * [animatedIndex] is `-1` for whitespace-only spans that are not staggered independently.
 */
data class TextAnimatorToken(
    val startIndex: Int,
    val endIndex: Int,
    val animatedIndex: Int,
)

/**
 * Evaluated per-token transform in em-relative offsets (`offsetXEm`, `offsetYEm` multiplied by textSizePx).
 */
data class TextTokenTransform(
    val offsetXEm: Float = 0f,
    val offsetYEm: Float = 0f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
) {
    val isVisible: Boolean get() = opacity > 0.005f && scale > 0.01f

    companion object {
        val IDENTITY = TextTokenTransform()
        val HIDDEN = TextTokenTransform(opacity = 0f)
    }
}

/**
 * Deterministic, pure-Kotlin evaluator shared 1:1 between live preview (`EditorPreviewStage`)
 * and exported MP4 (`ExportOverlayCompositor`).
 */
object TextRangeAnimatorEvaluator {

    /**
     * Tokenizes [text] into spans covering `[0, text.length)` for [unit].
     * Non-whitespace spans receive sequential `animatedIndex` values (`0 until totalAnimated`).
     * Once `maxAnimatedTokens - 1` animated tokens have been emitted, the remaining tail is
     * coalesced into a single final span so list size and per-frame draw calls stay strictly bounded
     * even on very large pasted text blocks on 4 GB RAM devices.
     */
    fun tokenize(
        text: String,
        unit: TextAnimatorUnit,
        maxAnimatedTokens: Int = TextRangeAnimatorConfig.MAX_ANIMATED_TOKENS,
    ): List<TextAnimatorToken> {
        if (text.isEmpty()) return emptyList()
        val cap = maxAnimatedTokens.coerceAtLeast(1)
        val out = ArrayList<TextAnimatorToken>()
        var animIdx = 0
        var i = 0
        val n = text.length
        while (i < n) {
            val ch = text[i]
            if (ch.isWhitespace()) {
                val start = i
                while (i < n && text[i].isWhitespace()) i++
                out.add(TextAnimatorToken(startIndex = start, endIndex = i, animatedIndex = -1))
                continue
            }
            if (animIdx >= cap - 1) {
                out.add(TextAnimatorToken(startIndex = i, endIndex = n, animatedIndex = cap - 1))
                break
            }
            when (unit) {
                TextAnimatorUnit.WORD -> {
                    val start = i
                    while (i < n && !text[i].isWhitespace()) i++
                    out.add(TextAnimatorToken(startIndex = start, endIndex = i, animatedIndex = animIdx))
                    animIdx++
                }
                TextAnimatorUnit.CHARACTER -> {
                    val start = i
                    val iter = BreakIterator.getCharacterInstance()
                    iter.setText(text)
                    val nextBoundary = iter.following(start)
                    i = if (nextBoundary != BreakIterator.DONE && nextBoundary > start) nextBoundary else (start + 1)
                    out.add(TextAnimatorToken(startIndex = start, endIndex = i, animatedIndex = animIdx))
                    animIdx++
                }
            }
        }
        return out
    }

    fun countAnimatedTokens(tokens: List<TextAnimatorToken>): Int {
        var maxIdx = -1
        for (tok in tokens) {
            if (tok.animatedIndex > maxIdx) maxIdx = tok.animatedIndex
        }
        return maxIdx + 1
    }

    /**
     * Evaluates the deterministic [TextTokenTransform] for a single animated token at [elapsedMs].
     */
    fun evaluateToken(
        config: TextRangeAnimatorConfig?,
        animatedIndex: Int,
        totalAnimatedTokens: Int,
        elapsedMs: Long,
        clipDurationMs: Long,
    ): TextTokenTransform {
        if (config == null || !config.isActive || totalAnimatedTokens <= 0 || animatedIndex < 0) {
            return TextTokenTransform.IDENTITY
        }
        val safe = config.sanitized()
        val clampedCount = totalAnimatedTokens.coerceAtLeast(1)
        val clampedIdx = animatedIndex.coerceIn(0, clampedCount - 1)
        val clampedElapsed = elapsedMs.coerceAtLeast(0L)

        // Compute ordered rank starting at 0 for both even and odd token counts.
        val rank: Double
        val maxRank: Double
        when (safe.order) {
            TextAnimatorOrder.FORWARD -> {
                rank = clampedIdx.toDouble()
                maxRank = (clampedCount - 1).coerceAtLeast(0).toDouble()
            }
            TextAnimatorOrder.REVERSE -> {
                rank = (clampedCount - 1 - clampedIdx).toDouble()
                maxRank = (clampedCount - 1).coerceAtLeast(0).toDouble()
            }
            TextAnimatorOrder.CENTER_OUT -> {
                val center = (clampedCount - 1) / 2.0
                rank = floor(abs(clampedIdx - center))
                maxRank = ((clampedCount - 1) / 2).coerceAtLeast(0).toDouble()
            }
        }

        // Compress stagger automatically if total stagger + element duration exceeds clip duration
        // so short text clips always finish revealing before disappearing (no overrun floor).
        val requestedTotalMs = maxRank * safe.staggerMs.toDouble() + safe.elementDurationMs.toDouble()
        val timeScale = if (clipDurationMs > 0L && requestedTotalMs > clipDurationMs.toDouble()) {
            (clipDurationMs.toDouble() / requestedTotalMs).coerceIn(0.0, 1.0)
        } else {
            1.0
        }

        val effectiveStaggerMs = safe.staggerMs.toDouble() * timeScale
        val maxDurMs = if (clipDurationMs > 0L) clipDurationMs.toDouble() else safe.elementDurationMs.toDouble()
        val effectiveDurMs = (safe.elementDurationMs.toDouble() * timeScale)
            .coerceAtMost(maxDurMs)
            .coerceAtLeast(0.001)
        val tokenStartMs = rank * effectiveStaggerMs

        if (safe.preset == TextAnimatorPreset.WAVE_BOUNCE) {
            val localMs = clampedElapsed.toDouble() - tokenStartMs
            if (localMs < 0.0) return TextTokenTransform.HIDDEN
            val enterT = (localMs / effectiveDurMs).coerceIn(0.0, 1.0).toFloat()
            val easedEnter = KeyframeInterpolator.applyEasing(enterT, safe.easing)
            val phase = (clampedElapsed.toDouble() / 420.0) * 2.0 * PI - clampedIdx * 0.55
            val waveY = (-sin(phase) * 0.22 * easedEnter).toFloat()
            return TextTokenTransform(
                offsetYEm = waveY + (1f - easedEnter) * 0.35f,
                scale = (0.85f + 0.15f * easedEnter).coerceIn(0.1f, 1.5f),
                opacity = easedEnter.coerceIn(0f, 1f),
            )
        }

        val localMs = clampedElapsed.toDouble() - tokenStartMs
        if (localMs < 0.0) return TextTokenTransform.HIDDEN
        if (localMs >= effectiveDurMs) return TextTokenTransform.IDENTITY

        val rawT = (localMs / effectiveDurMs).toFloat().coerceIn(0f, 1f)
        val eased = KeyframeInterpolator.applyEasing(rawT, safe.easing)
        val rem = 1f - eased

        return when (safe.preset) {
            TextAnimatorPreset.NONE -> TextTokenTransform.IDENTITY
            TextAnimatorPreset.FADE_UP -> TextTokenTransform(
                offsetYEm = 0.55f * rem,
                opacity = eased.coerceIn(0f, 1f),
            )
            TextAnimatorPreset.POP_SCALE -> {
                val springVal = MotionCurves.spring(rawT, damping = 0.48f, frequency = 2.6f)
                TextTokenTransform(
                    scale = (0.20f + 0.80f * springVal).coerceIn(0.05f, 1.45f),
                    opacity = (rawT * 3.0f).coerceIn(0f, 1f),
                )
            }
            TextAnimatorPreset.SLIDE_LEFT -> TextTokenTransform(
                offsetXEm = 0.85f * rem,
                opacity = (rawT * 2.2f).coerceIn(0f, 1f),
            )
            TextAnimatorPreset.TYPEWRITER -> TextTokenTransform.IDENTITY
            TextAnimatorPreset.WAVE_BOUNCE -> TextTokenTransform.IDENTITY
            TextAnimatorPreset.TRACKING_EXPAND -> {
                val center = (clampedCount - 1) / 2f
                val signedDist = if (clampedCount > 1) (clampedIdx - center) / (clampedCount / 2f) else 0f
                TextTokenTransform(
                    offsetXEm = -signedDist * 0.65f * rem,
                    scale = (0.88f + 0.12f * eased).coerceIn(0.2f, 1.3f),
                    opacity = eased.coerceIn(0f, 1f),
                )
            }
            TextAnimatorPreset.DROP_IN -> {
                val springVal = MotionCurves.spring(rawT, damping = 0.44f, frequency = 2.4f)
                val dropRem = 1f - springVal
                TextTokenTransform(
                    offsetYEm = (-0.95f * dropRem).coerceIn(-1.4f, 0.45f),
                    rotationDegrees = (-10f * dropRem).coerceIn(-25f, 25f),
                    opacity = (rawT * 2.6f).coerceIn(0f, 1f),
                )
            }
        }
    }
}
