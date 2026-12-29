package com.projectmediapro.core.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * One frozen offline face-tracking sample in normalized clip coordinates (`[0, 1]`).
 * `timeMs` is local to the clip's playback timeline (`0..effectiveDurationMs`).
 */
@Serializable
data class FaceTrackSample(
    val timeMs: Long = 0L,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val radiusX: Float = DEFAULT_RADIUS,
    val radiusY: Float = DEFAULT_RADIUS,
    val confidence: Float = 1f,
) {
    fun sanitized(): FaceTrackSample = FaceTrackSample(
        timeMs = timeMs.coerceAtLeast(0L),
        centerX = cleanFinite(centerX, 0.5f).coerceIn(0f, 1f),
        centerY = cleanFinite(centerY, 0.5f).coerceIn(0f, 1f),
        radiusX = cleanFinite(radiusX, DEFAULT_RADIUS).coerceIn(MIN_RADIUS, MAX_RADIUS),
        radiusY = cleanFinite(radiusY, DEFAULT_RADIUS).coerceIn(MIN_RADIUS, MAX_RADIUS),
        confidence = cleanFinite(confidence, 1f).coerceIn(0f, 1f),
    )

    companion object {
        const val MIN_RADIUS: Float = 0.02f
        const val DEFAULT_RADIUS: Float = 0.14f
        const val MAX_RADIUS: Float = 0.50f

        private fun cleanFinite(v: Float, fallback: Float): Float =
            if (v.isFinite()) v else fallback
    }
}

@Serializable
enum class FaceBlurStyle {
    GAUSSIAN,
    PIXELATE,
    DARKEN,
}

/**
 * Frozen offline face-track data and Auto Face Blur Track Matte configuration stored on a video clip.
 * Zero live AI inference runs during preview or export. Schema-v1 safe defaults.
 */
@Serializable
data class FaceTrackConfig(
    val samples: List<FaceTrackSample> = emptyList(),
    val autoBlurEnabled: Boolean = false,
    val blurStyle: FaceBlurStyle = FaceBlurStyle.GAUSSIAN,
    val blurStrength: Float = DEFAULT_BLUR_STRENGTH,
    val blurFeather: Float = DEFAULT_BLUR_FEATHER,
    val blurScale: Float = DEFAULT_BLUR_SCALE,
) {
    val hasSamples: Boolean
        get() = samples.isNotEmpty()

    val hasActiveBlur: Boolean
        get() = autoBlurEnabled && samples.isNotEmpty() && blurStrength > 0.001f

    val isIdentity: Boolean
        get() = samples.isEmpty()

    fun sanitized(): FaceTrackConfig {
        val dedupedByTime = LinkedHashMap<Long, FaceTrackSample>()
        for (raw in samples.asSequence().take(MAX_SAMPLES)) {
            val clean = raw.sanitized()
            val prev = dedupedByTime[clean.timeMs]
            if (prev == null || clean.confidence > prev.confidence) {
                dedupedByTime[clean.timeMs] = clean
            }
        }
        val cleanSamples = dedupedByTime.values.sortedBy { it.timeMs }
        return FaceTrackConfig(
            samples = cleanSamples,
            autoBlurEnabled = autoBlurEnabled && cleanSamples.isNotEmpty(),
            blurStyle = blurStyle,
            blurStrength = cleanFinite(blurStrength, DEFAULT_BLUR_STRENGTH).coerceIn(0f, 1f),
            blurFeather = cleanFinite(blurFeather, DEFAULT_BLUR_FEATHER).coerceIn(MIN_BLUR_FEATHER, MAX_BLUR_FEATHER),
            blurScale = cleanFinite(blurScale, DEFAULT_BLUR_SCALE).coerceIn(MIN_BLUR_SCALE, MAX_BLUR_SCALE),
        )
    }

    companion object {
        const val MAX_SAMPLES: Int = 240
        const val DEFAULT_BLUR_STRENGTH: Float = 0.78f
        const val DEFAULT_BLUR_FEATHER: Float = 0.25f
        const val MIN_BLUR_FEATHER: Float = 0.02f
        const val MAX_BLUR_FEATHER: Float = 0.60f
        const val DEFAULT_BLUR_SCALE: Float = 1.25f
        const val MIN_BLUR_SCALE: Float = 0.60f
        const val MAX_BLUR_SCALE: Float = 2.20f

        val EMPTY = FaceTrackConfig()

        private fun cleanFinite(v: Float, fallback: Float): Float =
            if (v.isFinite()) v else fallback
    }
}

