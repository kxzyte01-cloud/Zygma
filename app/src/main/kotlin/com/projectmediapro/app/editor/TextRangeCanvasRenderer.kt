package com.projectmediapro.app.editor

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.projectmediapro.core.model.TextAlignment
import com.projectmediapro.core.model.TextAnimatorToken
import com.projectmediapro.core.model.TextAnimatorUnit
import com.projectmediapro.core.model.TextFontFamily
import com.projectmediapro.core.model.TextOverlayStyle
import com.projectmediapro.core.model.TextRangeAnimatorConfig
import com.projectmediapro.core.model.TextRangeAnimatorEvaluator
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared 1:1 Android [Canvas] renderer for per-word / per-character [TextRangeAnimatorConfig]
 * animations. Caches wrapped [StaticLayout] and tokenized spans across frames so playback
 * and export incur zero per-frame layout/token allocations on 4 GB RAM devices.
 */
class TextRangeCanvasRenderer {

    private data class LayoutCacheKey(
        val text: String,
        val fontFamily: TextFontFamily,
        val isBold: Boolean,
        val isItalic: Boolean,
        val customFontPath: String?,
        val alignment: TextAlignment,
        val letterSpacingEm: Float,
        val textSizePx: Float,
        val maxWidthPx: Int,
    )

    private data class TokenCacheKey(
        val text: String,
        val unit: TextAnimatorUnit,
    )

