package com.projectmediapro.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class VideoFilterPreset {
    NONE,
    VIVID,
    WARM,
    COOL,
    CINEMA,
    VINTAGE,
    BW,
    FADE_FILM,
    DREAMY_GLOW,
    RETRO_FILM,
    CYBER_NEON,
    NOIR_PUNCH,
    MISTY_MOSS,
    GOLDEN_SUNSET,
    CRIMSON_MOOD,
    MOODY,
    MATTE,
}

@Serializable
enum class ClipTransition {
    NONE,
    FADE_BLACK,
    FADE_WHITE,
    ZOOM_IN,
    ZOOM_OUT,
    WHIP_LEFT,
    WHIP_RIGHT,
    SLIDE_UP,
    SLIDE_DOWN,
    SPIN_CW,
    SPIN_CCW,
    FLASH_ZOOM,
    DREAM_BLUR,
    GLITCH_WHIP,
    MORPH_CUT,
    LUMA_BURN,
    SWIRL_TWIST,
    RIPPLE_WAVE,
    PIXEL_MOSAIC,
    PRISM_SPLIT,
    RADIAL_WIPE,
    CIRCLE_IRIS,
    DIAMOND_GRID,
    DOORWAY_SPLIT,
    BARREL_WARP,
    GLITCH_SLICES,
    KALEIDO_SPIN,
    HEX_DISSOLVE,
}

@Serializable
enum class RainGlassPreset {
    SOFT_MIST,
    MIDNIGHT_RAIN,
    HEAVY_STORM,
    CLEAR_DROPS,
}

@Serializable
enum class RainBlurType {
    /** Crystalline frosted-glass scatter with razor-sharp drop cutouts. */
    GLASS,
    /** Smooth silky bokeh blur behind crystal-clear refracted drops. */
    GAUSSIAN,
}

/**
 * Node-Video-style native GPU Raindrop Glass Refraction configuration.
 * All fields have schema-v1 safe defaults.
 */
@Serializable
data class RainGlassConfig(
    val enabled: Boolean = false,
    val preset: RainGlassPreset = RainGlassPreset.MIDNIGHT_RAIN,
    val density: Float = 0.62f,
    val dropSize: Float = 1.05f,
    val fallSpeed: Float = 0.85f,
    val refraction: Float = 0.80f,
    val fogBlur: Float = 0.45f,
    val gloss: Float = 0.95f,
    val blurType: RainBlurType = RainBlurType.GLASS,
) {
    val isIdentity: Boolean
        get() = !enabled

    fun sanitized(): RainGlassConfig = copy(
        density = cleanFinite(density, 0.62f).coerceIn(0f, 1f),
        dropSize = cleanFinite(dropSize, 1.05f).coerceIn(0.5f, 2.0f),
        fallSpeed = cleanFinite(fallSpeed, 0.85f).coerceIn(0f, 2.5f),
        refraction = cleanFinite(refraction, 0.80f).coerceIn(0f, 1.5f),
        fogBlur = cleanFinite(fogBlur, 0.45f).coerceIn(0f, 2.0f),
        gloss = cleanFinite(gloss, 0.95f).coerceIn(0f, 1.5f),
    )

    companion object {
        fun forPreset(
            preset: RainGlassPreset,
            enabled: Boolean = true,
            blurType: RainBlurType = RainBlurType.GLASS,
        ): RainGlassConfig = when (preset) {
            RainGlassPreset.SOFT_MIST -> RainGlassConfig(
                enabled = enabled,
                preset = preset,
                density = 0.35f,
                dropSize = 0.75f,
                fallSpeed = 0.45f,
                refraction = 0.45f,
                fogBlur = 0.95f,
                gloss = 0.55f,
                blurType = blurType,
            )
            RainGlassPreset.MIDNIGHT_RAIN -> RainGlassConfig(
                enabled = enabled,
                preset = preset,
                density = 0.62f,
                dropSize = 1.05f,
                fallSpeed = 0.85f,
                refraction = 0.80f,
                fogBlur = 0.55f,
                gloss = 0.95f,
                blurType = blurType,
            )
            RainGlassPreset.HEAVY_STORM -> RainGlassConfig(
                enabled = enabled,
                preset = preset,
                density = 0.92f,
                dropSize = 1.35f,
                fallSpeed = 1.45f,
                refraction = 1.00f,
                fogBlur = 1.10f,
                gloss = 1.15f,
                blurType = blurType,
            )
            RainGlassPreset.CLEAR_DROPS -> RainGlassConfig(
                enabled = enabled,
                preset = preset,
                density = 0.50f,
                dropSize = 1.10f,
                fallSpeed = 0.65f,
                refraction = 0.90f,
                fogBlur = 0.0f,
                gloss = 1.05f,
                blurType = blurType,
            )
        }

        private fun cleanFinite(value: Float, fallback: Float): Float =
            if (value.isNaN() || value.isInfinite()) fallback else value
    }
}

/**
 * Node-Video-style native GPU Highlight Bloom / Glow configuration shared 1:1 between preview and export.
 * All fields have schema-v1 safe defaults.
 */
@Serializable
data class GlowConfig(
    val enabled: Boolean = false,
    val scattering: Float = 7.0f,
    val threshold: Float = 0.45f,
    val intensity: Float = 1.5f,
    val glowColorArgb: Int = DEFAULT_GLOW_COLOR_ARGB,
) {
    val isIdentity: Boolean
        get() = !enabled || intensity <= 0.001f || threshold >= 0.999f

    fun sanitized(): GlowConfig = copy(
        scattering = cleanFinite(scattering, 7.0f).coerceIn(0f, 15.0f),
        threshold = cleanFinite(threshold, 0.45f).coerceIn(0f, 1.0f),
        intensity = cleanFinite(intensity, 1.5f).coerceIn(0f, 100.0f),
    )

    companion object {
        const val DEFAULT_GLOW_COLOR_ARGB: Int = 0xFFFFFFFF.toInt()

        private fun cleanFinite(value: Float, fallback: Float): Float =
            if (value.isNaN() || value.isInfinite()) fallback else value
    }
}

/** Directional / shutter motion blur configuration shared 1:1 between preview and export. */
@Serializable
data class MotionBlurConfig(
    val intensity: Float = 0f,
    val angleDegrees: Float = 0f,
) {
    val isIdentity: Boolean
        get() = intensity <= 0.001f

    fun sanitized(): MotionBlurConfig {
        val safeIntensity = if (intensity.isNaN() || intensity.isInfinite()) 0f else intensity.coerceIn(0f, 1f)
        val safeAngle = if (angleDegrees.isNaN() || angleDegrees.isInfinite()) 0f else ((angleDegrees % 360f) + 360f) % 360f
        return copy(intensity = safeIntensity, angleDegrees = safeAngle)
    }
}

