package com.projectmediapro.app.editor

import com.projectmediapro.app.data.export.ExportSpec
import com.projectmediapro.app.playback.DeviceRamTier
import com.projectmediapro.core.model.ExportBitrate
import com.projectmediapro.core.model.ExportCodec
import com.projectmediapro.core.model.ExportFrameRate
import com.projectmediapro.core.model.ExportQuality
import java.util.Locale
import kotlin.math.roundToInt

data class ExportRamAssessment(
    val isSafe: Boolean,
    val badgeLabel: String,
    val warningMessage: String?,
)

data class ExportStorageStatus(
    val usedFraction: Float,
    val hasEnoughSpace: Boolean,
    val freeLabel: String,
    val totalLabel: String,
)

/**
 * Pure-JVM formatting and hardware-headroom estimators for the Zygma Export sheet.
 */
object ExportTelemetryMath {

    private const val BYTES_PER_KB = 1024.0
    private const val BYTES_PER_MB = 1024.0 * 1024.0
    private const val BYTES_PER_GB = 1024.0 * 1024.0 * 1024.0

    fun qualityLabel(quality: ExportQuality): String = when (quality) {
        ExportQuality.HD_720P -> "720p"
        ExportQuality.FULL_HD_1080P -> "1080p"
        ExportQuality.QHD_1440P -> "1440p"
        ExportQuality.UHD_4K -> "4K"
    }

    fun frameRateLabel(frameRate: ExportFrameRate): String = when (frameRate) {
        ExportFrameRate.AUTO -> "Auto"
        ExportFrameRate.FPS_30 -> "30 fps"
        ExportFrameRate.FPS_60 -> "60 fps"
    }

    fun codecLabel(codec: ExportCodec): String = when (codec) {
        ExportCodec.H264 -> "H.264"
        ExportCodec.HEVC -> "HEVC"
    }

    fun bitrateLabel(bitrate: ExportBitrate): String = when (bitrate) {
        ExportBitrate.FAST_SMALL -> "Small"
        ExportBitrate.STANDARD -> "Balanced"
        ExportBitrate.HIGH -> "High"
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe == 0L) return "0 MB"
        return when {
            safe >= BYTES_PER_GB -> String.format(Locale.US, "%.1f GB", safe / BYTES_PER_GB)
            safe >= BYTES_PER_MB -> {
                val mb = safe / BYTES_PER_MB
                if (mb >= 100.0) {
                    String.format(Locale.US, "%.0f MB", mb)
                } else {
                    String.format(Locale.US, "%.1f MB", mb)
                }
            }
            else -> String.format(Locale.US, "%.0f KB", (safe / BYTES_PER_KB).coerceAtLeast(1.0))
        }
    }

    fun formatBitrateMbps(spec: ExportSpec): String {
        val mbps = (spec.videoBitrateBps.coerceAtLeast(0) / 1_000_000.0)
        return String.format(Locale.US, "%.1f Mbps · VBR · AAC 192 kbps", mbps)
    }

    fun estimateExportSeconds(
        durationMs: Long,
        quality: ExportQuality,
        frameRate: ExportFrameRate,
        codec: ExportCodec,
        ramTier: DeviceRamTier,
    ): IntRange {
        if (durationMs <= 0L) return 0..0
        val seconds = (durationMs / 1_000.0).coerceAtLeast(1.0)
        val resFactor = when (quality) {
            ExportQuality.HD_720P -> 0.45
            ExportQuality.FULL_HD_1080P -> 0.85
            ExportQuality.QHD_1440P -> 1.40
            ExportQuality.UHD_4K -> 2.30
        }
        val fpsFactor = if (frameRate == ExportFrameRate.FPS_60) 1.45 else 1.0
        val codecFactor = if (codec == ExportCodec.HEVC) 1.25 else 1.0
        val tierFactor = when (ramTier) {
            DeviceRamTier.LOW -> 1.35
            DeviceRamTier.MID -> 1.0
            DeviceRamTier.HIGH -> 0.72
        }
        val baseline = (seconds * resFactor * fpsFactor * codecFactor * tierFactor)
            .coerceIn(1.0, 86_400.0)
        val low = (baseline * 0.8).roundToInt().coerceAtLeast(1)
        val high = (baseline * 1.25).roundToInt().coerceAtLeast(low + 1)
        return low..high
    }

    fun formatExportTimeRange(range: IntRange): String {
        if (range.last <= 0) return "< 1s"
        return "~${formatShortDuration(range.first)}–${formatShortDuration(range.last)}"
    }

    fun evaluateRamSafety(
        quality: ExportQuality,
        frameRate: ExportFrameRate,
        codec: ExportCodec,
        ramTier: DeviceRamTier,
    ): ExportRamAssessment = when (ramTier) {
        DeviceRamTier.LOW -> when {
            quality == ExportQuality.UHD_4K ||
                (quality == ExportQuality.QHD_1440P && frameRate == ExportFrameRate.FPS_60) -> ExportRamAssessment(
                isSafe = false,
                badgeLabel = "High RAM load",
                warningMessage = "4K or 1440p 60fps may exceed 4 GB device headroom. Switch to 1080p H.264 for reliable hardware encoding.",
            )
            codec == ExportCodec.HEVC && quality == ExportQuality.QHD_1440P -> ExportRamAssessment(
                isSafe = false,
                badgeLabel = "Heavy encode",
                warningMessage = "HEVC at 1440p increases memory pressure on 4 GB phones. H.264 is safer if export stalls.",
            )
            else -> ExportRamAssessment(
                isSafe = true,
                badgeLabel = "Safe for device",
                warningMessage = null,
            )
        }
        DeviceRamTier.MID -> if (quality == ExportQuality.UHD_4K && frameRate == ExportFrameRate.FPS_60) {
            ExportRamAssessment(
                isSafe = false,
                badgeLabel = "Heavy load",
                warningMessage = "4K 60fps pushes mid-tier hardware encoders. Drop to 30 fps or 1080p if export slows down.",
            )
        } else {
            ExportRamAssessment(
                isSafe = true,
                badgeLabel = "Safe for device",
                warningMessage = null,
            )
        }
        DeviceRamTier.HIGH -> ExportRamAssessment(
            isSafe = true,
            badgeLabel = "Safe for device",
            warningMessage = null,
        )
    }

    fun computeStorageStatus(
        freeBytes: Long,
        totalBytes: Long,
        requiredBytes: Long,
    ): ExportStorageStatus {
        val safeFree = freeBytes.coerceAtLeast(0L)
        val safeTotal = totalBytes.coerceAtLeast(safeFree)
        val usedFraction = if (safeTotal > 0L) {
            ((safeTotal - safeFree).toDouble() / safeTotal.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        return ExportStorageStatus(
            usedFraction = usedFraction,
            hasEnoughSpace = safeFree >= requiredBytes.coerceAtLeast(0L),
            freeLabel = formatBytes(safeFree),
            totalLabel = formatBytes(safeTotal),
        )
    }

    private fun formatShortDuration(totalSec: Int): String {
        val clamped = totalSec.coerceAtLeast(0)
        if (clamped < 60) return "${clamped}s"
        val minutes = clamped / 60
        val seconds = clamped % 60
        return if (seconds == 0) "${minutes}m" else "${minutes}m ${seconds}s"
    }
}
