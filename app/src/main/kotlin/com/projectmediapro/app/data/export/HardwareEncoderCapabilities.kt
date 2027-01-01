package com.projectmediapro.app.data.export

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.projectmediapro.app.editor.ExportTelemetryMath
import com.projectmediapro.core.model.ExportCodec
import com.projectmediapro.core.model.ExportFrameRate
import com.projectmediapro.core.model.ExportQuality
import java.util.Locale

/**
 * Pure-JVM representation of a single video encoder entry from [MediaCodecList],
 * decoupled from Android framework classes so capability gating is 100% unit-testable.
 */
data class RawVideoEncoderProfile(
    val name: String,
    val mimeType: String,
    val isHardwareAccelerated: Boolean,
    val supportsSizeAndRate: (width: Int, height: Int, fps: Double) -> Boolean,
)

data class CodecSupportSummary(
    val hasHardwareEncoder: Boolean,
    val hasAnyEncoder: Boolean,
    val supportedQualities30Fps: Set<ExportQuality>,
    val supportedQualities60Fps: Set<ExportQuality>,
) {
    fun supports(quality: ExportQuality, frameRate: ExportFrameRate): Boolean {
        return if (frameRate == ExportFrameRate.FPS_60) {
            quality in supportedQualities60Fps
        } else {
            quality in supportedQualities30Fps
        }
    }

    companion object {
        val ASSUME_ALL_SUPPORTED = CodecSupportSummary(
            hasHardwareEncoder = true,
            hasAnyEncoder = true,
            supportedQualities30Fps = ExportQuality.entries.toSet(),
            supportedQualities60Fps = ExportQuality.entries.toSet(),
        )
    }
}

data class DeviceEncoderCapabilities(
    val h264: CodecSupportSummary,
    val hevc: CodecSupportSummary,
    val probedFromDevice: Boolean = true,
) {
    fun forCodec(codec: ExportCodec): CodecSupportSummary = when (codec) {
        ExportCodec.H264 -> h264
        ExportCodec.HEVC -> hevc
    }

    fun isSupported(
        quality: ExportQuality,
        frameRate: ExportFrameRate,
        codec: ExportCodec,
    ): Boolean = forCodec(codec).supports(quality, frameRate)

    companion object {
        val UNKNOWN_ASSUME_SUPPORTED = DeviceEncoderCapabilities(
            h264 = CodecSupportSummary.ASSUME_ALL_SUPPORTED,
            hevc = CodecSupportSummary.ASSUME_ALL_SUPPORTED,
            probedFromDevice = false,
        )
    }
}

data class ExportEncoderAssessment(
    val isSupported: Boolean,
    val isHardwareAccelerated: Boolean,
    val badgeLabel: String,
    val warningMessage: String?,
)

/**
 * Pure-JVM hardware encoder capability evaluator for the Zygma Export sheet.
 */
object HardwareEncoderCapabilityEvaluator {

    private val SOFTWARE_ENCODER_PREFIXES = listOf(
        "omx.google.",
        "c2.android.",
        "omx.ffmpeg.",
        "omx.sec.avc.sw.",
        "omx.sec.hevc.sw.",
        "omx.qcom.video.encoder.sw.",
    )

    internal fun referenceDimensionsFor(quality: ExportQuality): Pair<Int, Int> = when (quality) {
        ExportQuality.HD_720P -> 1280 to 720
        ExportQuality.FULL_HD_1080P -> 1920 to 1080
        ExportQuality.QHD_1440P -> 2560 to 1440
        ExportQuality.UHD_4K -> 3840 to 2160
    }

    /**
     * API 26–28 fallback heuristic when [MediaCodecInfo.isHardwareAccelerated] (API 29+)
     * is unavailable. Treats known Google/AOSP/FFmpeg software encoders as non-hardware.
     */
    fun isHardwareEncoderNameFallback(codecName: String): Boolean {
        val lower = codecName.trim().lowercase(Locale.US)
        if (lower.isEmpty()) return false
        if (SOFTWARE_ENCODER_PREFIXES.any { lower.startsWith(it) }) return false
        if (".sw." in lower || lower.endsWith(".sw")) return false
        return true
    }

    fun evaluate(profiles: List<RawVideoEncoderProfile>): DeviceEncoderCapabilities {
        if (profiles.isEmpty()) return DeviceEncoderCapabilities.UNKNOWN_ASSUME_SUPPORTED
        return DeviceEncoderCapabilities(
            h264 = summarizeForMime(profiles, ExportSpec.MIME_H264),
            hevc = summarizeForMime(profiles, ExportSpec.MIME_HEVC),
            probedFromDevice = true,
        )
    }