@Serializable
data class CustomLutConfig(
    val lutId: String = "",
    val displayName: String = "",
    val intensity: Float = 1f,
) {
    val isIdentity: Boolean
        get() = lutId.isBlank() || intensity <= 0.001f

    fun sanitized(): CustomLutConfig {
        val trimmedId = lutId.trim()
        val safeId = if (SAFE_LUT_ID_REGEX.matches(trimmedId)) trimmedId else ""
        val safeName = displayName.trim().take(48)
        val safeIntensity = if (intensity.isNaN() || intensity.isInfinite()) 1f else intensity.coerceIn(0f, 1f)
        return copy(
            lutId = if (safeIntensity <= 0.001f) "" else safeId,
            displayName = if (safeId.isEmpty() || safeIntensity <= 0.001f) "" else safeName,
            intensity = safeIntensity,
        )
    }

    companion object {
        private val SAFE_LUT_ID_REGEX = Regex("^[a-z0-9_-]{1,64}$")
    }
}

data class ClipTransitionTransform(
    val scale: Float = 1f,
    val translationXFraction: Float = 0f,
    val translationYFraction: Float = 0f,
    val rotationDegrees: Float = 0f,
    val scrimAlpha: Float = 0f,
    val scrimIsWhite: Boolean = false,
    val blurIntensity: Float = 0f,
    val blurAngleDegrees: Float = 0f,
    val radialBlur: Float = 0f,
    val lumaBurn: Float = 0f,
    val mirrorEdges: Boolean = false,
    val swirlStrength: Float = 0f,
    val rippleStrength: Float = 0f,
    val pixelateStrength: Float = 0f,
    val prismSplit: Float = 0f,
    val glTransitionMode: Int = GL_MODE_NONE,
    val glTransitionProgress: Float = 0f,
) {
    val isIdentity: Boolean
        get() = scale == 1f &&
            translationXFraction == 0f &&
            translationYFraction == 0f &&
            kotlin.math.abs(rotationDegrees) <= 0.01f &&
            scrimAlpha <= 0.001f &&
            blurIntensity <= 0.001f &&
            radialBlur <= 0.001f &&
            lumaBurn <= 0.001f &&
            !mirrorEdges &&
            kotlin.math.abs(swirlStrength) <= 0.001f &&
            rippleStrength <= 0.001f &&
            pixelateStrength <= 0.001f &&
            prismSplit <= 0.001f &&
            (glTransitionMode !in 1..MAX_GL_MODE || !glTransitionProgress.isFinite() || glTransitionProgress <= 0.001f)

    fun combine(other: ClipTransitionTransform): ClipTransitionTransform {
        if (other.isIdentity) return this
        if (this.isIdentity) return other
        val a1 = scrimAlpha.coerceIn(0f, 1f)
        val a2 = other.scrimAlpha.coerceIn(0f, 1f)
        val combinedAlpha = (1f - (1f - a1) * (1f - a2)).coerceIn(0f, 1f)
        val safeSwirl = (if (swirlStrength.isFinite()) swirlStrength else 0f) +
            (if (other.swirlStrength.isFinite()) other.swirlStrength else 0f)
        val safeRipple = maxOf(
            if (rippleStrength.isFinite()) rippleStrength else 0f,
            if (other.rippleStrength.isFinite()) other.rippleStrength else 0f,
        )
        val safePixelate = maxOf(
            if (pixelateStrength.isFinite()) pixelateStrength else 0f,
            if (other.pixelateStrength.isFinite()) other.pixelateStrength else 0f,
        )
        val safePrism = maxOf(
            if (prismSplit.isFinite()) prismSplit else 0f,
            if (other.prismSplit.isFinite()) other.prismSplit else 0f,
        )
        val thisGlActive = glTransitionMode in 1..MAX_GL_MODE &&
            glTransitionProgress.isFinite() &&
            glTransitionProgress > 0.001f
        val otherGlActive = other.glTransitionMode in 1..MAX_GL_MODE &&
            other.glTransitionProgress.isFinite() &&
            other.glTransitionProgress > 0.001f
        val thisGlProg = if (thisGlActive) glTransitionProgress.coerceIn(0f, 1f) else 0f
        val otherGlProg = if (otherGlActive) other.glTransitionProgress.coerceIn(0f, 1f) else 0f
        val mergedGlMode = when {
            otherGlActive && otherGlProg >= thisGlProg -> other.glTransitionMode
            thisGlActive -> glTransitionMode
            else -> GL_MODE_NONE
        }
        val mergedGlProg = when {
            otherGlActive && otherGlProg >= thisGlProg -> otherGlProg
            thisGlActive -> thisGlProg
            else -> 0f
        }
        val s1 = if (scale.isFinite()) scale else 1f
        val s2 = if (other.scale.isFinite()) other.scale else 1f
        val tx1 = if (translationXFraction.isFinite()) translationXFraction else 0f
        val tx2 = if (other.translationXFraction.isFinite()) other.translationXFraction else 0f
        val ty1 = if (translationYFraction.isFinite()) translationYFraction else 0f
        val ty2 = if (other.translationYFraction.isFinite()) other.translationYFraction else 0f
        val r1 = if (rotationDegrees.isFinite()) rotationDegrees else 0f
        val r2 = if (other.rotationDegrees.isFinite()) other.rotationDegrees else 0f
        val b1 = if (blurIntensity.isFinite()) blurIntensity else 0f
        val b2 = if (other.blurIntensity.isFinite()) other.blurIntensity else 0f
        val rb1 = if (radialBlur.isFinite()) radialBlur else 0f
        val rb2 = if (other.radialBlur.isFinite()) other.radialBlur else 0f
        val lb1 = if (lumaBurn.isFinite()) lumaBurn else 0f
        val lb2 = if (other.lumaBurn.isFinite()) other.lumaBurn else 0f
        return ClipTransitionTransform(
            scale = (s1 * s2).coerceIn(0.35f, 2.0f),
            translationXFraction = (tx1 + tx2).coerceIn(-1f, 1f),
            translationYFraction = (ty1 + ty2).coerceIn(-1f, 1f),
            rotationDegrees = (r1 + r2).coerceIn(-180f, 180f),
            scrimAlpha = if (combinedAlpha.isFinite()) combinedAlpha else 0f,
            scrimIsWhite = if (a2 > a1) other.scrimIsWhite else scrimIsWhite,
            blurIntensity = maxOf(b1, b2),
            blurAngleDegrees = if (b2 > b1) (if (other.blurAngleDegrees.isFinite()) other.blurAngleDegrees else 0f) else (if (blurAngleDegrees.isFinite()) blurAngleDegrees else 0f),
            radialBlur = maxOf(rb1, rb2),
            lumaBurn = maxOf(lb1, lb2),
            mirrorEdges = mirrorEdges || other.mirrorEdges,
            swirlStrength = safeSwirl.coerceIn(-1f, 1f),
            rippleStrength = safeRipple.coerceIn(0f, 1f),
            pixelateStrength = safePixelate.coerceIn(0f, 1f),
            prismSplit = safePrism.coerceIn(0f, 1f),
            glTransitionMode = mergedGlMode,
            glTransitionProgress = mergedGlProg,
        )
    }

    companion object {
        const val GL_MODE_NONE: Int = 0
        const val GL_MODE_RADIAL_WIPE: Int = 1
        const val GL_MODE_CIRCLE_IRIS: Int = 2
        const val GL_MODE_DIAMOND_GRID: Int = 3
        const val GL_MODE_DOORWAY_SPLIT: Int = 4
        const val GL_MODE_BARREL_WARP: Int = 5
        const val GL_MODE_GLITCH_SLICES: Int = 6
        const val GL_MODE_KALEIDO_SPIN: Int = 7
        const val GL_MODE_HEX_DISSOLVE: Int = 8
        const val MAX_GL_MODE: Int = GL_MODE_HEX_DISSOLVE

        val IDENTITY = ClipTransitionTransform()
    }
}

