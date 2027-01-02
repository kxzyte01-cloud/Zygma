package com.projectmediapro.app.playback.effects

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.projectmediapro.core.model.LayerStyleConfig
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-JVM helper for [LayerStyleGlEffect] direction vectors, color unpacking, and Porter-Duff
 * premultiplied compositing verification.
 */
object LayerStyleMath {

    fun argbToRgbFloatArray(argb: Int): FloatArray = FloatArray(3).also { fillRgb(argb, it) }

    fun fillRgb(argb: Int, out: FloatArray) {
        out[0] = ((argb ushr 16) and 0xFF) / 255f
        out[1] = ((argb ushr 8) and 0xFF) / 255f
        out[2] = (argb and 0xFF) / 255f
    }

    /**
     * Converts compass/screen degrees (0 = right, 90 = down, 135 = down-left) into GL UV offset
     * pixels (`+Y` in GL texture space is upward, so screen-down maps to `-Y`).
     */
    fun shadowOffsetPx(distancePx: Float, angleDeg: Float): FloatArray =
        FloatArray(2).also { fillShadowOffsetPx(distancePx, angleDeg, it) }

    fun fillShadowOffsetPx(distancePx: Float, angleDeg: Float, out: FloatArray) {
        val safeDist = if (distancePx.isFinite()) distancePx.coerceIn(0f, LayerStyleConfig.MAX_SHADOW_DISTANCE_PX) else 0f
        val safeAngle = if (angleDeg.isFinite()) angleDeg else LayerStyleConfig.DEFAULT_SHADOW_ANGLE_DEG
        val rad = Math.toRadians(safeAngle.toDouble())
        out[0] = (cos(rad) * safeDist).toFloat()
        out[1] = (-sin(rad) * safeDist).toFloat()
    }

    /**
     * Converts light angle degrees into unit light direction `(lx, ly)` in GL texture space.
     */
    fun bevelLightDir(angleDeg: Float): FloatArray =
        FloatArray(2).also { fillBevelLightDir(angleDeg, it) }

    fun fillBevelLightDir(angleDeg: Float, out: FloatArray) {
        val safeAngle = if (angleDeg.isFinite()) angleDeg else LayerStyleConfig.DEFAULT_BEVEL_ANGLE_DEG
        val rad = Math.toRadians(safeAngle.toDouble())
        out[0] = cos(rad).toFloat()
        out[1] = (-sin(rad)).toFloat()
    }

    /**
     * Premultiplied Porter-Duff `source-over` (`top` over `bot`), matching `over()` in GLSL.
     */
    fun premulOver(top: FloatArray, bot: FloatArray): FloatArray {
        val invTopA = (1f - top[3].coerceIn(0f, 1f)).coerceIn(0f, 1f)
        return floatArrayOf(
            (top[0] + bot[0] * invTopA).coerceIn(0f, 1f),
            (top[1] + bot[1] * invTopA).coerceIn(0f, 1f),
            (top[2] + bot[2] * invTopA).coerceIn(0f, 1f),
            (top[3] + bot[3] * invTopA).coerceIn(0f, 1f),
        )
    }
}

/**
 * Runtime GLES 2.0 parameters for [LayerStyleGlEffect].
 */
