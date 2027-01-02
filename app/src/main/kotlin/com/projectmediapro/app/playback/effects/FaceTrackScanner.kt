package com.projectmediapro.app.playback.effects

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.media.FaceDetector
import android.media.MediaMetadataRetriever
import android.os.Build
import com.projectmediapro.core.model.Clip
import com.projectmediapro.core.model.FaceTrackConfig
import com.projectmediapro.core.model.FaceTrackEvaluator
import com.projectmediapro.core.model.FaceTrackSample
import com.projectmediapro.core.model.SpeedRampEvaluator
import com.projectmediapro.core.model.SpeedRampPreset
import com.projectmediapro.core.model.TimelineSanitizer
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

/**
 * Offline zero-download face-tracking pre-pass powered by Android's built-in
 * [FaceDetector] + [MediaMetadataRetriever].
 *
 * Samples the clip at up to ~4 fps (capped at [FaceTrackConfig.MAX_SAMPLES] frames for 4 GB RAM
 * safety), applies forward-backward EMA smoothing via [FaceTrackEvaluator.smoothSamples], and
 * releases every [Bitmap] and [MediaMetadataRetriever] deterministically in `try/finally`.
 */
object FaceTrackScanner {

    private const val SAMPLE_INTERVAL_MS: Long = 250L
    private const val MAX_ANALYSIS_EDGE_PX: Int = 360
    private const val MAX_FACES_PER_FRAME: Int = 3
    private const val MIN_FACE_CONFIDENCE: Float = 0.25f

