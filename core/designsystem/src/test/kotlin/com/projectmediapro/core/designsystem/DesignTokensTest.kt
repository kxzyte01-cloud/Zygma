package com.projectmediapro.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.projectmediapro.core.designsystem.theme.DarkAccentRed
import com.projectmediapro.core.designsystem.theme.DarkBackground
import com.projectmediapro.core.designsystem.theme.DarkOnBackground
import com.projectmediapro.core.designsystem.theme.DarkOnError
import com.projectmediapro.core.designsystem.theme.DarkOnPrimary
import com.projectmediapro.core.designsystem.theme.DarkOnPrimaryContainer
import com.projectmediapro.core.designsystem.theme.DarkOnSecondary
import com.projectmediapro.core.designsystem.theme.DarkOnSurface
import com.projectmediapro.core.designsystem.theme.DarkOnSurfaceVariant
import com.projectmediapro.core.designsystem.theme.DarkOnTertiary
import com.projectmediapro.core.designsystem.theme.DarkOnTertiaryContainer
import com.projectmediapro.core.designsystem.theme.DarkPrimary
import com.projectmediapro.core.designsystem.theme.DarkPrimaryContainer
import com.projectmediapro.core.designsystem.theme.DarkSecondary
import com.projectmediapro.core.designsystem.theme.DarkSurface
import com.projectmediapro.core.designsystem.theme.DarkSurfaceElevated
import com.projectmediapro.core.designsystem.theme.DarkSurfaceVariant
import com.projectmediapro.core.designsystem.theme.DarkTertiary
import com.projectmediapro.core.designsystem.theme.DarkTertiaryContainer
import com.projectmediapro.core.designsystem.theme.LightBackground
import com.projectmediapro.core.designsystem.theme.LightOnBackground
import com.projectmediapro.core.designsystem.theme.LightOnPrimary
import com.projectmediapro.core.designsystem.theme.LightOnSecondary
import com.projectmediapro.core.designsystem.theme.LightOnSurface
import com.projectmediapro.core.designsystem.theme.LightPrimary
import com.projectmediapro.core.designsystem.theme.LightSecondary
import com.projectmediapro.core.designsystem.theme.LightSurface
import com.projectmediapro.core.designsystem.theme.MediaProLaneColors
import com.projectmediapro.core.designsystem.theme.MediaProSpacing
import com.projectmediapro.core.designsystem.theme.MediaProTimecodeStyle
import com.projectmediapro.core.designsystem.theme.MediaProTypography
import com.projectmediapro.core.designsystem.theme.StudioLane
import com.projectmediapro.core.designsystem.theme.TABULAR_NUMERALS
import com.projectmediapro.core.designsystem.theme.ZygmaSafeGreen
import com.projectmediapro.core.designsystem.theme.ZygmaSafeGreenContainer
import com.projectmediapro.core.designsystem.theme.ZygmaWarningAmber
import com.projectmediapro.core.designsystem.theme.ZygmaWarningAmberContainer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTokensTest {
    private fun contrastRatio(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return if (la > lb) la / lb else lb / la
    }

    @Test
    fun touchTarget_isAtLeast48dp() {
        assertTrue(MediaProSpacing.MinTouchTarget.value >= 48f)
        assertTrue(MediaProSpacing.TrimHandleWidth.value > 0f)
        assertTrue(MediaProSpacing.BottomDockHeight >= MediaProSpacing.MinTouchTarget)
    }

    @Test
    fun darkStudio_isTrueOledBlackWithReadableText() {
        assertTrue("OLED background must be near-black", DarkBackground.luminance() < 0.01f)
        assertTrue(contrastRatio(DarkOnBackground, DarkBackground) >= 4.5)
        assertTrue(contrastRatio(DarkOnSurface, DarkSurface) >= 4.5)
        assertTrue(contrastRatio(DarkOnPrimary, DarkPrimary) >= 4.5)
        assertTrue(contrastRatio(DarkOnPrimaryContainer, DarkPrimaryContainer) >= 4.5)
        assertTrue(contrastRatio(DarkOnSecondary, DarkSecondary) >= 4.5)
        assertTrue(contrastRatio(DarkOnTertiary, DarkTertiary) >= 4.5)
        assertTrue(contrastRatio(DarkOnTertiaryContainer, DarkTertiaryContainer) >= 4.5)
        assertTrue(contrastRatio(DarkOnSurfaceVariant, DarkSurfaceVariant) >= 4.5)
        assertTrue(contrastRatio(DarkOnError, DarkAccentRed) >= 4.5)
        assertTrue(contrastRatio(DarkAccentRed, DarkSurfaceElevated) >= 4.5)
        assertTrue(contrastRatio(ZygmaSafeGreen, ZygmaSafeGreenContainer) >= 4.5)
        assertTrue(contrastRatio(ZygmaWarningAmber, ZygmaWarningAmberContainer) >= 4.5)
        assertTrue(contrastRatio(LightOnBackground, LightBackground) >= 4.5)
        assertTrue(contrastRatio(LightOnSurface, LightSurface) >= 4.5)
        assertTrue(contrastRatio(LightOnPrimary, LightPrimary) >= 4.5)
        assertTrue(contrastRatio(LightOnSecondary, LightSecondary) >= 4.5)
    }

    @Test
    fun typography_enablesTabularNumeralsEverywhere() {
        val styles = listOf(
            MediaProTypography.headlineMedium, MediaProTypography.headlineSmall,
            MediaProTypography.titleLarge, MediaProTypography.titleMedium, MediaProTypography.titleSmall,
            MediaProTypography.bodyLarge, MediaProTypography.bodyMedium, MediaProTypography.bodySmall,
            MediaProTypography.labelLarge, MediaProTypography.labelMedium, MediaProTypography.labelSmall,
            MediaProTimecodeStyle,
        )
        styles.forEach { assertEquals(TABULAR_NUMERALS, it.fontFeatureSettings) }
    }

    @Test
    fun timelineLanes_areVisuallyDistinctInBothThemes() {
        for (dark in listOf(true, false)) {
            val colors = StudioLane.entries.map { MediaProLaneColors.forLane(it, dark) }
            assertEquals("lane colors must be unique", colors.size, colors.distinct().size)
            assertTrue(MediaProLaneColors.beatMarker(dark) !in colors)
            assertNotEquals(
                "playhead must be distinct from silence highlight",
                MediaProLaneColors.playhead(dark),
                MediaProLaneColors.silenceHighlight(dark),
            )
        }
    }
}