data class LayerStyleParams(
    val enabled: Boolean = false,
    val strokeWidthPx: Float = 0f,
    val strokeOpacity: Float = 1f,
    val strokeFeather: Float = LayerStyleConfig.DEFAULT_STROKE_FEATHER,
    val strokeColorArgb: Int = LayerStyleConfig.DEFAULT_STROKE_COLOR_ARGB,
    val outerGlowRadiusPx: Float = 0f,
    val outerGlowIntensity: Float = 0f,
    val outerGlowColorArgb: Int = LayerStyleConfig.DEFAULT_OUTER_GLOW_COLOR_ARGB,
    val shadowDistancePx: Float = 0f,
    val shadowAngleDeg: Float = LayerStyleConfig.DEFAULT_SHADOW_ANGLE_DEG,
    val shadowBlurPx: Float = LayerStyleConfig.DEFAULT_SHADOW_BLUR_PX,
    val shadowOpacity: Float = 0f,
    val shadowColorArgb: Int = LayerStyleConfig.DEFAULT_SHADOW_COLOR_ARGB,
    val bevelSizePx: Float = 0f,
    val bevelAngleDeg: Float = LayerStyleConfig.DEFAULT_BEVEL_ANGLE_DEG,
    val bevelStrength: Float = 0f,
    val bevelHighlightColorArgb: Int = LayerStyleConfig.DEFAULT_BEVEL_HIGHLIGHT_ARGB,
    val bevelShadowColorArgb: Int = LayerStyleConfig.DEFAULT_BEVEL_SHADOW_ARGB,
) {
    val isActive: Boolean
        get() = enabled && (
            (strokeWidthPx > 0.01f && strokeOpacity > 0.001f) ||
                (outerGlowRadiusPx > 0.01f && outerGlowIntensity > 0.001f) ||
                (shadowOpacity > 0.001f && (shadowDistancePx > 0.01f || shadowBlurPx > 0.01f)) ||
                (bevelSizePx > 0.01f && bevelStrength > 0.001f)
            )

    fun sanitized(): LayerStyleParams {
        val cfg = LayerStyleConfig(
            enabled = enabled,
            strokeWidthPx = strokeWidthPx,
            strokeOpacity = strokeOpacity,
            strokeFeather = strokeFeather,
            strokeColorArgb = strokeColorArgb,
            outerGlowRadiusPx = outerGlowRadiusPx,
            outerGlowIntensity = outerGlowIntensity,
            outerGlowColorArgb = outerGlowColorArgb,
            shadowDistancePx = shadowDistancePx,
            shadowAngleDeg = shadowAngleDeg,
            shadowBlurPx = shadowBlurPx,
            shadowOpacity = shadowOpacity,
            shadowColorArgb = shadowColorArgb,
            bevelSizePx = bevelSizePx,
            bevelAngleDeg = bevelAngleDeg,
            bevelStrength = bevelStrength,
            bevelHighlightColorArgb = bevelHighlightColorArgb,
            bevelShadowColorArgb = bevelShadowColorArgb,
        ).sanitized()
        return LayerStyleParams(
            enabled = cfg.enabled,
            strokeWidthPx = cfg.strokeWidthPx,
            strokeOpacity = cfg.strokeOpacity,
            strokeFeather = cfg.strokeFeather,
            strokeColorArgb = cfg.strokeColorArgb,
            outerGlowRadiusPx = cfg.outerGlowRadiusPx,
            outerGlowIntensity = cfg.outerGlowIntensity,
            outerGlowColorArgb = cfg.outerGlowColorArgb,
            shadowDistancePx = cfg.shadowDistancePx,
            shadowAngleDeg = cfg.shadowAngleDeg,
            shadowBlurPx = cfg.shadowBlurPx,
            shadowOpacity = cfg.shadowOpacity,
            shadowColorArgb = cfg.shadowColorArgb,
            bevelSizePx = cfg.bevelSizePx,
            bevelAngleDeg = cfg.bevelAngleDeg,
            bevelStrength = cfg.bevelStrength,
            bevelHighlightColorArgb = cfg.bevelHighlightColorArgb,
            bevelShadowColorArgb = cfg.bevelShadowColorArgb,
        )
    }

    companion object {
        val DISABLED = LayerStyleParams(enabled = false)

        fun fromConfig(config: LayerStyleConfig?): LayerStyleParams {
            if (config == null) return DISABLED
            val safe = config.sanitized()
            if (safe.isIdentity) return DISABLED
            return LayerStyleParams(
                enabled = true,
                strokeWidthPx = safe.strokeWidthPx,
                strokeOpacity = safe.strokeOpacity,
                strokeFeather = safe.strokeFeather,
                strokeColorArgb = safe.strokeColorArgb,
                outerGlowRadiusPx = safe.outerGlowRadiusPx,
                outerGlowIntensity = safe.outerGlowIntensity,
                outerGlowColorArgb = safe.outerGlowColorArgb,
                shadowDistancePx = safe.shadowDistancePx,
                shadowAngleDeg = safe.shadowAngleDeg,
                shadowBlurPx = safe.shadowBlurPx,
                shadowOpacity = safe.shadowOpacity,
                shadowColorArgb = safe.shadowColorArgb,
                bevelSizePx = safe.bevelSizePx,
                bevelAngleDeg = safe.bevelAngleDeg,
                bevelStrength = safe.bevelStrength,
                bevelHighlightColorArgb = safe.bevelHighlightColorArgb,
                bevelShadowColorArgb = safe.bevelShadowColorArgb,
            ).sanitized()
        }
    }
}