@Serializable
enum class ParentLinkMode {
    NONE,
    FACE_LOCK,
}

/**
 * Null Parenting / Face-Lock binding stored on an overlay or text clip so its position and scale
 * follow a parent video clip's frozen [FaceTrackConfig] 1:1 in preview and export.
 */
@Serializable
data class LayerParentLink(
    val parentClipId: String = "",
    val mode: ParentLinkMode = ParentLinkMode.NONE,
    val followPosition: Boolean = true,
    val followScale: Boolean = true,
    val anchorTimeMs: Long = 0L,
) {
    val isActive: Boolean
        get() = mode != ParentLinkMode.NONE && parentClipId.isNotBlank()

    fun sanitized(): LayerParentLink = LayerParentLink(
        parentClipId = parentClipId.trim(),
        mode = if (parentClipId.isBlank()) ParentLinkMode.NONE else mode,
        followPosition = followPosition,
        followScale = followScale,
        anchorTimeMs = anchorTimeMs.coerceAtLeast(0L),
    )

    companion object {
        val NONE = LayerParentLink()
    }
}

/**
 * Pure-Kotlin evaluator for frozen face tracks, EMA jitter smoothing, and Null Parenting /
 * Face-Lock overlay transforms shared 1:1 between live preview and Media3 export.
 */
object FaceTrackEvaluator {

    const val MAX_EXTRAPOLATE_GAP_MS: Long = 2_000L

    /**
     * Forward-backward exponential moving average smoothing to remove frame-to-frame detector jitter
     * while preserving responsiveness and zero phase lag.
     */
    fun smoothSamples(
        raw: List<FaceTrackSample>,
        alpha: Float = 0.35f,
    ): List<FaceTrackSample> {
        if (raw.size <= 1) return raw.map { it.sanitized() }
        val safeAlpha = (if (alpha.isFinite()) alpha else 0.35f).coerceIn(0.05f, 1f)
        val sorted = raw.map { it.sanitized() }.sortedBy { it.timeMs }
        val n = sorted.size
        val fwd = ArrayList<FaceTrackSample>(n)
        var cur = sorted[0]
        fwd.add(cur)
        for (i in 1 until n) {
            val s = sorted[i]
            cur = s.copy(
                centerX = lerp(cur.centerX, s.centerX, safeAlpha),
                centerY = lerp(cur.centerY, s.centerY, safeAlpha),
                radiusX = lerp(cur.radiusX, s.radiusX, safeAlpha),
                radiusY = lerp(cur.radiusY, s.radiusY, safeAlpha),
            ).sanitized()
            fwd.add(cur)
        }
        val bwd = arrayOfNulls<FaceTrackSample>(n)
        var tail = fwd[n - 1]
        bwd[n - 1] = tail
        for (i in n - 2 downTo 0) {
            val s = fwd[i]
            tail = s.copy(
                centerX = lerp(tail.centerX, s.centerX, safeAlpha),
                centerY = lerp(tail.centerY, s.centerY, safeAlpha),
                radiusX = lerp(tail.radiusX, s.radiusX, safeAlpha),
                radiusY = lerp(tail.radiusY, s.radiusY, safeAlpha),
            ).sanitized()
            bwd[i] = tail
        }
        return List(n) { idx -> bwd[idx] ?: sorted[idx] }
    }