    suspend fun scanClip(
        clip: Clip,
        mediaFile: File,
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
    ): List<FaceTrackSample> = withContext(dispatcher) {
        if (!mediaFile.exists() || !mediaFile.canRead()) return@withContext emptyList()
        val effectiveDurMs = TimelineSanitizer.effectiveDurationMs(clip)
        if (effectiveDurMs <= 0L) return@withContext emptyList()

        val trimStartMs = TimelineSanitizer.effectiveTrimStartMs(clip)
        val trimEndMs = TimelineSanitizer.effectiveTrimEndMs(clip)
        val sourceSpanMs = TimelineSanitizer.effectiveSourceSpanMs(clip).coerceAtLeast(1L)
        val baseSpeed = TimelineSanitizer.effectiveSpeed(clip)

        val stepCount = ((effectiveDurMs / SAMPLE_INTERVAL_MS).toInt() + 1)
            .coerceIn(1, FaceTrackConfig.MAX_SAMPLES)
        val stepMs = if (stepCount <= 1) 0L else effectiveDurMs / (stepCount - 1).toLong()

        val retriever = MediaMetadataRetriever()
        val rawSamples = ArrayList<FaceTrackSample>(stepCount)
        try {
            retriever.setDataSource(mediaFile.absolutePath)
            val metaW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val metaH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val metaRot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (dispW, dispH) = if (metaRot == 90 || metaRot == 270) metaH to metaW else metaW to metaH
            val (targetW, targetH) = computeAnalysisSize(dispW, dispH)

            val facesBuf = arrayOfNulls<FaceDetector.Face>(MAX_FACES_PER_FRAME)
            val midpoint = PointF()
            val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
            }
            val dstRect = Rect()
            var scratchRgb565: Bitmap? = null
            var scratchCanvas: Canvas? = null
            var detector: FaceDetector? = null
            var detectorW = 0
            var detectorH = 0

            try {
                for (i in 0 until stepCount) {
                    coroutineContext.ensureActive()
                    val localTimelineMs = if (i == stepCount - 1) effectiveDurMs else (i.toLong() * stepMs).coerceAtMost(effectiveDurMs)
                    val sourceOffsetMs = if (clip.speedRamp != SpeedRampPreset.NONE) {
                        SpeedRampEvaluator.timelineOffsetToSourceOffsetMs(
                            timelineOffsetMs = localTimelineMs,
                            sourceSpanMs = sourceSpanMs,
                            baseSpeed = baseSpeed,
                            preset = clip.speedRamp,
                        )
                    } else {
                        (localTimelineMs.toDouble() * baseSpeed.toDouble()).toLong()
                    }
                    val sourceMs = (trimStartMs + sourceOffsetMs).coerceIn(trimStartMs, trimEndMs.coerceAtLeast(trimStartMs))

                    val decoded = extractScaledFrame(retriever, sourceMs * 1_000L, targetW, targetH) ?: continue
                    var softwareCopy: Bitmap? = null
                    try {
                        val src = if (decoded.config == Bitmap.Config.HARDWARE) {
                            decoded.copy(Bitmap.Config.RGB_565, false)?.also { softwareCopy = it } ?: continue
                        } else {
                            decoded
                        }
                        val evenW = (src.width and 1.inv()).coerceAtLeast(2)
                        val h = src.height.coerceAtLeast(2)
                        val rgb565 = if (src.config == Bitmap.Config.RGB_565 && src.width == evenW) {
                            src
                        } else {
                            var reuse = scratchRgb565
                            if (reuse == null || reuse.isRecycled || reuse.width != evenW || reuse.height != h) {
                                if (reuse != null && !reuse.isRecycled) reuse.recycle()
                                reuse = Bitmap.createBitmap(evenW, h, Bitmap.Config.RGB_565)
                                scratchRgb565 = reuse
                                scratchCanvas = Canvas(reuse)
                            }
                            dstRect.set(0, 0, evenW, h)
                            scratchCanvas?.drawBitmap(src, null, dstRect, drawPaint)
                            reuse
                        }
                        val w = rgb565.width
                        val rh = rgb565.height
                        if (w < 2 || rh < 2) continue
                        if (detector == null || detectorW != w || detectorH != rh) {
                            detector = FaceDetector(w, rh, MAX_FACES_PER_FRAME)
                            detectorW = w
                            detectorH = rh
                        }
                        facesBuf.fill(null)
                        val found = detector.findFaces(rgb565, facesBuf)
                        var bestFace: FaceDetector.Face? = null
                        var bestScore = -1f
                        for (fIdx in 0 until found.coerceAtMost(MAX_FACES_PER_FRAME)) {
                            val candidate = facesBuf[fIdx] ?: continue
                            val conf = candidate.confidence()
                            if (conf < MIN_FACE_CONFIDENCE) continue
                            val score = conf * candidate.eyesDistance().coerceAtLeast(1f)
                            if (score > bestScore) {
                                bestScore = score
                                bestFace = candidate
                            }
                        }
                        if (bestFace != null) {
                            bestFace.getMidPoint(midpoint)
                            val eyeDist = bestFace.eyesDistance().coerceAtLeast(4f)
                            // Eye midpoint sits slightly above face center; shift +0.18 * eyeDist down.
                            val cx = (midpoint.x / w.toFloat()).coerceIn(0f, 1f)
                            val cy = ((midpoint.y + eyeDist * 0.18f) / rh.toFloat()).coerceIn(0f, 1f)
                            val rx = ((eyeDist * 1.15f) / w.toFloat()).coerceIn(FaceTrackSample.MIN_RADIUS, FaceTrackSample.MAX_RADIUS)
                            val ry = ((eyeDist * 1.45f) / rh.toFloat()).coerceIn(FaceTrackSample.MIN_RADIUS, FaceTrackSample.MAX_RADIUS)
                            rawSamples.add(
                                FaceTrackSample(
                                    timeMs = localTimelineMs,
                                    centerX = cx,
                                    centerY = cy,
                                    radiusX = rx,
                                    radiusY = ry,
                                    confidence = bestFace.confidence().coerceIn(0f, 1f),
                                ).sanitized(),
                            )
                        }
                    } finally {
                        if (softwareCopy != null && softwareCopy !== decoded && !softwareCopy.isRecycled) {
                            softwareCopy.recycle()
                        }
                        if (!decoded.isRecycled) {
                            decoded.recycle()
                        }
                    }
                }
            } finally {
                if (scratchRgb565 != null && !scratchRgb565.isRecycled) {
                    scratchRgb565.recycle()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            return@withContext emptyList()
        } finally {
            runCatching { retriever.release() }
        }
        FaceTrackEvaluator.smoothSamples(rawSamples)
    }

    internal fun computeAnalysisSize(dispW: Int, dispH: Int): Pair<Int, Int> {
        if (dispW <= 0 || dispH <= 0) return MAX_ANALYSIS_EDGE_PX to MAX_ANALYSIS_EDGE_PX
        val scale = MAX_ANALYSIS_EDGE_PX.toFloat() / maxOf(dispW, dispH).toFloat()
        val rawW = (dispW * scale).roundToInt().coerceIn(64, MAX_ANALYSIS_EDGE_PX)
        val rawH = (dispH * scale).roundToInt().coerceIn(64, MAX_ANALYSIS_EDGE_PX)
        val evenW = (rawW and 1.inv()).coerceAtLeast(2)
        return evenW to rawH
    }

    private fun extractScaledFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetW: Int,
        targetH: Int,
    ): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST,
                targetW,
                targetH,
            ) ?: retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                targetW,
                targetH,
            )
        } else {
            val full = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (full == null) {
                null
            } else {
                val scaled = Bitmap.createScaledBitmap(full, targetW, targetH, true)
                if (scaled !== full && !full.isRecycled) full.recycle()
                scaled
            }
        }
    } catch (_: RuntimeException) {
        null
    }

}