@Serializable
data class ClipVisualEffects(
    val filter: VideoFilterPreset = VideoFilterPreset.NONE,
    val lookIntensity: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val vignette: Float = 0f,
    val sharpen: Float = 0f,
    val filmGrain: Float = 0f,
    val halation: Float = 0f,
    val halftone: Float = 0f,
    val flowWarp: Float = 0f,
    val flowAura: Float = 0f,
    val selectiveHueStrength: Float = 0f,
    val selectiveHueTarget: Float = 0f,
    val crtRetro: Float = 0f,
    val slitScan: Float = 0f,
    val transitionIn: ClipTransition = ClipTransition.NONE,
    val fadeInMs: Long = 0L,
    val transitionOut: ClipTransition = ClipTransition.NONE,
    val fadeOutMs: Long = 0L,
    val rainGlass: RainGlassConfig? = null,
    val motionBlur: MotionBlurConfig? = null,
    val glow: GlowConfig? = null,
    val customLut: CustomLutConfig? = null,
    val cornerPin: CornerPinConfig? = null,
    val autoCutout: AutoCutoutConfig? = null,
    val depthBlur: DepthBlurConfig? = null,
    val layerStyle: LayerStyleConfig? = null,
    val trackMatte: TrackMatteConfig? = null,
    val faceTrack: FaceTrackConfig? = null,
) {
    val hasFades: Boolean
        get() = (transitionIn != ClipTransition.NONE && fadeInMs > 0L) ||
            (transitionOut != ClipTransition.NONE && fadeOutMs > 0L)

    val hasMorphCut: Boolean
        get() = (transitionIn == ClipTransition.MORPH_CUT && fadeInMs > 0L) ||
            (transitionOut == ClipTransition.MORPH_CUT && fadeOutMs > 0L)

    /** True when any transition requires the color/transform shader pass (excludes MORPH_CUT). */
    val hasGradeTransitions: Boolean
        get() = (transitionIn != ClipTransition.NONE && transitionIn != ClipTransition.MORPH_CUT && fadeInMs > 0L) ||
            (transitionOut != ClipTransition.NONE && transitionOut != ClipTransition.MORPH_CUT && fadeOutMs > 0L)

    val hasRainGlass: Boolean
        get() = rainGlass?.enabled == true

    val hasMotionBlur: Boolean
        get() = motionBlur != null && !motionBlur.sanitized().isIdentity

    val hasGlow: Boolean
        get() = glow != null && !glow.sanitized().isIdentity

    val hasCustomLut: Boolean
        get() = customLut != null && !customLut.sanitized().isIdentity

    val hasCornerPin: Boolean
        get() = cornerPin != null && !cornerPin.sanitized().isIdentity

    val hasAutoCutout: Boolean
        get() = autoCutout?.sanitized()?.enabled == true

    val hasDepthBlur: Boolean
        get() = depthBlur != null && !depthBlur.sanitized().isIdentity

    val hasLayerStyle: Boolean
        get() = layerStyle != null && !layerStyle.sanitized().isIdentity

    val hasTrackMatte: Boolean
        get() = trackMatte != null && !trackMatte.sanitized().isIdentity

    val hasFaceTrack: Boolean
        get() = faceTrack != null && !faceTrack.sanitized().isIdentity

    val hasActiveFaceBlur: Boolean
        get() = faceTrack?.sanitized()?.hasActiveBlur == true

    val isIdentity: Boolean
        get() = (filter == VideoFilterPreset.NONE || lookIntensity <= 0.001f) &&
            brightness == 0f &&
            contrast == 0f &&
            saturation == 0f &&
            warmth == 0f &&
            tint == 0f &&
            highlights == 0f &&
            shadows == 0f &&
            vignette == 0f &&
            sharpen == 0f &&
            filmGrain == 0f &&
            halation == 0f &&
            halftone == 0f &&
            flowWarp == 0f &&
            flowAura == 0f &&
            selectiveHueStrength == 0f &&
            crtRetro == 0f &&
            slitScan == 0f &&
            !hasFades &&
            !hasRainGlass &&
            !hasMotionBlur &&
            !hasGlow &&
            !hasCustomLut &&
            !hasCornerPin &&
            !hasAutoCutout &&
            !hasDepthBlur &&
            !hasLayerStyle &&
            !hasTrackMatte &&
            !hasFaceTrack

    fun sanitized(maxClipDurationMs: Long? = null): ClipVisualEffects {
        val maxFadeMs = if (maxClipDurationMs != null && maxClipDurationMs > 0L) {
            minOf(MAX_FADE_MS, maxClipDurationMs / 2L)
        } else {
            MAX_FADE_MS
        }
        val cleanInMs = when (transitionIn) {
            ClipTransition.NONE -> 0L
            ClipTransition.MORPH_CUT -> fadeInMs.coerceIn(0L, minOf(MAX_MORPH_CUT_MS, maxFadeMs))
            else -> fadeInMs.coerceIn(0L, maxFadeMs)
        }
        val cleanOutMs = when (transitionOut) {
            ClipTransition.NONE -> 0L
            ClipTransition.MORPH_CUT -> fadeOutMs.coerceIn(0L, minOf(MAX_MORPH_CUT_MS, maxFadeMs))
            else -> fadeOutMs.coerceIn(0L, maxFadeMs)
        }
        val cleanRain = rainGlass?.sanitized()?.takeUnless { it.isIdentity }
        val cleanBlur = motionBlur?.sanitized()?.takeUnless { it.isIdentity }
        val cleanGlow = glow?.sanitized()?.takeUnless { it.isIdentity }
        val cleanLut = customLut?.sanitized()?.takeUnless { it.isIdentity }
        val cleanCornerPin = cornerPin?.sanitized()?.takeUnless { it.isIdentity }
        val cleanAutoCutout = autoCutout?.sanitized()?.takeUnless { it.isIdentity }
        val cleanDepthBlur = depthBlur?.sanitized()?.takeUnless { it.isIdentity }
        val cleanLayerStyle = layerStyle?.sanitized()?.takeUnless { it.isIdentity }
        val cleanTrackMatte = trackMatte?.sanitized()?.takeUnless { it.isIdentity }
        val cleanFaceTrack = faceTrack?.sanitized()?.takeUnless { it.isIdentity }
        val cleanLookIntensity = clampFloat(lookIntensity, 0f, 1f, fallback = 1f)
        val cleanFilter = if (cleanLookIntensity <= 0.001f) VideoFilterPreset.NONE else filter
        return copy(
            filter = cleanFilter,
            lookIntensity = if (cleanFilter == VideoFilterPreset.NONE) 1f else cleanLookIntensity,
            brightness = clampFloat(brightness, MIN_BRIGHTNESS, MAX_BRIGHTNESS),
            contrast = clampFloat(contrast, MIN_CONTRAST, MAX_CONTRAST),
            saturation = clampFloat(saturation, MIN_SATURATION, MAX_SATURATION),
            warmth = clampFloat(warmth, MIN_WARMTH, MAX_WARMTH),
            tint = clampFloat(tint, MIN_TINT, MAX_TINT),
            highlights = clampFloat(highlights, MIN_TONE, MAX_TONE),
            shadows = clampFloat(shadows, MIN_TONE, MAX_TONE),
            vignette = clampFloat(vignette, 0f, 1f),
            sharpen = clampFloat(sharpen, 0f, 1f),
            filmGrain = clampFloat(filmGrain, 0f, 1f),
            halation = clampFloat(halation, 0f, 1f),
            halftone = clampFloat(halftone, 0f, 1f),
            flowWarp = clampFloat(flowWarp, 0f, 1f),
            flowAura = clampFloat(flowAura, 0f, 1f),
            selectiveHueStrength = clampFloat(selectiveHueStrength, 0f, 1f),
            selectiveHueTarget = if (selectiveHueTarget.isFinite()) {
                ((selectiveHueTarget % 360f) + 360f) % 360f
            } else {
                0f
            },
            crtRetro = clampFloat(crtRetro, 0f, 1f),
            slitScan = clampFloat(slitScan, 0f, 1f),
            transitionIn = if (cleanInMs > 0L) transitionIn else ClipTransition.NONE,
            fadeInMs = cleanInMs,
            transitionOut = if (cleanOutMs > 0L) transitionOut else ClipTransition.NONE,
            fadeOutMs = cleanOutMs,
            rainGlass = cleanRain,
            motionBlur = cleanBlur,
            glow = cleanGlow,
            customLut = cleanLut,
            cornerPin = cleanCornerPin,
            autoCutout = cleanAutoCutout,
            depthBlur = cleanDepthBlur,
            layerStyle = cleanLayerStyle,
            trackMatte = cleanTrackMatte,
            faceTrack = cleanFaceTrack,
        )
    }


    fun transitionTransformAt(
        positionInClipMs: Long,
        clipDurationMs: Long,
    ): ClipTransitionTransform {
        if (clipDurationMs <= 0L) return ClipTransitionTransform.IDENTITY
        val safe = sanitized(clipDurationMs)
        val posMs = positionInClipMs.coerceIn(0L, clipDurationMs)
        if (safe.transitionIn != ClipTransition.NONE && safe.fadeInMs > 0L && posMs < safe.fadeInMs) {
            val raw = (1f - posMs.toFloat() / safe.fadeInMs.toFloat()).coerceIn(0f, 1f)
            return evalTransitionTransform(safe.transitionIn, raw, isExiting = false)
        }
        if (safe.transitionOut != ClipTransition.NONE && safe.fadeOutMs > 0L) {
            val outStart = clipDurationMs - safe.fadeOutMs
            if (posMs >= outStart) {
                val raw = ((posMs - outStart).toFloat() / safe.fadeOutMs.toFloat()).coerceIn(0f, 1f)
                return evalTransitionTransform(safe.transitionOut, raw, isExiting = true)
            }
        }
        return ClipTransitionTransform.IDENTITY
    }

    private fun evalTransitionTransform(
        transition: ClipTransition,
        rawAmount: Float,
        isExiting: Boolean,
    ): ClipTransitionTransform {
        val eased = MotionCurves.smoothstep(rawAmount)
        val dir = if (isExiting) -1f else 1f
        return when (transition) {
            ClipTransition.NONE -> ClipTransitionTransform.IDENTITY
            ClipTransition.FADE_BLACK -> ClipTransitionTransform(scrimAlpha = eased, scrimIsWhite = false)
            ClipTransition.FADE_WHITE -> ClipTransitionTransform(scrimAlpha = eased, scrimIsWhite = true)
            ClipTransition.ZOOM_IN -> ClipTransitionTransform(
                scale = 1f + 0.36f * eased,
                scrimAlpha = (eased * 0.16f).coerceIn(0f, 0.25f),
                radialBlur = (eased * 0.85f).coerceIn(0f, 1f),
            )
            ClipTransition.ZOOM_OUT -> ClipTransitionTransform(
                scale = (1f - 0.24f * eased).coerceAtLeast(0.72f),
                scrimAlpha = (eased * 0.18f).coerceIn(0f, 0.25f),
                radialBlur = (eased * 0.85f).coerceIn(0f, 1f),
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.WHIP_LEFT -> ClipTransitionTransform(
                scale = 1f + 0.10f * eased,
                translationXFraction = -0.35f * eased * dir,
                scrimAlpha = (eased * 0.14f).coerceIn(0f, 0.20f),
                blurIntensity = (eased * 0.95f).coerceIn(0f, 1f),
                blurAngleDegrees = 0f,
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.WHIP_RIGHT -> ClipTransitionTransform(
                scale = 1f + 0.10f * eased,
                translationXFraction = 0.35f * eased * dir,
                scrimAlpha = (eased * 0.14f).coerceIn(0f, 0.20f),
                blurIntensity = (eased * 0.95f).coerceIn(0f, 1f),
                blurAngleDegrees = 0f,
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.SLIDE_UP -> ClipTransitionTransform(
                scale = 1f + 0.08f * eased,
                translationYFraction = -0.32f * eased * dir,
                scrimAlpha = (eased * 0.14f).coerceIn(0f, 0.20f),
                blurIntensity = (eased * 0.90f).coerceIn(0f, 1f),
                blurAngleDegrees = 90f,
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.SLIDE_DOWN -> ClipTransitionTransform(
                scale = 1f + 0.08f * eased,
                translationYFraction = 0.32f * eased * dir,
                scrimAlpha = (eased * 0.14f).coerceIn(0f, 0.20f),
                blurIntensity = (eased * 0.90f).coerceIn(0f, 1f),
                blurAngleDegrees = 90f,
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.SPIN_CW -> ClipTransitionTransform(
                scale = 1f + 0.20f * eased,
                rotationDegrees = 28f * eased * dir,
                scrimAlpha = (eased * 0.15f).coerceIn(0f, 0.22f),
                radialBlur = (eased * 0.78f).coerceIn(0f, 1f),
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.SPIN_CCW -> ClipTransitionTransform(
                scale = 1f + 0.20f * eased,
                rotationDegrees = -28f * eased * dir,
                scrimAlpha = (eased * 0.15f).coerceIn(0f, 0.22f),
                radialBlur = (eased * 0.78f).coerceIn(0f, 1f),
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.FLASH_ZOOM -> ClipTransitionTransform(
                scale = 1f + 0.32f * eased,
                scrimAlpha = (eased * 0.42f).coerceIn(0f, 0.50f),
                scrimIsWhite = true,
                radialBlur = (eased * 0.72f).coerceIn(0f, 1f),
                lumaBurn = (eased * 0.65f).coerceIn(0f, 1f),
            )
            ClipTransition.DREAM_BLUR -> ClipTransitionTransform(
                scale = 1f + 0.05f * eased,
                scrimAlpha = (eased * 0.18f).coerceIn(0f, 0.25f),
                blurIntensity = (eased * 0.55f).coerceIn(0f, 1f),
                blurAngleDegrees = 45f,
                radialBlur = (eased * 0.92f).coerceIn(0f, 1f),
                mirrorEdges = eased > 0.001f,
            )
            ClipTransition.GLITCH_WHIP -> ClipTransitionTransform(
                scale = 1f + 0.14f * eased,
                translationXFraction = 0.24f * eased * dir,
                translationYFraction = -0.14f * eased * dir,
                rotationDegrees = 8f * eased * dir,
                scrimAlpha = (eased * 0.16f).coerceIn(0f, 0.25f),
                scrimIsWhite = true,
                blurIntensity = eased.coerceIn(0f, 1f),
                blurAngleDegrees = 32f,
                lumaBurn = (eased * 0.48f).coerceIn(0f, 1f),
                mirrorEdges = eased > 0.001f,
            )
            // Morph Cut is rendered by MorphCutGlEffect (optical-flow pixel warp), never via color-grade scrim/zoom.
            ClipTransition.MORPH_CUT -> ClipTransitionTransform.IDENTITY
            ClipTransition.LUMA_BURN -> ClipTransitionTransform(
                scrimAlpha = (eased * eased * 0.22f).coerceIn(0f, 0.25f),
                scrimIsWhite = true,
                lumaBurn = eased,
            )
            ClipTransition.SWIRL_TWIST -> ClipTransitionTransform(
                scale = 1f + 0.14f * eased,
                scrimAlpha = (eased * eased * 0.22f).coerceIn(0f, 0.25f),
                radialBlur = (eased * 0.35f).coerceIn(0f, 1f),
                mirrorEdges = eased > 0.001f,
                swirlStrength = (eased * dir).coerceIn(-1f, 1f),
            )
            ClipTransition.RIPPLE_WAVE -> ClipTransitionTransform(
                scale = 1f + 0.06f * eased,
                scrimAlpha = (eased * eased * 0.20f).coerceIn(0f, 0.25f),
                mirrorEdges = eased > 0.001f,
                rippleStrength = eased.coerceIn(0f, 1f),
            )
            ClipTransition.PIXEL_MOSAIC -> ClipTransitionTransform(
                scrimAlpha = (eased * eased * 0.24f).coerceIn(0f, 0.28f),
                pixelateStrength = eased.coerceIn(0f, 1f),
            )
            ClipTransition.PRISM_SPLIT -> ClipTransitionTransform(
                scale = 1f + 0.18f * eased,
                scrimAlpha = (eased * eased * 0.20f).coerceIn(0f, 0.25f),
                scrimIsWhite = true,
                mirrorEdges = eased > 0.001f,
                prismSplit = eased.coerceIn(0f, 1f),
            )
            ClipTransition.RADIAL_WIPE -> ClipTransitionTransform(
                glTransitionMode = ClipTransitionTransform.GL_MODE_RADIAL_WIPE,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
            ClipTransition.CIRCLE_IRIS -> ClipTransitionTransform(
                glTransitionMode = ClipTransitionTransform.GL_MODE_CIRCLE_IRIS,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
            ClipTransition.DIAMOND_GRID -> ClipTransitionTransform(
                glTransitionMode = ClipTransitionTransform.GL_MODE_DIAMOND_GRID,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
            ClipTransition.DOORWAY_SPLIT -> ClipTransitionTransform(
                glTransitionMode = ClipTransitionTransform.GL_MODE_DOORWAY_SPLIT,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
            ClipTransition.BARREL_WARP -> ClipTransitionTransform(
                scale = 1f + 0.08f * eased,
                scrimAlpha = (eased * eased * 0.28f).coerceIn(0f, 0.32f),
                radialBlur = (eased * 0.35f).coerceIn(0f, 1f),
                mirrorEdges = eased > 0.001f,
                glTransitionMode = ClipTransitionTransform.GL_MODE_BARREL_WARP,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
            ClipTransition.GLITCH_SLICES -> ClipTransitionTransform(
                scrimAlpha = (eased * eased * 0.24f).coerceIn(0f, 0.28f),
                mirrorEdges = eased > 0.001f,
                glTransitionMode = ClipTransitionTransform.GL_MODE_GLITCH_SLICES,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
            ClipTransition.KALEIDO_SPIN -> ClipTransitionTransform(
                scale = 1f + 0.12f * eased,
                scrimAlpha = (eased * eased * 0.24f).coerceIn(0f, 0.28f),
                mirrorEdges = eased > 0.001f,
                glTransitionMode = ClipTransitionTransform.GL_MODE_KALEIDO_SPIN,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
            ClipTransition.HEX_DISSOLVE -> ClipTransitionTransform(
                glTransitionMode = ClipTransitionTransform.GL_MODE_HEX_DISSOLVE,
                glTransitionProgress = eased.coerceIn(0f, 1f),
            )
        }
    }

    companion object {
        const val MIN_BRIGHTNESS: Float = -0.5f
        const val MAX_BRIGHTNESS: Float = 0.5f
        const val MIN_CONTRAST: Float = -0.5f
        const val MAX_CONTRAST: Float = 0.5f
        const val MIN_SATURATION: Float = -100f
        const val MAX_SATURATION: Float = 100f
        const val MIN_WARMTH: Float = -0.5f
        const val MAX_WARMTH: Float = 0.5f
        const val MIN_TINT: Float = -0.5f
        const val MAX_TINT: Float = 0.5f
        const val MIN_TONE: Float = -1f
        const val MAX_TONE: Float = 1f

        const val MIN_FADE_MS: Long = 100L
        const val DEFAULT_FADE_MS: Long = 600L
        const val MAX_FADE_MS: Long = 3_000L

        const val MIN_MORPH_CUT_MS: Long = 80L
        const val DEFAULT_MORPH_CUT_MS: Long = 180L
        const val MAX_MORPH_CUT_MS: Long = 350L
        const val MORPH_AUDIO_SEAM_MS: Long = 45L

        private fun clampFloat(value: Float, min: Float, max: Float, fallback: Float = 0f): Float =
            if (value.isNaN() || value.isInfinite()) fallback else value.coerceIn(min, max)
    }
}

/**
 * Natron/OpenFX-Misc-inspired 4-Point CornerPin perspective warp configuration.
 * Coordinates are normalized top-down screen space: (0,0) = top-left, (1,1) = bottom-right.
 */
@Serializable
data class CornerPinConfig(
    val enabled: Boolean = false,
    val topLeftX: Float = 0f,
    val topLeftY: Float = 0f,
    val topRightX: Float = 1f,
    val topRightY: Float = 0f,
    val bottomLeftX: Float = 0f,
    val bottomLeftY: Float = 1f,
    val bottomRightX: Float = 1f,
    val bottomRightY: Float = 1f,
    val edgeFeather: Float = DEFAULT_FEATHER,
) {
    val isIdentity: Boolean
        get() = !enabled || (
            kotlin.math.abs(topLeftX) <= 0.001f &&
                kotlin.math.abs(topLeftY) <= 0.001f &&
                kotlin.math.abs(topRightX - 1f) <= 0.001f &&
                kotlin.math.abs(topRightY) <= 0.001f &&
                kotlin.math.abs(bottomLeftX) <= 0.001f &&
                kotlin.math.abs(bottomLeftY - 1f) <= 0.001f &&
                kotlin.math.abs(bottomRightX - 1f) <= 0.001f &&
                kotlin.math.abs(bottomRightY - 1f) <= 0.001f
            )

    fun sanitized(): CornerPinConfig = CornerPinConfig(
        enabled = enabled,
        topLeftX = safeCoord(topLeftX, 0f),
        topLeftY = safeCoord(topLeftY, 0f),
        topRightX = safeCoord(topRightX, 1f),
        topRightY = safeCoord(topRightY, 0f),
        bottomLeftX = safeCoord(bottomLeftX, 0f),
        bottomLeftY = safeCoord(bottomLeftY, 1f),
        bottomRightX = safeCoord(bottomRightX, 1f),
        bottomRightY = safeCoord(bottomRightY, 1f),
        edgeFeather = if (edgeFeather.isFinite()) edgeFeather.coerceIn(0f, MAX_FEATHER) else DEFAULT_FEATHER,
    )

    companion object {
        const val MIN_COORD: Float = -0.5f
        const val MAX_COORD: Float = 1.5f
        const val DEFAULT_FEATHER: Float = 0.008f
        const val MAX_FEATHER: Float = 0.08f

        val IDENTITY = CornerPinConfig(enabled = false)
        val BILLBOARD_LEFT = CornerPinConfig(
            enabled = true,
            topLeftX = 0.14f, topLeftY = 0.14f,
            topRightX = 0.92f, topRightY = 0.04f,
            bottomLeftX = 0.14f, bottomLeftY = 0.86f,
            bottomRightX = 0.92f, bottomRightY = 0.96f,
        )
        val BILLBOARD_RIGHT = CornerPinConfig(
            enabled = true,
            topLeftX = 0.08f, topLeftY = 0.04f,
            topRightX = 0.86f, topRightY = 0.14f,
            bottomLeftX = 0.08f, bottomLeftY = 0.96f,
            bottomRightX = 0.86f, bottomRightY = 0.86f,
        )
        val TILT_UP = CornerPinConfig(
            enabled = true,
            topLeftX = 0.16f, topLeftY = 0.12f,
            topRightX = 0.84f, topRightY = 0.12f,
            bottomLeftX = 0.03f, bottomLeftY = 0.94f,
            bottomRightX = 0.97f, bottomRightY = 0.94f,
        )
        val TILT_DOWN = CornerPinConfig(
            enabled = true,
            topLeftX = 0.03f, topLeftY = 0.06f,
            topRightX = 0.97f, topRightY = 0.06f,
            bottomLeftX = 0.16f, bottomLeftY = 0.88f,
            bottomRightX = 0.84f, bottomRightY = 0.88f,
        )
        val SCREEN_MOCKUP = CornerPinConfig(
            enabled = true,
            topLeftX = 0.18f, topLeftY = 0.16f,
            topRightX = 0.85f, topRightY = 0.10f,
            bottomLeftX = 0.12f, bottomLeftY = 0.84f,
            bottomRightX = 0.88f, bottomRightY = 0.90f,
        )

        private fun safeCoord(v: Float, fallback: Float): Float =
            if (v.isFinite()) v.coerceIn(MIN_COORD, MAX_COORD) else fallback
    }
}

/**
 * Offline neural salient-subject background removal (U-2-Netp ONNX + GLES 2.0 alpha matte)
 * shared 1:1 between preview and export. All fields have schema-v1 safe defaults.
 */
/**
 * Normalized tap seed point for Tap-to-Select Roto object masking.
 * `x` in `[0..1]` left-to-right, `y` in `[0..1]` top-to-bottom.
 */
@Serializable
data class RotoSeedPoint(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val foreground: Boolean = true,
) {
    fun sanitized(): RotoSeedPoint = RotoSeedPoint(
        x = if (x.isFinite()) x.coerceIn(0f, 1f) else 0.5f,
        y = if (y.isFinite()) y.coerceIn(0f, 1f) else 0.5f,
        foreground = foreground,
    )
}

@Serializable
data class AutoCutoutConfig(
    val enabled: Boolean = false,
    val edgeFeather: Float = DEFAULT_EDGE_FEATHER,
    val edgeChoke: Float = 0f,
    val inverted: Boolean = false,
    val frozenMatteUri: String? = null,
    val frozenMatteRevision: Long = 0L,
    val rotoSeeds: List<RotoSeedPoint> = emptyList(),
) {
    val hasFrozenMatte: Boolean
        get() = !frozenMatteUri.isNullOrBlank()

    val isIdentity: Boolean
        get() = !enabled && frozenMatteUri.isNullOrBlank() && rotoSeeds.isEmpty()

    fun sanitized(): AutoCutoutConfig = AutoCutoutConfig(
        enabled = enabled,
        edgeFeather = cleanFinite(edgeFeather, DEFAULT_EDGE_FEATHER).coerceIn(0f, MAX_EDGE_FEATHER),
        edgeChoke = cleanFinite(edgeChoke, 0f).coerceIn(MIN_EDGE_CHOKE, MAX_EDGE_CHOKE),
        inverted = inverted,
        frozenMatteUri = frozenMatteUri?.trim()?.takeIf { it.isNotEmpty() && !it.contains("..") && !it.startsWith("/") && !it.contains('\\') },
        frozenMatteRevision = frozenMatteRevision.coerceAtLeast(0L),
        rotoSeeds = rotoSeeds.take(MAX_ROTO_SEEDS).map { it.sanitized() },
    )

    companion object {
        const val DEFAULT_EDGE_FEATHER: Float = 0.08f
        const val MAX_EDGE_FEATHER: Float = 0.45f
        const val MIN_EDGE_CHOKE: Float = -0.35f
        const val MAX_EDGE_CHOKE: Float = 0.35f
        const val MAX_ROTO_SEEDS: Int = 32

        val DISABLED = AutoCutoutConfig(enabled = false)

        private fun cleanFinite(value: Float, fallback: Float): Float =
            if (value.isNaN() || value.isInfinite()) fallback else value
    }
}

/**
 * Offline neural monocular Depth Blur (bokeh DoF) & 2.5D Parallax configuration powered by
 * Depth Anything V2 Small ONNX + GLES 2.0, shared 1:1 between preview and export.
 * All fields have schema-v1 safe defaults.
 */
@Serializable
data class DepthBlurConfig(
    val enabled: Boolean = false,
    val blurStrength: Float = DEFAULT_BLUR_STRENGTH,
    val focalDepth: Float = DEFAULT_FOCAL_DEPTH,
    val focusRange: Float = DEFAULT_FOCUS_RANGE,
    val parallaxStrength: Float = 0f,
    val parallaxSpeed: Float = DEFAULT_PARALLAX_SPEED,
    val invertFocus: Boolean = false,
) {
    val isIdentity: Boolean
        get() = !enabled || (blurStrength <= 0.001f && parallaxStrength <= 0.001f)

    fun sanitized(): DepthBlurConfig = DepthBlurConfig(
        enabled = enabled,
        blurStrength = cleanFinite(blurStrength, DEFAULT_BLUR_STRENGTH).coerceIn(0f, 1f),
        focalDepth = cleanFinite(focalDepth, DEFAULT_FOCAL_DEPTH).coerceIn(0f, 1f),
        focusRange = cleanFinite(focusRange, DEFAULT_FOCUS_RANGE).coerceIn(MIN_FOCUS_RANGE, MAX_FOCUS_RANGE),
        parallaxStrength = cleanFinite(parallaxStrength, 0f).coerceIn(0f, 1f),
        parallaxSpeed = cleanFinite(parallaxSpeed, DEFAULT_PARALLAX_SPEED).coerceIn(MIN_PARALLAX_SPEED, MAX_PARALLAX_SPEED),
        invertFocus = invertFocus,
    )

    companion object {
        const val DEFAULT_BLUR_STRENGTH: Float = 0.55f
        const val DEFAULT_FOCAL_DEPTH: Float = 0.72f
        const val DEFAULT_FOCUS_RANGE: Float = 0.18f
        const val MIN_FOCUS_RANGE: Float = 0.05f
        const val MAX_FOCUS_RANGE: Float = 0.60f
        const val DEFAULT_PARALLAX_SPEED: Float = 0.65f
        const val MIN_PARALLAX_SPEED: Float = 0.10f
        const val MAX_PARALLAX_SPEED: Float = 2.00f

        val DISABLED = DepthBlurConfig(enabled = false)

        val PORTRAIT = DepthBlurConfig(
            enabled = true,
            blurStrength = 0.65f,
            focalDepth = 0.75f,
            focusRange = 0.18f,
            parallaxStrength = 0f,
            parallaxSpeed = DEFAULT_PARALLAX_SPEED,
            invertFocus = false,
        )

        val MACRO = DepthBlurConfig(
            enabled = true,
            blurStrength = 0.85f,
            focalDepth = 0.88f,
            focusRange = 0.10f,
            parallaxStrength = 0f,
            parallaxSpeed = DEFAULT_PARALLAX_SPEED,
            invertFocus = false,
        )

        val PARALLAX_2_5D = DepthBlurConfig(
            enabled = true,
            blurStrength = 0.35f,
            focalDepth = 0.72f,
            focusRange = 0.20f,
            parallaxStrength = 0.55f,
            parallaxSpeed = 0.60f,
            invertFocus = false,
        )

        val DREAMY_PARALLAX = DepthBlurConfig(
            enabled = true,
            blurStrength = 0.70f,
            focalDepth = 0.70f,
            focusRange = 0.16f,
            parallaxStrength = 0.75f,
            parallaxSpeed = 0.45f,
            invertFocus = false,
        )

        private fun cleanFinite(value: Float, fallback: Float): Float =
            if (value.isNaN() || value.isInfinite()) fallback else value
    }
}

/**
 * Single-pass GLES 2.0 Layer Styles (Stroke, Outer Glow, Drop Shadow, and Bevel/Emboss)
 * operating on the clip's premultiplied alpha silhouette (including U-2-Netp AutoCutout,
 * ShapeMask, and TrackMatte alpha). All fields have schema-v1 safe defaults.
 */
@Serializable
data class LayerStyleConfig(
    val enabled: Boolean = false,
    val strokeWidthPx: Float = 0f,
    val strokeOpacity: Float = 1f,
    val strokeFeather: Float = DEFAULT_STROKE_FEATHER,
    val strokeColorArgb: Int = DEFAULT_STROKE_COLOR_ARGB,
    val outerGlowRadiusPx: Float = 0f,
    val outerGlowIntensity: Float = 0f,
    val outerGlowColorArgb: Int = DEFAULT_OUTER_GLOW_COLOR_ARGB,
    val shadowDistancePx: Float = 0f,
    val shadowAngleDeg: Float = DEFAULT_SHADOW_ANGLE_DEG,
    val shadowBlurPx: Float = DEFAULT_SHADOW_BLUR_PX,
    val shadowOpacity: Float = 0f,
    val shadowColorArgb: Int = DEFAULT_SHADOW_COLOR_ARGB,
    val bevelSizePx: Float = 0f,
    val bevelAngleDeg: Float = DEFAULT_BEVEL_ANGLE_DEG,
    val bevelStrength: Float = 0f,
    val bevelHighlightColorArgb: Int = DEFAULT_BEVEL_HIGHLIGHT_ARGB,
    val bevelShadowColorArgb: Int = DEFAULT_BEVEL_SHADOW_ARGB,
) {
    val hasStroke: Boolean
        get() = strokeWidthPx > 0.01f && strokeOpacity > 0.001f

    val hasOuterGlow: Boolean
        get() = outerGlowRadiusPx > 0.01f && outerGlowIntensity > 0.001f

    val hasDropShadow: Boolean
        get() = shadowOpacity > 0.001f && (shadowDistancePx > 0.01f || shadowBlurPx > 0.01f)

    val hasBevel: Boolean
        get() = bevelSizePx > 0.01f && bevelStrength > 0.001f

    val isIdentity: Boolean
        get() = !enabled || (!hasStroke && !hasOuterGlow && !hasDropShadow && !hasBevel)

    fun sanitized(): LayerStyleConfig = LayerStyleConfig(
        enabled = enabled,
        strokeWidthPx = cleanFinite(strokeWidthPx, 0f).coerceIn(0f, MAX_STROKE_WIDTH_PX),
        strokeOpacity = cleanFinite(strokeOpacity, 1f).coerceIn(0f, 1f),
        strokeFeather = cleanFinite(strokeFeather, DEFAULT_STROKE_FEATHER).coerceIn(MIN_STROKE_FEATHER, 1f),
        strokeColorArgb = strokeColorArgb,
        outerGlowRadiusPx = cleanFinite(outerGlowRadiusPx, 0f).coerceIn(0f, MAX_OUTER_GLOW_RADIUS_PX),
        outerGlowIntensity = cleanFinite(outerGlowIntensity, 0f).coerceIn(0f, MAX_OUTER_GLOW_INTENSITY),
        outerGlowColorArgb = outerGlowColorArgb,
        shadowDistancePx = cleanFinite(shadowDistancePx, 0f).coerceIn(0f, MAX_SHADOW_DISTANCE_PX),
        shadowAngleDeg = normalizeAngle(shadowAngleDeg, DEFAULT_SHADOW_ANGLE_DEG),
        shadowBlurPx = cleanFinite(shadowBlurPx, DEFAULT_SHADOW_BLUR_PX).coerceIn(0f, MAX_SHADOW_BLUR_PX),
        shadowOpacity = cleanFinite(shadowOpacity, 0f).coerceIn(0f, 1f),
        shadowColorArgb = shadowColorArgb,
        bevelSizePx = cleanFinite(bevelSizePx, 0f).coerceIn(0f, MAX_BEVEL_SIZE_PX),
        bevelAngleDeg = normalizeAngle(bevelAngleDeg, DEFAULT_BEVEL_ANGLE_DEG),
        bevelStrength = cleanFinite(bevelStrength, 0f).coerceIn(0f, 1f),
        bevelHighlightColorArgb = bevelHighlightColorArgb,
        bevelShadowColorArgb = bevelShadowColorArgb,
    )

    companion object {
        const val MAX_STROKE_WIDTH_PX: Float = 36f
        const val MIN_STROKE_FEATHER: Float = 0.02f
        const val DEFAULT_STROKE_FEATHER: Float = 0.15f
        const val DEFAULT_STROKE_COLOR_ARGB: Int = 0xFFFFFFFF.toInt()
        const val MAX_OUTER_GLOW_RADIUS_PX: Float = 48f
        const val MAX_OUTER_GLOW_INTENSITY: Float = 2.0f
        const val DEFAULT_OUTER_GLOW_COLOR_ARGB: Int = 0xFF38BDF8.toInt()
        const val MAX_SHADOW_DISTANCE_PX: Float = 48f
        const val DEFAULT_SHADOW_ANGLE_DEG: Float = 135f
        const val DEFAULT_SHADOW_BLUR_PX: Float = 10f
        const val MAX_SHADOW_BLUR_PX: Float = 40f
        const val DEFAULT_SHADOW_COLOR_ARGB: Int = 0xFF000000.toInt()
        const val MAX_BEVEL_SIZE_PX: Float = 24f
        const val DEFAULT_BEVEL_ANGLE_DEG: Float = 135f
        const val DEFAULT_BEVEL_HIGHLIGHT_ARGB: Int = 0xFFFFFFFF.toInt()
        const val DEFAULT_BEVEL_SHADOW_ARGB: Int = 0xFF000000.toInt()

        val DISABLED = LayerStyleConfig(enabled = false)

        val STICKER_WHITE = LayerStyleConfig(
            enabled = true,
            strokeWidthPx = 10f,
            strokeOpacity = 1f,
            strokeFeather = 0.12f,
            strokeColorArgb = DEFAULT_STROKE_COLOR_ARGB,
            shadowDistancePx = 12f,
            shadowAngleDeg = 135f,
            shadowBlurPx = 14f,
            shadowOpacity = 0.55f,
            shadowColorArgb = DEFAULT_SHADOW_COLOR_ARGB,
        )

        val NEON_HALO = LayerStyleConfig(
            enabled = true,
            strokeWidthPx = 4f,
            strokeOpacity = 0.95f,
            strokeFeather = 0.18f,
            strokeColorArgb = 0xFFE0F2FE.toInt(),
            outerGlowRadiusPx = 22f,
            outerGlowIntensity = 1.25f,
            outerGlowColorArgb = DEFAULT_OUTER_GLOW_COLOR_ARGB,
        )

        val DROP_CARD = LayerStyleConfig(
            enabled = true,
            shadowDistancePx = 18f,
            shadowAngleDeg = 120f,
            shadowBlurPx = 20f,
            shadowOpacity = 0.70f,
            shadowColorArgb = DEFAULT_SHADOW_COLOR_ARGB,
        )

        val EMBOSS_3D = LayerStyleConfig(
            enabled = true,
            bevelSizePx = 8f,
            bevelAngleDeg = 135f,
            bevelStrength = 0.72f,
            bevelHighlightColorArgb = DEFAULT_BEVEL_HIGHLIGHT_ARGB,
            bevelShadowColorArgb = DEFAULT_BEVEL_SHADOW_ARGB,
            shadowDistancePx = 10f,
            shadowAngleDeg = 135f,
            shadowBlurPx = 12f,
            shadowOpacity = 0.45f,
            shadowColorArgb = DEFAULT_SHADOW_COLOR_ARGB,
        )

        private fun cleanFinite(value: Float, fallback: Float): Float =
            if (value.isNaN() || value.isInfinite()) fallback else value

        private fun normalizeAngle(value: Float, fallback: Float): Float {
            if (!value.isFinite()) return fallback
            return ((value % 360f) + 360f) % 360f
        }
    }
}

/**
 * Track Matte compositing modes shared 1:1 between live preview and Media3 export.
 */
@Serializable
enum class TrackMatteMode {
    NONE,
    ALPHA,
    ALPHA_INVERTED,
    LUMA,
    LUMA_INVERTED,
}

/**
 * Single-pass GLES 2.0 Track Matte configuration (Alpha Matte, Alpha Inverted, Luma Matte,
 * Luma Inverted) with smoothstep feathering, choke, and contrast shaping.
 * All fields have schema-v1 safe defaults.
 */
@Serializable
data class TrackMatteConfig(
    val mode: TrackMatteMode = TrackMatteMode.NONE,
    val threshold: Float = DEFAULT_THRESHOLD,
    val feather: Float = DEFAULT_FEATHER,
    val choke: Float = 0f,
    val contrast: Float = DEFAULT_CONTRAST,
) {
    val isIdentity: Boolean
        get() = mode == TrackMatteMode.NONE

    fun sanitized(): TrackMatteConfig = TrackMatteConfig(
        mode = mode,
        threshold = cleanFinite(threshold, DEFAULT_THRESHOLD).coerceIn(0f, 1f),
        feather = cleanFinite(feather, DEFAULT_FEATHER).coerceIn(MIN_FEATHER, MAX_FEATHER),
        choke = cleanFinite(choke, 0f).coerceIn(MIN_CHOKE, MAX_CHOKE),
        contrast = cleanFinite(contrast, DEFAULT_CONTRAST).coerceIn(MIN_CONTRAST, MAX_CONTRAST),
    )

    companion object {
        const val DEFAULT_THRESHOLD: Float = 0.50f
        const val DEFAULT_FEATHER: Float = 0.12f
        const val MIN_FEATHER: Float = 0.005f
        const val MAX_FEATHER: Float = 0.50f
        const val MIN_CHOKE: Float = -0.35f
        const val MAX_CHOKE: Float = 0.35f
        const val DEFAULT_CONTRAST: Float = 1.0f
        const val MIN_CONTRAST: Float = 0.25f
        const val MAX_CONTRAST: Float = 3.0f

        val DISABLED = TrackMatteConfig(mode = TrackMatteMode.NONE)

        private fun cleanFinite(value: Float, fallback: Float): Float =
            if (value.isNaN() || value.isInfinite()) fallback else value
    }
}