    private val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    private val layoutCache = object : LinkedHashMap<LayoutCacheKey, StaticLayout>(MAX_CACHE_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LayoutCacheKey, StaticLayout>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }
    private val tokenCache = object : LinkedHashMap<TokenCacheKey, Pair<List<TextAnimatorToken>, Int>>(MAX_CACHE_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TokenCacheKey, Pair<List<TextAnimatorToken>, Int>>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    /**
     * Measures the wrapped [StaticLayout] height in pixels for [text] at [textSizePx]
     * inside [maxLayoutWidthPx]. Used by live preview to size the Compose Canvas cleanly.
     */
    fun measureLayoutHeightPx(
        text: String,
        style: TextOverlayStyle,
        typeface: Typeface,
        textSizePx: Float,
        maxLayoutWidthPx: Int,
    ): Int {
        if (text.isEmpty()) return textSizePx.roundToInt().coerceAtLeast(16)
        val safeTextSize = if (textSizePx.isFinite()) textSizePx.coerceAtLeast(8f) else 24f
        val safeW = maxLayoutWidthPx.coerceAtLeast(32)
        val layout = getOrBuildLayout(text, style, typeface, safeTextSize, safeW)
        return layout.height.coerceAtLeast(safeTextSize.roundToInt().coerceAtLeast(16))
    }

    /**
     * Draws [text] with active [rangeAnimator] transforms onto [canvas] at `(leftPx, topPx)`.
     * Returns the measured [StaticLayout] height in pixels.
     */
    fun draw(
        canvas: Canvas,
        text: String,
        style: TextOverlayStyle,
        rangeAnimator: TextRangeAnimatorConfig,
        typeface: Typeface,
        textSizePx: Float,
        maxLayoutWidthPx: Int,
        leftPx: Float,
        topPx: Float,
        baseAlphaInt: Int,
        scaleFactor: Float,
        elapsedMs: Long,
        clipDurationMs: Long,
    ): Int {
        if (text.isEmpty() || baseAlphaInt <= 0) return 0
        val safeW = maxLayoutWidthPx.coerceAtLeast(32)
        val safeScaleFactor = if (scaleFactor.isFinite()) scaleFactor.coerceAtLeast(0.25f) else 1f
        val safeTextSize = if (textSizePx.isFinite()) textSizePx.coerceAtLeast(8f) else 24f

        val layout = getOrBuildLayout(text, style, typeface, safeTextSize, safeW)
        val (tokens, totalAnimated) = getOrBuildTokens(text, rangeAnimator.unit)
        if (totalAnimated <= 0) return layout.height

        configureBasePaint(fillPaint, style, typeface, safeTextSize)
        val textArgb = style.textColorArgb.toInt()
        val textColorBaseAlpha = Color.alpha(textArgb) / 255f
        val strokePx = style.strokeWidthFraction * safeTextSize
        val drawStroke = strokePx > 0.5f
        val strokeArgb = style.strokeColorArgb.toInt()
        val strokeColorBaseAlpha = Color.alpha(strokeArgb) / 255f
        val shadowOff = (2f * safeScaleFactor).coerceAtLeast(1f)

        if (style.hasShadow) {
            configureBasePaint(shadowPaint, style, typeface, safeTextSize)
            shadowPaint.color = Color.BLACK
        }
        if (drawStroke) {
            configureBasePaint(strokePaint, style, typeface, safeTextSize)
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = strokePx
            strokePaint.strokeJoin = Paint.Join.ROUND
            strokePaint.color = strokeArgb
        }

        val baseAlphaNorm = baseAlphaInt.coerceIn(0, 255) / 255f

        for (lineIdx in 0 until layout.lineCount) {
            val lineStart = layout.getLineStart(lineIdx)
            val lineEnd = layout.getLineEnd(lineIdx)
            if (lineStart >= lineEnd) continue

            val baseline = layout.getLineBaseline(lineIdx).toFloat()
            val lineCenterY = (layout.getLineTop(lineIdx) + layout.getLineBottom(lineIdx)) * 0.5f

            for (tok in tokens) {
                if (tok.animatedIndex < 0) continue
                if (tok.endIndex <= lineStart) continue
                if (tok.startIndex >= lineEnd) break

                val segStart = max(tok.startIndex, lineStart)
                val segEnd = min(tok.endIndex, lineEnd)
                if (segStart >= segEnd) continue

                val tf = TextRangeAnimatorEvaluator.evaluateToken(
                    config = rangeAnimator,
                    animatedIndex = tok.animatedIndex,
                    totalAnimatedTokens = totalAnimated,
                    elapsedMs = elapsedMs,
                    clipDurationMs = clipDurationMs,
                )
                if (!tf.isVisible) continue

                val x0 = layout.getPrimaryHorizontal(segStart)
                val x1 = layout.getPrimaryHorizontal(segEnd)
                val segWidth = fillPaint.measureText(text, segStart, segEnd)
                val drawX = leftPx + if (layout.isRtlCharAt(segStart)) min(x0, x1) else x0
                val drawY = topPx + baseline
                val pivotX = if (layout.isRtlCharAt(segStart)) {
                    leftPx + (x0 + x1) * 0.5f
                } else {
                    drawX + segWidth * 0.5f
                }
                val pivotY = topPx + lineCenterY

                val effAlphaNorm = (baseAlphaNorm * tf.opacity).coerceIn(0f, 1f)
                val fillAlpha = (textColorBaseAlpha * effAlphaNorm * 255f).roundToInt().coerceIn(0, 255)
                if (fillAlpha <= 0) continue

                canvas.save()
                val dx = tf.offsetXEm * safeTextSize
                val dy = tf.offsetYEm * safeTextSize
                if (abs(dx) > 0.05f || abs(dy) > 0.05f) {
                    canvas.translate(dx, dy)
                }
                if (abs(tf.rotationDegrees) > 0.05f) {
                    canvas.rotate(tf.rotationDegrees, pivotX, pivotY)
                }
                if (abs(tf.scale - 1f) > 0.005f) {
                    canvas.scale(tf.scale, tf.scale, pivotX, pivotY)
                }

                if (style.hasShadow) {
                    shadowPaint.alpha = (effAlphaNorm * 255f * 0.72f).roundToInt().coerceIn(0, 255)
                    canvas.drawText(text, segStart, segEnd, drawX + shadowOff, drawY + shadowOff, shadowPaint)
                }
                if (drawStroke) {
                    strokePaint.alpha = (strokeColorBaseAlpha * effAlphaNorm * 255f).roundToInt().coerceIn(0, 255)
                    canvas.drawText(text, segStart, segEnd, drawX, drawY, strokePaint)
                }
                fillPaint.color = textArgb
                fillPaint.alpha = fillAlpha
                canvas.drawText(text, segStart, segEnd, drawX, drawY, fillPaint)

                canvas.restore()
            }
        }

        return layout.height
    }

    private fun getOrBuildLayout(
        text: String,
        style: TextOverlayStyle,
        typeface: Typeface,
        textSizePx: Float,
        maxWidthPx: Int,
    ): StaticLayout {
        val key = LayoutCacheKey(
            text = text,
            fontFamily = style.fontFamily,
            isBold = style.isBold,
            isItalic = style.isItalic,
            customFontPath = style.customFontPath,
            alignment = style.alignment,
            letterSpacingEm = style.letterSpacingEm,
            textSizePx = textSizePx,
            maxWidthPx = maxWidthPx,
        )
        layoutCache[key]?.let { return it }
        configureBasePaint(fillPaint, style, typeface, textSizePx)
        val built = buildStaticLayout(text, fillPaint, style.alignment, maxWidthPx)
        layoutCache[key] = built
        return built
    }

    private fun getOrBuildTokens(
        text: String,
        unit: TextAnimatorUnit,
    ): Pair<List<TextAnimatorToken>, Int> {
        val key = TokenCacheKey(text = text, unit = unit)
        tokenCache[key]?.let { return it }
        val built = TextRangeAnimatorEvaluator.tokenize(text, unit)
        val count = TextRangeAnimatorEvaluator.countAnimatedTokens(built)
        val entry = built to count
        tokenCache[key] = entry
        return entry
    }

    companion object {
        private const val MAX_CACHE_ENTRIES: Int = 8
    }

    private fun configureBasePaint(
        paint: TextPaint,
        style: TextOverlayStyle,
        typeface: Typeface,
        textSizePx: Float,
    ) {
        paint.typeface = typeface
        paint.textSize = textSizePx
        paint.letterSpacing = style.letterSpacingEm
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        alignment: TextAlignment,
        maxWidthPx: Int,
    ): StaticLayout {
        val layoutAlign = when (alignment) {
            TextAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidthPx)
            .setAlignment(layoutAlign)
            .setIncludePad(false)
            .build()
    }
}
