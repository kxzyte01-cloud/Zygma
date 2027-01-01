package com.projectmediapro.app.data.export

import com.projectmediapro.core.model.ExportCodec
import com.projectmediapro.core.model.ExportFrameRate
import com.projectmediapro.core.model.ExportQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareEncoderCapabilitiesTest {

    @Test
    fun emptyProfiles_fallsBackGracefullyToAssumeSupported() {
        val caps = HardwareEncoderCapabilityEvaluator.evaluate(emptyList())
        assertFalse(caps.probedFromDevice)
        assertTrue(caps.isSupported(ExportQuality.UHD_4K, ExportFrameRate.FPS_60, ExportCodec.HEVC))
        val assessment = HardwareEncoderCapabilityEvaluator.assessSelection(
            capabilities = caps,
            quality = ExportQuality.FULL_HD_1080P,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.H264,
        )
        assertTrue(assessment.isSupported)
        assertTrue(assessment.isHardwareAccelerated)
        assertNull(assessment.warningMessage)
    }

    @Test
    fun budget4GbDevice_flags4kAndMissingHevc() {
        val h264Hw = RawVideoEncoderProfile(
            name = "c2.mtk.avc.encoder",
            mimeType = ExportSpec.MIME_H264,
            isHardwareAccelerated = true,
            supportsSizeAndRate = { w, h, fps ->
                val maxDim = maxOf(w, h)
                maxDim <= 1920 && fps <= 60.0
            },
        )
        val caps = HardwareEncoderCapabilityEvaluator.evaluate(listOf(h264Hw))

        assertTrue(caps.probedFromDevice)
        assertTrue(caps.h264.hasHardwareEncoder)
        assertTrue(caps.isSupported(ExportQuality.FULL_HD_1080P, ExportFrameRate.FPS_60, ExportCodec.H264))
        assertFalse(caps.isSupported(ExportQuality.UHD_4K, ExportFrameRate.FPS_30, ExportCodec.H264))
        assertFalse(caps.hevc.hasAnyEncoder)

        val fourKAssessment = HardwareEncoderCapabilityEvaluator.assessSelection(
            capabilities = caps,
            quality = ExportQuality.UHD_4K,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.H264,
        )
        assertFalse(fourKAssessment.isSupported)
        assertEquals("Exceeds HW limit", fourKAssessment.badgeLabel)
        assertNotNull(fourKAssessment.warningMessage)

        val hevcAssessment = HardwareEncoderCapabilityEvaluator.assessSelection(
            capabilities = caps,
            quality = ExportQuality.FULL_HD_1080P,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.HEVC,
        )
        assertFalse(hevcAssessment.isSupported)
        assertEquals("Unavailable", hevcAssessment.badgeLabel)
        assertNotNull(hevcAssessment.warningMessage)
    }

    @Test
    fun softwareOnlyHevc_isMarkedSupportedWithCpuWarning() {
        val swHevc = RawVideoEncoderProfile(
            name = "c2.android.hevc.encoder",
            mimeType = ExportSpec.MIME_HEVC,
            isHardwareAccelerated = false,
            supportsSizeAndRate = { w, h, fps -> maxOf(w, h) <= 1920 && fps <= 30.0 },
        )
        val caps = HardwareEncoderCapabilityEvaluator.evaluate(listOf(swHevc))

        assertTrue(caps.hevc.hasAnyEncoder)
        assertFalse(caps.hevc.hasHardwareEncoder)
        assertTrue(caps.isSupported(ExportQuality.FULL_HD_1080P, ExportFrameRate.FPS_30, ExportCodec.HEVC))
        assertFalse(caps.isSupported(ExportQuality.FULL_HD_1080P, ExportFrameRate.FPS_60, ExportCodec.HEVC))

        val assessment = HardwareEncoderCapabilityEvaluator.assessSelection(
            capabilities = caps,
            quality = ExportQuality.FULL_HD_1080P,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.HEVC,
        )
        assertTrue(assessment.isSupported)
        assertFalse(assessment.isHardwareAccelerated)
        assertEquals("Software encode", assessment.badgeLabel)
        assertNotNull(assessment.warningMessage)
    }

    @Test
    fun hardwareEncoderPreferredOverSoftwareForSameMime() {
        val swH264 = RawVideoEncoderProfile(
            name = "c2.android.avc.encoder",
            mimeType = ExportSpec.MIME_H264,
            isHardwareAccelerated = false,
            supportsSizeAndRate = { w, h, fps -> maxOf(w, h) <= 1280 && fps <= 30.0 },
        )
        val hwH264 = RawVideoEncoderProfile(
            name = "c2.qti.avc.encoder",
            mimeType = ExportSpec.MIME_H264,
            isHardwareAccelerated = true,
            supportsSizeAndRate = { w, h, fps -> maxOf(w, h) <= 3840 && fps <= 60.0 },
        )
        val caps = HardwareEncoderCapabilityEvaluator.evaluate(listOf(swH264, hwH264))

        assertTrue(caps.h264.hasHardwareEncoder)
        assertTrue(caps.isSupported(ExportQuality.UHD_4K, ExportFrameRate.FPS_60, ExportCodec.H264))
    }

    @Test
    fun api26To28HardwareNameFallbackHeuristic_identifiesSoftwareEncoders() {
        assertFalse(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("OMX.google.h264.encoder"))
        assertFalse(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("c2.android.hevc.encoder"))
        assertFalse(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("OMX.sec.avc.sw.enc"))
        assertFalse(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback(""))
        assertTrue(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("c2.qti.avc.encoder"))
        assertTrue(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("c2.mtk.hevc.encoder"))
        assertFalse(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("omx.ffmpeg.h264.encoder"))
        assertFalse(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("OMX.qcom.video.encoder.sw.avc"))
        assertFalse(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("   "))
        assertTrue(HardwareEncoderCapabilityEvaluator.isHardwareEncoderNameFallback("OMX.Exynos.AVC.Encoder"))
    }

    @Test
    fun edgeCases_autoFpsPortraitEncoderAndMissingH264() {
        val portraitOnlySw = RawVideoEncoderProfile(
            name = "c2.android.hevc.encoder",
            mimeType = "VIDEO/HEVC",
            isHardwareAccelerated = false,
            supportsSizeAndRate = { w, h, fps -> w == 1080 && h == 1920 && fps <= 30.0 },
        )
        val caps = HardwareEncoderCapabilityEvaluator.evaluate(listOf(portraitOnlySw))

        assertTrue(caps.isSupported(ExportQuality.FULL_HD_1080P, ExportFrameRate.AUTO, ExportCodec.HEVC))

        val swLimitExceeded = HardwareEncoderCapabilityEvaluator.assessSelection(
            capabilities = caps,
            quality = ExportQuality.UHD_4K,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.HEVC,
        )
        assertFalse(swLimitExceeded.isSupported)
        assertEquals("Exceeds encoder limit", swLimitExceeded.badgeLabel)

        val missingH264 = HardwareEncoderCapabilityEvaluator.assessSelection(
            capabilities = caps,
            quality = ExportQuality.FULL_HD_1080P,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.H264,
        )
        assertFalse(missingH264.isSupported)
        assertEquals("Unavailable", missingH264.badgeLabel)
        assertFalse(missingH264.warningMessage.orEmpty().contains("fall back to H.264"))
    }
}
