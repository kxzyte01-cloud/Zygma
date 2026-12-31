package com.projectmediapro.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Color-coded timeline lanes (Section 6.4). Every lane is visually distinct in both themes. */
enum class StudioLane {
    VIDEO,
    MUSIC,
    VOICEOVER,
    SFX,
    OVERLAY,
    TEXT,
    CAPTIONS,
    NEWS,
}

object MediaProLaneColors {
    val VideoDark = Color(0xFF64748B)
    val MusicDark = Color(0xFF38BDF8)
    val VoiceoverDark = Color(0xFF34D399)
    val SfxDark = Color(0xFF2DD4BF)
    val OverlayDark = Color(0xFFF59E0B)
    val TextDark = Color(0xFFA78BFA)
    val CaptionsDark = Color(0xFFF472B6)
    val NewsDark = Color(0xFFFB7185)

    val VideoLight = Color(0xFF475569)
    val MusicLight = Color(0xFF0284C7)
    val VoiceoverLight = Color(0xFF059669)
    val SfxLight = Color(0xFF0D9488)
    val OverlayLight = Color(0xFFD97706)
    val TextLight = Color(0xFF7C3AED)
    val CaptionsLight = Color(0xFFDB2777)
    val NewsLight = Color(0xFFDC2626)

    val BeatMarkerDark = Color(0xFFFACC15)
    val BeatMarkerLight = Color(0xFFA16207)
    val PlayheadDark = Color(0xFFEF4444)
    val PlayheadLight = Color(0xFFC81E1E)
    val PlayheadGlowDark = Color(0xFFC81E1E)
    val PlayheadGlowLight = Color(0xFFB91C1C)
    val SilenceHighlightDark = Color(0xFFF59E0B)
    val SilenceHighlightLight = Color(0xFFD97706)

    fun forLane(lane: StudioLane, darkTheme: Boolean): Color = if (darkTheme) {
        when (lane) {
            StudioLane.VIDEO -> VideoDark
            StudioLane.MUSIC -> MusicDark
            StudioLane.VOICEOVER -> VoiceoverDark
            StudioLane.SFX -> SfxDark
            StudioLane.OVERLAY -> OverlayDark
            StudioLane.TEXT -> TextDark
            StudioLane.CAPTIONS -> CaptionsDark
            StudioLane.NEWS -> NewsDark
        }
    } else {
        when (lane) {
            StudioLane.VIDEO -> VideoLight
            StudioLane.MUSIC -> MusicLight
            StudioLane.VOICEOVER -> VoiceoverLight
            StudioLane.SFX -> SfxLight
            StudioLane.OVERLAY -> OverlayLight
            StudioLane.TEXT -> TextLight
            StudioLane.CAPTIONS -> CaptionsLight
            StudioLane.NEWS -> NewsLight
        }
    }

    fun beatMarker(darkTheme: Boolean): Color = if (darkTheme) BeatMarkerDark else BeatMarkerLight
    fun playhead(darkTheme: Boolean): Color = if (darkTheme) PlayheadDark else PlayheadLight
    fun playheadGlow(darkTheme: Boolean): Color = if (darkTheme) PlayheadGlowDark else PlayheadGlowLight
    fun silenceHighlight(darkTheme: Boolean): Color =
        if (darkTheme) SilenceHighlightDark else SilenceHighlightLight
}