    /**
     * Evaluates the interpolated [FaceTrackSample] at [localClipTimeMs].
     * Returns null when [samples] is empty or [localClipTimeMs] lies more than
     * [MAX_EXTRAPOLATE_GAP_MS] outside the tracked range.
     */
    fun sampleAt(
        samples: List<FaceTrackSample>,
        localClipTimeMs: Long,
    ): FaceTrackSample? {
        if (samples.isEmpty()) return null
        val t = localClipTimeMs.coerceAtLeast(0L)
        val first = samples.first()
        if (samples.size == 1) {
            return if (abs(t - first.timeMs) <= MAX_EXTRAPOLATE_GAP_MS) first else null
        }
        if (t <= first.timeMs) {
            return if (first.timeMs - t <= MAX_EXTRAPOLATE_GAP_MS) first else null
        }
        val last = samples.last()
        if (t >= last.timeMs) {
            return if (t - last.timeMs <= MAX_EXTRAPOLATE_GAP_MS) last else null
        }
        // Binary search for bracketing samples
        var lo = 0
        var hi = samples.size - 1
        while (lo + 1 < hi) {
            val mid = (lo + hi) ushr 1
            if (samples[mid].timeMs <= t) lo = mid else hi = mid
        }
        val a = samples[lo]
        val b = samples[hi]
        val span = (b.timeMs - a.timeMs).coerceAtLeast(1L)
        val frac = ((t - a.timeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        return FaceTrackSample(
            timeMs = t,
            centerX = lerp(a.centerX, b.centerX, frac),
            centerY = lerp(a.centerY, b.centerY, frac),
            radiusX = lerp(a.radiusX, b.radiusX, frac),
            radiusY = lerp(a.radiusY, b.radiusY, frac),
            confidence = lerp(a.confidence, b.confidence, frac),
        ).sanitized()
    }

    /**
     * Resolves the timeline start offset (ms) of [clipId] on the main video track, or null if not found.
     */
    fun findMainVideoClipWindow(project: Project, clipId: String): Pair<Clip, Long>? {
        if (clipId.isBlank()) return null
        var cursorMs = 0L
        for (clip in project.videoClips()) {
            val durMs = TimelineSanitizer.effectiveDurationMs(clip)
            if (clip.id == clipId) return clip to cursorMs
            cursorMs += durMs.coerceAtLeast(0L)
        }
        return null
    }

    /**
     * Applies Null Parenting / Face-Lock delta from the bound parent video clip's frozen face track
     * onto [base]. Returns [base] unchanged if no active parent link or no valid face sample exists.
     */
    fun applyParentLink(
        project: Project,
        overlayClip: Clip,
        timelineMs: Long,
        base: ResolvedOverlayTransform,
    ): ResolvedOverlayTransform {
        val link = overlayClip.parentLink?.sanitized() ?: return base
        if (!link.isActive || link.mode != ParentLinkMode.FACE_LOCK) return base
        val (parentClip, parentStartMs) = findMainVideoClipWindow(project, link.parentClipId) ?: return base
        val rawFaceTrack = parentClip.visualEffects?.faceTrack ?: return base
        val samples = if (isSortedAndBounded(rawFaceTrack.samples)) {
            rawFaceTrack.samples
        } else {
            rawFaceTrack.sanitized().samples
        }
        if (samples.isEmpty()) return base

        val parentDurMs = TimelineSanitizer.effectiveDurationMs(parentClip).coerceAtLeast(1L)
        if (timelineMs < parentStartMs || timelineMs > parentStartMs + parentDurMs) return base
        val curLocalMs = (timelineMs - parentStartMs).coerceIn(0L, parentDurMs)
        val anchorTimelineMs = if (link.anchorTimeMs > 0L) link.anchorTimeMs else overlayClip.startTimeMs.coerceAtLeast(parentStartMs)
        val anchorLocalMs = (anchorTimelineMs - parentStartMs).coerceIn(0L, parentDurMs)

        val anchorSample = sampleAt(samples, anchorLocalMs) ?: samples.first()
        val curSample = sampleAt(samples, curLocalMs) ?: return base

        val dx = if (link.followPosition) curSample.centerX - anchorSample.centerX else 0f
        val dy = if (link.followPosition) curSample.centerY - anchorSample.centerY else 0f
        val scaleRatio = if (link.followScale) {
            (curSample.radiusX / anchorSample.radiusX.coerceAtLeast(FaceTrackSample.MIN_RADIUS)).coerceIn(0.4f, 2.5f)
        } else {
            1f
        }

        return base.copy(
            centerX = (base.centerX + dx).coerceIn(0f, 1f),
            centerY = (base.centerY + dy).coerceIn(0f, 1f),
            scale = (base.scale * scaleRatio).coerceIn(OverlayKeyframe.MIN_SCALE, OverlayKeyframe.MAX_SCALE),
        )
    }

    private fun isSortedAndBounded(samples: List<FaceTrackSample>): Boolean {
        if (samples.isEmpty() || samples.size > FaceTrackConfig.MAX_SAMPLES) return false
        var prevTime = -1L
        for (s in samples) {
            if (s.timeMs < 0L || s.timeMs <= prevTime) return false
            if (!s.centerX.isFinite() || !s.centerY.isFinite() || !s.radiusX.isFinite() || !s.radiusY.isFinite()) {
                return false
            }
            prevTime = s.timeMs
        }
        return true
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