    fun assessSelection(
        capabilities: DeviceEncoderCapabilities,
        quality: ExportQuality,
        frameRate: ExportFrameRate,
        codec: ExportCodec,
    ): ExportEncoderAssessment {
        if (!capabilities.probedFromDevice) {
            return ExportEncoderAssessment(
                isSupported = true,
                isHardwareAccelerated = true,
                badgeLabel = "HW Accelerated",
                warningMessage = null,
            )
        }
        val summary = capabilities.forCodec(codec)
        val codecName = ExportTelemetryMath.codecLabel(codec)
        val resName = ExportTelemetryMath.qualityLabel(quality)
        val fpsName = ExportTelemetryMath.frameRateLabel(frameRate)

        if (!summary.hasAnyEncoder) {
            val unavailableMsg = if (codec == ExportCodec.HEVC) {
                "No HEVC encoder found on this device. Switch to H.264 above or export will fall back to H.264."
            } else {
                "No H.264 encoder reported on this device. Try HEVC or check device media codec availability."
            }
            return ExportEncoderAssessment(
                isSupported = false,
                isHardwareAccelerated = false,
                badgeLabel = "Unavailable",
                warningMessage = unavailableMsg,
            )
        }

        if (!summary.supports(quality, frameRate)) {
            val limitBadge = if (summary.hasHardwareEncoder) "Exceeds HW limit" else "Exceeds encoder limit"
            return ExportEncoderAssessment(
                isSupported = false,
                isHardwareAccelerated = summary.hasHardwareEncoder,
                badgeLabel = limitBadge,
                warningMessage = "$resName $fpsName $codecName exceeds this device's reported encoder limits. Lower resolution or frame rate for reliable export.",
            )
        }

        if (!summary.hasHardwareEncoder) {
            return ExportEncoderAssessment(
                isSupported = true,
                isHardwareAccelerated = false,
                badgeLabel = "Software encode",
                warningMessage = "No hardware $codecName encoder detected — encoding will run on CPU and may take longer.",
            )
        }

        return ExportEncoderAssessment(
            isSupported = true,
            isHardwareAccelerated = true,
            badgeLabel = "HW Accelerated",
            warningMessage = null,
        )
    }

    private fun summarizeForMime(
        profiles: List<RawVideoEncoderProfile>,
        mimeType: String,
    ): CodecSupportSummary {
        val matching = profiles.filter { it.mimeType.equals(mimeType, ignoreCase = true) }
        if (matching.isEmpty()) {
            return CodecSupportSummary(
                hasHardwareEncoder = false,
                hasAnyEncoder = false,
                supportedQualities30Fps = emptySet(),
                supportedQualities60Fps = emptySet(),
            )
        }
        val hwProfiles = matching.filter { it.isHardwareAccelerated }
        val activePool = if (hwProfiles.isNotEmpty()) hwProfiles else matching

        val q30 = mutableSetOf<ExportQuality>()
        val q60 = mutableSetOf<ExportQuality>()
        for (quality in ExportQuality.entries) {
            val (w, h) = referenceDimensionsFor(quality)
            if (activePool.any { it.supportsSizeAndRate(w, h, 30.0) || it.supportsSizeAndRate(h, w, 30.0) }) {
                q30 += quality
            }
            if (activePool.any { it.supportsSizeAndRate(w, h, 60.0) || it.supportsSizeAndRate(h, w, 60.0) }) {
                q60 += quality
            }
        }
        return CodecSupportSummary(
            hasHardwareEncoder = hwProfiles.isNotEmpty(),
            hasAnyEncoder = true,
            supportedQualities30Fps = q30,
            supportedQualities60Fps = q60,
        )
    }
}

/**
 * Android [MediaCodecList] bridge. Always invoke on `Dispatchers.IO`.
 */
object AndroidHardwareEncoderProbe {

    private val TARGET_MIMES = setOf(ExportSpec.MIME_H264, ExportSpec.MIME_HEVC)

    @Volatile
    private var cached: DeviceEncoderCapabilities? = null

    fun probe(): DeviceEncoderCapabilities {
        cached?.let { return it }
        val result = runCatching {
            val codecInfos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val profiles = buildList {
                for (info in codecInfos) {
                    runCatching {
                        if (!info.isEncoder) return@runCatching
                        val isHw = isHardwareAcceleratedCompat(info)
                        val codecName = info.name
                        for (type in info.supportedTypes) {
                            val normalized = type.lowercase(Locale.US)
                            if (normalized !in TARGET_MIMES) continue
                            val videoCaps = runCatching {
                                info.getCapabilitiesForType(type)?.videoCapabilities
                            }.getOrNull() ?: continue
                            add(
                                RawVideoEncoderProfile(
                                    name = codecName,
                                    mimeType = normalized,
                                    isHardwareAccelerated = isHw,
                                    supportsSizeAndRate = { w, h, fps ->
                                        runCatching {
                                            videoCaps.areSizeAndRateSupported(w, h, fps)
                                        }.getOrDefault(false)
                                    },
                                ),
                            )
                        }
                    }
                }
            }
            HardwareEncoderCapabilityEvaluator.evaluate(profiles)
        }.getOrDefault(DeviceEncoderCapabilities.UNKNOWN_ASSUME_SUPPORTED)
        if (result.probedFromDevice) {
            cached = result
        }
        return result
    }

    private fun isHardwareAcceleratedCompat(info: MediaCodecInfo): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isHardwareAccelerated
        } else {
            HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback(info.name)
        }
    }
}
