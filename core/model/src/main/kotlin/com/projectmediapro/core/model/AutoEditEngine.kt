package com.projectmediapro.core.model

import kotlin.math.roundToLong

/**
 * Curated 100% offline Auto-Edit style presets combining pacing, transitions,
 * color looks, motion bookends, beat alignment, and kinetic text defaults.
 */
enum class AutoEditVibe(
    val displayName: String,
    val subtitle: String,
    val targetClipMs: Long,
    val trimLongClipsByDefault: Boolean,
    val filter: VideoFilterPreset,
    val lookIntensity: Float,
    val seamTransitions: List<ClipTransition>,
    val transitionMs: Long,
    val introInAnimation: ClipInAnimation,
    val outroOutAnimation: ClipOutAnimation,
    val stillLoopAnimation: ClipLoopAnimation,
    val audioFadeMs: Long,
    val beatEffect: BeatEffectKind,
    val enableSoundReactive: Boolean,
    val textPreset: TextAnimatorPreset,
) {
    FAST_REEL(
        displayName = "Fast Reel",
        subtitle = "Punchy 1.6s cuts · Zoom & Whip · Vivid look",
        targetClipMs = 1_600L,
        trimLongClipsByDefault = true,
        filter = VideoFilterPreset.VIVID,
        lookIntensity = 0.65f,
        seamTransitions = listOf(ClipTransition.ZOOM_IN, ClipTransition.WHIP_LEFT, ClipTransition.FLASH_ZOOM),
        transitionMs = 260L,
        introInAnimation = ClipInAnimation.SPRING_POP,
        outroOutAnimation = ClipOutAnimation.FADE_OUT,
        stillLoopAnimation = ClipLoopAnimation.KEN_BURNS,
        audioFadeMs = 120L,
        beatEffect = BeatEffectKind.ZOOM_PUNCH,
        enableSoundReactive = false,
        textPreset = TextAnimatorPreset.POP_SCALE,
    ),
    CINEMATIC(
        displayName = "Cinematic",
        subtitle = "Smooth 3.2s pacing · Cinema grade · Ken Burns",
        targetClipMs = 3_200L,
        trimLongClipsByDefault = true,
        filter = VideoFilterPreset.CINEMA,
        lookIntensity = 0.75f,
        seamTransitions = listOf(ClipTransition.FADE_BLACK, ClipTransition.ZOOM_OUT),
        transitionMs = 420L,
        introInAnimation = ClipInAnimation.FADE_IN,
        outroOutAnimation = ClipOutAnimation.FADE_OUT,
        stillLoopAnimation = ClipLoopAnimation.KEN_BURNS,
        audioFadeMs = 280L,
        beatEffect = BeatEffectKind.ZOOM_PULSE,
        enableSoundReactive = false,
        textPreset = TextAnimatorPreset.FADE_UP,
    ),
    TALKING_HEAD(
        displayName = "Talking Head",
        subtitle = "Keep full speech · Morph seams · Warm polish",
        targetClipMs = 0L,
        trimLongClipsByDefault = false,
        filter = VideoFilterPreset.WARM,
        lookIntensity = 0.45f,
        seamTransitions = listOf(ClipTransition.MORPH_CUT, ClipTransition.FADE_BLACK),
        transitionMs = 240L,
        introInAnimation = ClipInAnimation.FADE_IN,
        outroOutAnimation = ClipOutAnimation.FADE_OUT,
        stillLoopAnimation = ClipLoopAnimation.NONE,
        audioFadeMs = 140L,
        beatEffect = BeatEffectKind.NONE,
        enableSoundReactive = false,
        textPreset = TextAnimatorPreset.FADE_UP,
    ),
    BEAT_DROP(
        displayName = "Beat Drop",
        subtitle = "1.2s beat montage · Flash & Spin · Cyber Neon",
        targetClipMs = 1_200L,
        trimLongClipsByDefault = true,
        filter = VideoFilterPreset.CYBER_NEON,
        lookIntensity = 0.60f,
        seamTransitions = listOf(ClipTransition.FLASH_ZOOM, ClipTransition.WHIP_RIGHT, ClipTransition.SPIN_CW),
        transitionMs = 220L,
        introInAnimation = ClipInAnimation.POP_IN,
        outroOutAnimation = ClipOutAnimation.FADE_OUT,
        stillLoopAnimation = ClipLoopAnimation.KEN_BURNS,
        audioFadeMs = 100L,
        beatEffect = BeatEffectKind.ZOOM_PULSE,
        enableSoundReactive = true,
        textPreset = TextAnimatorPreset.DROP_IN,
    ),
    VINTAGE_VLOG(
        displayName = "Vintage Vlog",
        subtitle = "2.6s travel rhythm · Retro Film · Typewriter text",
        targetClipMs = 2_600L,
        trimLongClipsByDefault = true,
        filter = VideoFilterPreset.RETRO_FILM,
        lookIntensity = 0.70f,
        seamTransitions = listOf(ClipTransition.FADE_WHITE, ClipTransition.FADE_BLACK),
        transitionMs = 340L,
        introInAnimation = ClipInAnimation.FADE_IN,
        outroOutAnimation = ClipOutAnimation.FADE_OUT,
        stillLoopAnimation = ClipLoopAnimation.KEN_BURNS,
        audioFadeMs = 220L,
        beatEffect = BeatEffectKind.NONE,
        enableSoundReactive = false,
        textPreset = TextAnimatorPreset.TYPEWRITER,
    ),
}