/**
 * Single-pass real-time GLES 2.0 Layer Styles effect (Stroke, Outer Glow, Drop Shadow, and
 * Bevel/Emboss) shared 1:1 between live preview and Media3 hardware export.
 *
 * Reads the premultiplied alpha silhouette produced by upstream [AutoCutoutGlEffect] (U-2-Netp),
 * [ShapeMaskGlEffect], or [TrackMatteGlEffect], applies smoothstep feathering, and outputs valid
 * premultiplied alpha (`vec4(rgb, a)`) for [CanvasBackgroundGlEffect] and hardware `MediaCodec`.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class LayerStyleGlEffect(
    private val paramsProvider: ((Long) -> LayerStyleParams)? = null,
) : GlEffect {

    @Volatile
    private var params: LayerStyleParams = LayerStyleParams.DISABLED

    fun update(params: LayerStyleParams) {
        this.params = params.sanitized()
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        Program(useHdr)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false

    private inner class Program(useHdr: Boolean) :
        BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

        private val texelSize = FloatArray(2) { 1f / 1080f }
        private val strokeRgb = FloatArray(3)
        private val glowRgb = FloatArray(3)
        private val shadowRgb = FloatArray(3)
        private val bevelHiRgb = FloatArray(3)
        private val bevelLoRgb = FloatArray(3)
        private val shadowOffset = FloatArray(2)
        private val bevelLightDir = FloatArray(2)

        private val glProgram: GlProgram = GlProgram(
            LiveColorGradeGlEffect.VERTEX_SHADER,
            FRAGMENT_SHADER,
        ).apply {
            setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
            setBufferAttribute(
                "aTexCoords",
                LiveColorGradeGlEffect.TEXTURE_COORDS,
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        }

        override fun configure(inputWidth: Int, inputHeight: Int): Size {
            val w = inputWidth.coerceAtLeast(1)
            val h = inputHeight.coerceAtLeast(1)
            texelSize[0] = 1f / w.toFloat()
            texelSize[1] = 1f / h.toFloat()
            return Size(w, h)
        }

        override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
            try {
                val p = paramsProvider?.invoke(presentationTimeUs) ?: params
                glProgram.use()
                glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
                glProgram.setFloatsUniform("uTexelSize", texelSize)
                glProgram.setFloatUniform("uEnabled", if (p.isActive) 1f else 0f)
                glProgram.setFloatUniform("uStrokeWidth", p.strokeWidthPx)
                glProgram.setFloatUniform("uStrokeOpacity", p.strokeOpacity)
                glProgram.setFloatUniform("uStrokeFeather", p.strokeFeather)
                LayerStyleMath.fillRgb(p.strokeColorArgb, strokeRgb)
                LayerStyleMath.fillRgb(p.outerGlowColorArgb, glowRgb)
                LayerStyleMath.fillRgb(p.shadowColorArgb, shadowRgb)
                LayerStyleMath.fillRgb(p.bevelHighlightColorArgb, bevelHiRgb)
                LayerStyleMath.fillRgb(p.bevelShadowColorArgb, bevelLoRgb)
                LayerStyleMath.fillShadowOffsetPx(p.shadowDistancePx, p.shadowAngleDeg, shadowOffset)
                LayerStyleMath.fillBevelLightDir(p.bevelAngleDeg, bevelLightDir)
                glProgram.setFloatsUniform("uStrokeColor", strokeRgb)
                glProgram.setFloatUniform("uGlowRadius", p.outerGlowRadiusPx)
                glProgram.setFloatUniform("uGlowIntensity", p.outerGlowIntensity)
                glProgram.setFloatsUniform("uGlowColor", glowRgb)
                glProgram.setFloatsUniform("uShadowOffset", shadowOffset)
                glProgram.setFloatUniform("uShadowBlur", p.shadowBlurPx)
                glProgram.setFloatUniform("uShadowOpacity", p.shadowOpacity)
                glProgram.setFloatsUniform("uShadowColor", shadowRgb)
                glProgram.setFloatUniform("uBevelSize", p.bevelSizePx)
                glProgram.setFloatsUniform("uBevelLightDir", bevelLightDir)
                glProgram.setFloatUniform("uBevelStrength", p.bevelStrength)
                glProgram.setFloatsUniform("uBevelHighlightColor", bevelHiRgb)
                glProgram.setFloatsUniform("uBevelShadowColor", bevelLoRgb)
                glProgram.bindAttributesAndUniforms()
                GlUtil.clearFocusedBuffers()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GlUtil.checkGlError()
            } catch (e: GlUtil.GlException) {
                throw VideoFrameProcessingException(e, presentationTimeUs)
            }
        }

        override fun release() {
            glProgram.delete()
            super.release()
        }
    }

    companion object {
        const val FRAGMENT_SHADER: String =
            "#ifdef GL_FRAGMENT_PRECISION_HIGH\n" +
                "precision highp float;\n" +
                "#else\n" +
                "precision mediump float;\n" +
                "#endif\n" +
                "varying vec2 vTexCoord;\n" +
                "uniform sampler2D uTexSampler;\n" +
                "uniform vec2 uTexelSize;\n" +
                "uniform float uEnabled;\n" +
                "uniform float uStrokeWidth;\n" +
                "uniform float uStrokeOpacity;\n" +
                "uniform float uStrokeFeather;\n" +
                "uniform vec3 uStrokeColor;\n" +
                "uniform float uGlowRadius;\n" +
                "uniform float uGlowIntensity;\n" +
                "uniform vec3 uGlowColor;\n" +
                "uniform vec2 uShadowOffset;\n" +
                "uniform float uShadowBlur;\n" +
                "uniform float uShadowOpacity;\n" +
                "uniform vec3 uShadowColor;\n" +
                "uniform float uBevelSize;\n" +
                "uniform vec2 uBevelLightDir;\n" +
                "uniform float uBevelStrength;\n" +
                "uniform vec3 uBevelHighlightColor;\n" +
                "uniform vec3 uBevelShadowColor;\n" +
                "float sampleAlpha(vec2 p) {\n" +
                "  if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0) return 0.0;\n" +
                "  return clamp(texture2D(uTexSampler, p).a, 0.0, 1.0);\n" +
                "}\n" +
                "vec4 over(vec4 top, vec4 bot) {\n" +
                "  return top + bot * (1.0 - clamp(top.a, 0.0, 1.0));\n" +
                "}\n" +
                "float strokePair(vec2 uv, vec2 dir, vec2 sRad, float cur) {\n" +
                "  vec2 fullOff = dir * sRad;\n" +
                "  vec2 halfOff = fullOff * 0.5;\n" +
                "  float a = max(sampleAlpha(uv + fullOff), sampleAlpha(uv - fullOff));\n" +
                "  float b = max(sampleAlpha(uv + halfOff), sampleAlpha(uv - halfOff));\n" +
                "  return max(cur, max(a, b));\n" +
                "}\n" +
                "float shadowPair(vec2 c, vec2 dir, vec2 shRad) {\n" +
                "  vec2 fullOff = dir * shRad;\n" +
                "  vec2 halfOff = fullOff * 0.5;\n" +
                "  return (sampleAlpha(c + fullOff) + sampleAlpha(c - fullOff)) * 0.65 +\n" +
                "         (sampleAlpha(c + halfOff) + sampleAlpha(c - halfOff)) * 0.85;\n" +
                "}\n" +
                "void main() {\n" +
                "  vec2 uv = clamp(vTexCoord, 0.0, 1.0);\n" +
                "  vec4 src = texture2D(uTexSampler, uv);\n" +
                "  if (uEnabled < 0.5) {\n" +
                "    gl_FragColor = src;\n" +
                "    return;\n" +
                "  }\n" +
                "  float srcA = clamp(src.a, 0.0, 1.0);\n" +
                "  vec3 fgRgb = clamp(src.rgb, 0.0, srcA);\n" +
                "  if (uBevelSize > 0.01 && uBevelStrength > 0.001 && srcA > 0.001) {\n" +
                "    vec2 bStep = uBevelSize * uTexelSize;\n" +
                "    float gx = sampleAlpha(uv + vec2(bStep.x, 0.0)) - sampleAlpha(uv - vec2(bStep.x, 0.0));\n" +
                "    float gy = sampleAlpha(uv + vec2(0.0, bStep.y)) - sampleAlpha(uv - vec2(0.0, bStep.y));\n" +
                "    float ndl = dot(vec2(gx, gy), uBevelLightDir);\n" +
                "    float hi = smoothstep(0.02, 0.65, ndl) * uBevelStrength * srcA;\n" +
                "    float lo = smoothstep(0.02, 0.65, -ndl) * uBevelStrength * srcA;\n" +
                "    fgRgb = fgRgb + uBevelHighlightColor * hi * (1.0 - lo) - fgRgb * (lo * 0.65) + uBevelShadowColor * (lo * 0.35);\n" +
                "    fgRgb = clamp(fgRgb, 0.0, srcA);\n" +
                "  }\n" +
                "  vec4 fgLayer = vec4(fgRgb, srcA);\n" +
                "  if (srcA >= 0.999) {\n" +
                "    gl_FragColor = clamp(fgLayer, 0.0, 1.0);\n" +
                "    return;\n" +
                "  }\n" +
                "  vec4 strokeLayer = vec4(0.0);\n" +
                "  if (uStrokeWidth > 0.01 && uStrokeOpacity > 0.001) {\n" +
                "    float maxA = srcA;\n" +
                "    vec2 sRad = uStrokeWidth * uTexelSize;\n" +
                "    maxA = strokePair(uv, vec2(1.0, 0.0), sRad, maxA);\n" +
                "    maxA = strokePair(uv, vec2(0.866025, 0.5), sRad, maxA);\n" +
                "    maxA = strokePair(uv, vec2(0.5, 0.866025), sRad, maxA);\n" +
                "    maxA = strokePair(uv, vec2(0.0, 1.0), sRad, maxA);\n" +
                "    maxA = strokePair(uv, vec2(-0.5, 0.866025), sRad, maxA);\n" +
                "    maxA = strokePair(uv, vec2(-0.866025, 0.5), sRad, maxA);\n" +
                "    float f = clamp(uStrokeFeather, 0.02, 1.0);\n" +
                "    float strokeMask = smoothstep(0.5 - f * 0.45, 0.5 + f * 0.45, maxA) * clamp(uStrokeOpacity, 0.0, 1.0);\n" +
                "    strokeLayer = vec4(uStrokeColor * strokeMask, strokeMask);\n" +
                "  }\n" +
                "  vec4 glowLayer = vec4(0.0);\n" +
                "  if (uGlowRadius > 0.01 && uGlowIntensity > 0.001) {\n" +
                "    vec2 gRad = uGlowRadius * uTexelSize;\n" +
                "    float gSum = srcA * 0.5\n" +
                "      + sampleAlpha(uv + vec2(0.204124, 0.0) * gRad) * 0.867319\n" +
                "      + sampleAlpha(uv + vec2(-0.260699, 0.238822) * gRad) * 0.770190\n" +
                "      + sampleAlpha(uv + vec2(0.039904, -0.454688) * gRad) * 0.703317\n" +
                "      + sampleAlpha(uv + vec2(0.328595, 0.428593) * gRad) * 0.648960\n" +
                "      + sampleAlpha(uv + vec2(-0.603011, -0.106664) * gRad) * 0.601958\n" +
                "      + sampleAlpha(uv + vec2(0.571225, -0.363367) * gRad) * 0.559948\n" +
                "      + sampleAlpha(uv + vec2(-0.191064, 0.710747) * gRad) * 0.521613\n" +
                "      + sampleAlpha(uv + vec2(-0.364379, -0.701590) * gRad) * 0.486130\n" +
                "      + sampleAlpha(uv + vec2(0.790557, 0.288710) * gRad) * 0.452943\n" +
                "      + sampleAlpha(uv + vec2(-0.822442, 0.339492) * gRad) * 0.421658\n" +
                "      + sampleAlpha(uv + vec2(0.396472, -0.847237) * gRad) * 0.391981\n" +
                "      + sampleAlpha(uv + vec2(0.292982, 0.934074) * gRad) * 0.363686;\n" +
                "    float glowAvg = gSum * 0.137180;\n" +
                "    float glowMask = clamp(smoothstep(0.02, 0.92, glowAvg) * uGlowIntensity, 0.0, 1.0);\n" +
                "    glowLayer = vec4(uGlowColor * glowMask, glowMask);\n" +
                "  }\n" +
                "  vec4 shadowLayer = vec4(0.0);\n" +
                "  if (uShadowOpacity > 0.001) {\n" +
                "    vec2 shCenter = uv - uShadowOffset * uTexelSize;\n" +
                "    float shAvg = sampleAlpha(shCenter);\n" +
                "    if (uShadowBlur > 0.5) {\n" +
                "      vec2 shRad = uShadowBlur * uTexelSize;\n" +
                "      float sSum = shAvg * 1.2\n" +
                "        + shadowPair(shCenter, vec2(1.0, 0.0), shRad)\n" +
                "        + shadowPair(shCenter, vec2(0.0, 1.0), shRad)\n" +
                "        + shadowPair(shCenter, vec2(0.707107, 0.707107), shRad)\n" +
                "        + shadowPair(shCenter, vec2(-0.707107, 0.707107), shRad);\n" +
                "      shAvg = sSum * 0.075758;\n" +
                "    }\n" +
                "    float shMask = smoothstep(0.02, 0.95, shAvg) * clamp(uShadowOpacity, 0.0, 1.0);\n" +
                "    shadowLayer = vec4(uShadowColor * shMask, shMask);\n" +
                "  }\n" +
                "  vec4 comp = over(fgLayer, over(strokeLayer, over(glowLayer, shadowLayer)));\n" +
                "  gl_FragColor = clamp(comp, 0.0, 1.0);\n" +
                "}\n"

        val FRAGMENT_UNIFORMS: Set<String> = setOf(
            "uTexSampler",
            "uTexelSize",
            "uEnabled",
            "uStrokeWidth",
            "uStrokeOpacity",
            "uStrokeFeather",
            "uStrokeColor",
            "uGlowRadius",
            "uGlowIntensity",
            "uGlowColor",
            "uShadowOffset",
            "uShadowBlur",
            "uShadowOpacity",
            "uShadowColor",
            "uBevelSize",
            "uBevelLightDir",
            "uBevelStrength",
            "uBevelHighlightColor",
            "uBevelShadowColor",
        )
    }
}
