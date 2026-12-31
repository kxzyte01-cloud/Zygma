package com.projectmediapro.app.editor

import com.projectmediapro.app.playback.DeviceRamTier
import com.projectmediapro.core.model.ExportBitrate
import com.projectmediapro.core.model.ExportCodec
import com.projectmediapro.core.model.ExportFrameRate
import com.projectmediapro.core.model.ExportQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportTelemetryMathTest {

    @Test
    fun formatBytes_handlesZeroKbMbAndGbBoundaries() {
        assertEquals("0 MB", ExportTelemetryMath.formatBytes(0L))
        assertEquals("0 MB", ExportTelemetryMath.formatBytes(-1024L))
        assertEquals("512 KB", ExportTelemetryMath.formatBytes(512L * 1024L))
        assertEquals("18.5 MB", ExportTelemetryMath.formatBytes((18.5 * 1024 * 1024).toLong()))
        assertEquals("250 MB", ExportTelemetryMath.formatBytes(250L * 1024L * 1024L))
        assertEquals("2.5 GB", ExportTelemetryMath.formatBytes((2.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun estimateExportSeconds_scalesMonotonicallyWithResolutionAndRamTier() {
        assertEquals(0..0, ExportTelemetryMath.estimateExportSeconds(0L, ExportQuality.FULL_HD_1080P, ExportFrameRate.FPS_30, ExportCodec.H264, DeviceRamTier.MID))
        val hd = ExportTelemetryMath.estimateExportSeconds(30_000L, ExportQuality.HD_720P, ExportFrameRate.FPS_30, ExportCodec.H264, DeviceRamTier.MID)
        val fhd = ExportTelemetryMath.estimateExportSeconds(30_000L, ExportQuality.FULL_HD_1080P, ExportFrameRate.FPS_30, ExportCodec.H264, DeviceRamTier.MID)
        val uhd = ExportTelemetryMath.estimateExportSeconds(30_000L, ExportQuality.UHD_4K, ExportFrameRate.FPS_60, ExportCodec.HEVC, DeviceRamTier.LOW)
        assertTrue(hd.first < fhd.first)
        assertTrue(fhd.last < uhd.first)
        assertTrue(ExportTelemetryMath.formatExportTimeRange(fhd).startsWith("~"))
    }

    @Test
    fun evaluateRamSafety_warnsOn4kForLowRamDevicesAndAllows1080p() {
        val safeLow = ExportTelemetryMath.evaluateRamSafety(
            quality = ExportQuality.FULL_HD_1080P,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.H264,
            ramTier = DeviceRamTier.LOW,
        )
        assertTrue(safeLow.isSafe)
        assertNull(safeLow.warningMessage)

        val unsafeLow4k = ExportTelemetryMath.evaluateRamSafety(
            quality = ExportQuality.UHD_4K,
            frameRate = ExportFrameRate.FPS_30,
            codec = ExportCodec.H264,
            ramTier = DeviceRamTier.LOW,
        )
        assertFalse(unsafeLow4k.isSafe)
        assertNotNull(unsafeLow4k.warningMessage)

        val safeHigh4k = ExportTelemetryMath.evaluateRamSafety(
            quality = ExportQuality.UHD_4K,
            frameRate = ExportFrameRate.FPS_60,
            codec = ExportCodec.HEVC,
            ramTier = DeviceRamTier.HIGH,
        )
        assertTrue(safeHigh4k.isSafe)
        assertNull(safeHigh4k.warningMessage)
    }

    @Test
    fun computeStorageStatus_clampsFractionAndChecksRequiredBytes() {
        val healthy = ExportTelemetryMath.computeStorageStatus(
            freeBytes = 20L * 1024 * 1024 * 1024,
            totalBytes = 100L * 1024 * 1024 * 1024,
            requiredBytes = 200L * 1024 * 1024,
        )
        assertTrue(healthy.hasEnoughSpace)
        assertEquals(0.8f, healthy.usedFraction, 0.001f)

        val tight = ExportTelemetryMath.computeStorageStatus(
            freeBytes = 100L * 1024 * 1024,
            totalBytes = 0L,
            requiredBytes = 250L * 1024 * 1024,
        )
        assertFalse(tight.hasEnoughSpace)
        assertEquals(0f, tight.usedFraction, 0.001f)
    }

    @Test
    fun enumLabels_coverAllValues() {
        assertEquals(listOf("720p", "1080p", "1440p", "4K"), ExportQuality.entries.map { ExportTelemetryMath.qualityLabel(it) })
        assertEquals(listOf("Auto", "30 fps", "60 fps"), ExportFrameRate.entries.map { ExportTelemetryMath.frameRateLabel(it) })
        assertEquals(listOf("H.264", "HEVC"), ExportCodec.entries.map { ExportTelemetryMath.codecLabel(it) })
        assertEquals(listOf("Small", "Balanced", "High"), ExportBitrate.entries.map { ExportTelemetryMath.bitrateLabel(it) })
    }
}