/**
 * User-configurable toggles for [AutoEditEngine].
 */
data class AutoEditOptions(
    val vibe: AutoEditVibe = AutoEditVibe.FAST_REEL,
    val syncToBeats: Boolean = true,
    val trimLongClips: Boolean = vibe.trimLongClipsByDefault,
    val applyTransitions: Boolean = true,
    val applyColorLook: Boolean = true,
    val applyAudioPolish: Boolean = true,
    val autoStyleCaptions: Boolean = true,
) {
    fun sanitized(): AutoEditOptions = copy(
        trimLongClips = trimLongClips && vibe.targetClipMs > 0L,
    )
}

/**
 * Deterministic preview metrics computed before committing Auto-Edit.
 */
data class AutoEditPreviewSummary(
    val clipCountBefore: Int,
    val clipCountAfter: Int,
    val durationBeforeMs: Long,
    val durationAfterMs: Long,
    val transitionsApplied: Int,
    val beatMarkersUsed: Int,
    val styledTextClips: Int,
    val willChange: Boolean,
)

/**
 * Output of [AutoEditEngine.apply], bundling the updated [Project] and summary metrics.
 */
data class AutoEditResult(
    val project: Project,
    val summary: AutoEditPreviewSummary,
)

/**
 * 100% offline, deterministic 1-Tap Auto-Edit engine.
 *
 * Non-destructive guarantees:
 * - Preserves every clip's `faceTrack`, `autoCutout` (including `frozenMatteUri`), `depthBlur`,
 *   `layerStyle`, `trackMatte`, `mask`, `parentLink`, and `schemaVersion = 1` compatibility.
 * - Executes cleanly inside a single undoable project transition so 1-tap Undo reverts everything.
 */
object AutoEditEngine {

    private const val MAX_TRANSITION_RATIO: Double = 0.35
    private const val MIN_TRIM_MARGIN_RATIO: Double = 1.25
    private const val BOOKEND_ANIM_MS: Long = 350L

    fun preview(project: Project, options: AutoEditOptions): AutoEditPreviewSummary {
        var counter = 0
        return apply(project, options) { "auto_preview_${++counter}" }.summary
    }

    fun apply(
        project: Project,
        options: AutoEditOptions,
        idProvider: () -> String,
    ): AutoEditResult {
        val safe = options.sanitized()
        val videoBefore = project.videoClips()
        val durationBefore = TimelineSanitizer.latestClipEndMs(project.tracks)
        if (videoBefore.isEmpty()) {
            return AutoEditResult(
                project = project,
                summary = AutoEditPreviewSummary(
                    clipCountBefore = 0,
                    clipCountAfter = 0,
                    durationBeforeMs = durationBefore,
                    durationAfterMs = durationBefore,
                    transitionsApplied = 0,
                    beatMarkersUsed = 0,
                    styledTextClips = 0,
                    willChange = false,
                ),
            )
        }

        var working = project
        val hasBeats = safe.syncToBeats && working.beatMarkers.isNotEmpty()
        var beatMarkersUsed = 0

        // 1. Beat-first pacing: split or snap cuts to detected beat markers when present.
        if (hasBeats) {
            beatMarkersUsed = working.beatMarkers.size
            if (working.videoClips().size == 1 && working.beatMarkers.size >= 2) {
                working = BeatSyncEngine.autoSplitOnBeats(working, idProvider)
            }
            working = BeatSyncEngine.snapCutsToBeats(working)
            if (safe.vibe.beatEffect != BeatEffectKind.NONE) {
                val upgradedMarkers = working.beatMarkers.map { marker ->
                    if (marker.effect == BeatEffectKind.NONE) {
                        marker.copy(effect = safe.vibe.beatEffect).sanitized()
                    } else {
                        marker
                    }
                }
                working = working.copy(
                    beatMarkers = upgradedMarkers,
                    soundReactiveEnabled = working.soundReactiveEnabled || safe.vibe.enableSoundReactive,
                )
            }
        } else if (safe.trimLongClips && safe.vibe.targetClipMs >= TimelineSanitizer.MIN_CLIP_DURATION_MS) {
            // 2. Smart center-action pacing trim when no beat markers dictate cut points.
            working = applySmartPacingTrim(working, safe.vibe.targetClipMs)
        }

        // 3. Apply transitions, color look, motion bookends, and audio polish across video clips.
        var transitionsApplied = 0
        val videoTrackIdx = working.tracks.indexOfFirst { it.type == TrackType.VIDEO }
        if (videoTrackIdx >= 0) {
            val track = working.tracks[videoTrackIdx]
            val clips = track.clips
            val updatedClips = clips.mapIndexed { idx, clip ->
                val clipDurMs = TimelineSanitizer.effectiveDurationMs(clip).coerceAtLeast(1L)
                val isFirst = idx == 0
                val isLast = idx == clips.lastIndex

                val existingFx = clip.visualEffects ?: ClipVisualEffects()
                var nextFx = existingFx

                if (safe.applyColorLook) {
                    nextFx = nextFx.copy(
                        filter = safe.vibe.filter,
                        lookIntensity = safe.vibe.lookIntensity,
                    )
                }

                if (safe.applyTransitions && !isFirst && safe.vibe.seamTransitions.isNotEmpty()) {
                    val chosen = safe.vibe.seamTransitions[(idx - 1) % safe.vibe.seamTransitions.size]
                    val maxAllowedMs = (clipDurMs.toDouble() * MAX_TRANSITION_RATIO).roundToLong()
                    val clampedTransMs = if (maxAllowedMs < 60L) {
                        0L
                    } else if (chosen == ClipTransition.MORPH_CUT) {
                        safe.vibe.transitionMs
                            .coerceAtMost(maxAllowedMs)
                            .coerceIn(
                                ClipVisualEffects.MIN_MORPH_CUT_MS.coerceAtMost(maxAllowedMs),
                                ClipVisualEffects.MAX_MORPH_CUT_MS,
                            )
                    } else {
                        safe.vibe.transitionMs.coerceAtMost(maxAllowedMs)
                    }
                    if (clampedTransMs >= 60L) {
                        nextFx = nextFx.copy(
                            transitionIn = chosen,
                            fadeInMs = clampedTransMs,
                        )
                        transitionsApplied++
                    }
                }

                val sanitizedFx = nextFx.sanitized(clipDurMs).takeUnless { it.isIdentity }

                // Motion bookends & Ken Burns on stills (preserve existing custom animation if already set).
                val nextAnim = if (clip.animation == null || clip.animation.isIdentity) {
                    val inPreset = if (isFirst) safe.vibe.introInAnimation else ClipInAnimation.NONE
                    val outPreset = if (isLast) safe.vibe.outroOutAnimation else ClipOutAnimation.NONE
                    val loopPreset = if (safe.applyColorLook && clip.isStillImage) safe.vibe.stillLoopAnimation else ClipLoopAnimation.NONE
                    val bookendMs = BOOKEND_ANIM_MS.coerceAtMost((clipDurMs / 3L).coerceAtLeast(100L))
                    ClipAnimationConfig(
                        inPreset = inPreset,
                        inDurationMs = if (inPreset != ClipInAnimation.NONE) bookendMs else 0L,
                        outPreset = outPreset,
                        outDurationMs = if (outPreset != ClipOutAnimation.NONE) bookendMs else 0L,
                        loopPreset = loopPreset,
                    ).sanitized(clipDurMs).takeUnless { it.isIdentity }
                } else {
                    clip.animation
                }

                // Clean audio fade bookends on first/last video clip without overlap.
                val baseFadeIn = TimelineSanitizer.sanitizeAudioFadeMs(clip.audioFadeInMs, clipDurMs)
                val baseFadeOut = TimelineSanitizer.sanitizeAudioFadeMs(clip.audioFadeOutMs, clipDurMs)
                var nextFadeIn = if (safe.applyAudioPolish && isFirst && baseFadeIn == 0L) {
                    TimelineSanitizer.sanitizeAudioFadeMs(safe.vibe.audioFadeMs, clipDurMs)
                } else {
                    baseFadeIn
                }
                var nextFadeOut = if (safe.applyAudioPolish && isLast && baseFadeOut == 0L) {
                    TimelineSanitizer.sanitizeAudioFadeMs(safe.vibe.audioFadeMs, clipDurMs)
                } else {
                    baseFadeOut
                }
                if (nextFadeIn + nextFadeOut > clipDurMs) {
                    val half = clipDurMs / 2L
                    if (nextFadeIn > half && nextFadeOut > half) {
                        nextFadeIn = half
                        nextFadeOut = clipDurMs - half
                    } else if (nextFadeIn > nextFadeOut) {
                        nextFadeIn = (clipDurMs - nextFadeOut).coerceAtLeast(0L)
                    } else {
                        nextFadeOut = (clipDurMs - nextFadeIn).coerceAtLeast(0L)
                    }
                }

                clip.copy(
                    visualEffects = sanitizedFx,
                    animation = nextAnim,
                    audioFadeInMs = nextFadeIn,
                    audioFadeOutMs = nextFadeOut,
                )
            }
            val nextTracks = working.tracks.toMutableList().apply {
                set(videoTrackIdx, track.copy(clips = updatedClips))
            }
            working = working.copy(
                tracks = nextTracks,
                durationMs = TimelineSanitizer.latestClipEndMs(nextTracks),
            )
        }

        // 4. Audio polish on standalone audio tracks (smooth fade-in/out bookends).
        if (safe.applyAudioPolish) {
            val nextTracks = working.tracks.map { track ->
                if (track.type != TrackType.AUDIO || track.clips.isEmpty()) {
                    track
                } else {
                    val polished = track.clips.mapIndexed { idx, clip ->
                        val durMs = TimelineSanitizer.effectiveDurationMs(clip)
                        val fadeIn = if (idx == 0 && clip.audioFadeInMs == 0L) {
                            TimelineSanitizer.sanitizeAudioFadeMs(safe.vibe.audioFadeMs, durMs)
                        } else {
                            clip.audioFadeInMs
                        }
                        val fadeOut = if (idx == track.clips.lastIndex && clip.audioFadeOutMs == 0L) {
                            TimelineSanitizer.sanitizeAudioFadeMs(safe.vibe.audioFadeMs, durMs)
                        } else {
                            clip.audioFadeOutMs
                        }
                        clip.copy(audioFadeInMs = fadeIn, audioFadeOutMs = fadeOut)
                    }
                    track.copy(clips = polished)
                }
            }
            working = working.copy(tracks = nextTracks)
        }

        // 5. Auto-style text clips with matching Pass-A TextRangeAnimator if none is set yet.
        var styledTextClips = 0
        if (safe.autoStyleCaptions && safe.vibe.textPreset != TextAnimatorPreset.NONE) {
            val nextTracks = working.tracks.map { track ->
                if (track.type != TrackType.TEXT || track.clips.isEmpty()) {
                    track
                } else {
                    val styled = track.clips.map { clip ->
                        val curStyle = clip.textStyle ?: TextOverlayStyle()
                        if (curStyle.rangeAnimator == null || !curStyle.rangeAnimator.isActive) {
                            styledTextClips++
                            val animUnit = if (safe.vibe.textPreset == TextAnimatorPreset.TYPEWRITER) {
                                TextAnimatorUnit.CHARACTER
                            } else {
                                TextAnimatorUnit.WORD
                            }
                            val nextStyle = curStyle.copy(
                                rangeAnimator = TextRangeAnimatorConfig(
                                    preset = safe.vibe.textPreset,
                                    unit = animUnit,
                                    staggerMs = if (animUnit == TextAnimatorUnit.CHARACTER) 35L else 85L,
                                    elementDurationMs = if (animUnit == TextAnimatorUnit.CHARACTER) 180L else 280L,
                                ).sanitized(),
                            ).sanitized()
                            clip.copy(textStyle = nextStyle)
                        } else {
                            clip
                        }
                    }
                    track.copy(clips = styled)
                }
            }
            working = working.copy(tracks = nextTracks)
        }

        val finalDuration = TimelineSanitizer.latestClipEndMs(working.tracks)
        working = working.copy(durationMs = finalDuration)
        val clipCountAfter = working.videoClips().size
        return AutoEditResult(
            project = working,
            summary = AutoEditPreviewSummary(
                clipCountBefore = videoBefore.size,
                clipCountAfter = clipCountAfter,
                durationBeforeMs = durationBefore,
                durationAfterMs = finalDuration,
                transitionsApplied = transitionsApplied,
                beatMarkersUsed = beatMarkersUsed,
                styledTextClips = styledTextClips,
                willChange = working != project,
            ),
        )
    }

    /**
     * Trims video clips significantly longer than [targetClipMs] around their center segment
     * (preserving action and avoiding dead lead-in/out tails) without altering short clips.
     */
    private fun applySmartPacingTrim(project: Project, targetClipMs: Long): Project {
        val trackIdx = project.tracks.indexOfFirst { it.type == TrackType.VIDEO }
        if (trackIdx < 0) return project
        val track = project.tracks[trackIdx]
        val thresholdMs = (targetClipMs.toDouble() * MIN_TRIM_MARGIN_RATIO).roundToLong()
        var changed = false
        val trimmed = track.clips.map { clip ->
            val currentDurMs = TimelineSanitizer.effectiveDurationMs(clip)
            if (currentDurMs <= thresholdMs) {
                clip
            } else if (clip.isStillImage) {
                changed = true
                val newDur = targetClipMs.coerceAtLeast(TimelineSanitizer.MIN_CLIP_DURATION_MS)
                clip.copy(
                    durationMs = newDur,
                    trimStartMs = 0L,
                    trimEndMs = newDur,
                    sourceDurationMs = newDur,
                    visualEffects = clip.visualEffects?.sanitized(newDur)?.takeUnless { it.isIdentity },
                    animation = clip.animation?.sanitized(newDur)?.takeUnless { it.isIdentity },
                )
            } else if (TimelineSanitizer.canTrimClip(clip) && clip.speedRamp == SpeedRampPreset.NONE) {
                val trimStart = TimelineSanitizer.effectiveTrimStartMs(clip)
                val trimEnd = TimelineSanitizer.effectiveTrimEndMs(clip)
                val sourceSpan = (trimEnd - trimStart).coerceAtLeast(0L)
                if (sourceSpan <= TimelineSanitizer.MIN_CLIP_DURATION_MS) {
                    clip
                } else {
                    val speed = TimelineSanitizer.effectiveSpeed(clip)
                    val desiredSourceSpan = (targetClipMs.toDouble() * speed.toDouble())
                        .roundToLong()
                        .coerceIn(TimelineSanitizer.MIN_CLIP_DURATION_MS, sourceSpan)
                    if (desiredSourceSpan >= sourceSpan) {
                        clip
                    } else {
                        val centerTrimOffset = ((sourceSpan - desiredSourceSpan) / 2L).coerceAtLeast(0L)
                        val newTrimStart = trimStart + centerTrimOffset
                        val newTrimEnd = (newTrimStart + desiredSourceSpan).coerceAtMost(trimEnd)
                        val newDurMs = SpeedRampEvaluator.scaledDurationMs(
                            (newTrimEnd - newTrimStart).coerceAtLeast(TimelineSanitizer.MIN_CLIP_DURATION_MS),
                            speed,
                            SpeedRampPreset.NONE,
                        )
                        val trimmedTimelineLeadMs = SpeedRampEvaluator.scaledDurationMs(centerTrimOffset, speed, SpeedRampPreset.NONE)
                        val shiftedFx = shiftFaceTrackSamples(clip.visualEffects, trimmedTimelineLeadMs, newDurMs)
                        changed = true
                        clip.copy(
                            durationMs = newDurMs,
                            trimStartMs = newTrimStart,
                            trimEndMs = newTrimEnd,
                            visualEffects = shiftedFx,
                            animation = clip.animation?.sanitized(newDurMs)?.takeUnless { it.isIdentity },
                            audioFadeInMs = TimelineSanitizer.sanitizeAudioFadeMs(clip.audioFadeInMs, newDurMs),
                            audioFadeOutMs = TimelineSanitizer.sanitizeAudioFadeMs(clip.audioFadeOutMs, newDurMs),
                        )
                    }
                }
            } else {
                clip
            }
        }
        if (!changed) return project
        val repositioned = TimelineSanitizer.repositionSequential(trimmed)
        val nextTracks = project.tracks.toMutableList().apply {
            set(trackIdx, track.copy(clips = repositioned))
        }
        return project.copy(
            tracks = nextTracks,
            durationMs = TimelineSanitizer.latestClipEndMs(nextTracks),
        )
    }

    internal fun shiftFaceTrackSamples(
        fx: ClipVisualEffects?,
        trimmedTimelineLeadMs: Long,
        newDurMs: Long,
    ): ClipVisualEffects? {
        if (fx == null) return null
        val ft = fx.faceTrack
        val remappedFx = if (ft != null && ft.hasSamples && trimmedTimelineLeadMs != 0L) {
            val remapped = ft.samples.mapNotNull { s ->
                val shiftedTime = s.timeMs - trimmedTimelineLeadMs
                if (shiftedTime in 0L..newDurMs) s.copy(timeMs = shiftedTime) else null
            }
            fx.copy(faceTrack = if (remapped.isNotEmpty()) ft.copy(samples = remapped).sanitized() else null)
        } else {
            fx
        }
        return remappedFx.sanitized(newDurMs).takeUnless { it.isIdentity }
    }
}
