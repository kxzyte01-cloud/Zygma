package com.projectmediapro.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoEditEngineTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    private fun sampleProject(
        videoClips: List<Clip>,
        beats: List<BeatMarker> = emptyList(),
        textClips: List<Clip> = emptyList(),
        audioClips: List<Clip> = emptyList(),
    ): Project {
        val tracks = buildList {
            add(Track(id = "t_video", type = TrackType.VIDEO, clips = videoClips))
            if (textClips.isNotEmpty()) add(Track(id = "t_text", type = TrackType.TEXT, clips = textClips))
            if (audioClips.isNotEmpty()) add(Track(id = "t_audio", type = TrackType.AUDIO, clips = audioClips))
        }
        return Project(
            id = "proj_auto",
            title = "Auto Edit Test",
            tracks = tracks,
            beatMarkers = beats,
            durationMs = TimelineSanitizer.latestClipEndMs(tracks),
        )
    }

    @Test
    fun `empty video project is a safe no-op`() {
        val empty = sampleProject(videoClips = emptyList())
        val result = AutoEditEngine.apply(empty, AutoEditOptions()) { "id_1" }
        assertEquals(empty, result.project)
        assertFalse(result.summary.willChange)
        assertEquals(0, result.summary.clipCountAfter)
    }

    @Test
    fun `fast reel trims long clips applies transitions color look and styles text`() {
        val v1 = Clip(id = "v1", mediaUri = "a.mp4", startTimeMs = 0L, durationMs = 5_000L, sourceDurationMs = 5_000L, trimStartMs = 0L, trimEndMs = 5_000L)
        val v2 = Clip(id = "v2", mediaUri = "b.mp4", startTimeMs = 5_000L, durationMs = 4_000L, sourceDurationMs = 4_000L, trimStartMs = 0L, trimEndMs = 4_000L)
        val t1 = Clip(id = "txt1", mediaUri = "", startTimeMs = 0L, durationMs = 2_000L, textContent = "Chase the light")
        val proj = sampleProject(videoClips = listOf(v1, v2), textClips = listOf(t1))

        val preview = AutoEditEngine.preview(proj, AutoEditOptions(vibe = AutoEditVibe.FAST_REEL))
        val applied = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.FAST_REEL)) { "gen_1" }

        assertEquals(preview, applied.summary)
        assertTrue(applied.summary.willChange)
        assertEquals(1, applied.summary.transitionsApplied)
        assertEquals(1, applied.summary.styledTextClips)
        assertTrue("Long clips should trim shorter", applied.summary.durationAfterMs < applied.summary.durationBeforeMs)

        val outClips = applied.project.videoClips()
        assertEquals(2, outClips.size)
        assertEquals(AutoEditVibe.FAST_REEL.targetClipMs, outClips[0].durationMs)
        assertEquals(AutoEditVibe.FAST_REEL.targetClipMs, outClips[1].durationMs)
        assertEquals(VideoFilterPreset.VIVID, outClips[0].visualEffects?.filter)
        assertEquals(ClipTransition.ZOOM_IN, outClips[1].visualEffects?.transitionIn)
        assertTrue((outClips[0].audioFadeInMs) > 0L)
        assertTrue((outClips[1].audioFadeOutMs) > 0L)

        val styledText = applied.project.textClips().first()
        assertEquals(TextAnimatorPreset.POP_SCALE, styledText.textStyle?.rangeAnimator?.preset)
    }

    @Test
    fun `beat drop splits single long clip on beats and enables sound reactive`() {
        val v1 = Clip(id = "v1", mediaUri = "montage.mp4", startTimeMs = 0L, durationMs = 6_000L, sourceDurationMs = 6_000L, trimStartMs = 0L, trimEndMs = 6_000L)
        val beats = listOf(
            BeatMarker(id = "b1", timeMs = 1_500L),
            BeatMarker(id = "b2", timeMs = 3_000L),
            BeatMarker(id = "b3", timeMs = 4_500L),
        )
        val proj = sampleProject(videoClips = listOf(v1), beats = beats)
        var seq = 0
        val res = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.BEAT_DROP, syncToBeats = true)) { "split_${++seq}" }

        assertEquals(4, res.project.videoClips().size)
        assertEquals(3, res.summary.transitionsApplied)
        assertEquals(3, res.summary.beatMarkersUsed)
        assertTrue(res.project.soundReactiveEnabled)
        assertTrue(res.project.beatMarkers.all { it.effect == BeatEffectKind.ZOOM_PULSE })
    }

    @Test
    fun `non-destructive guarantee preserves frozen matte faceTrack layerStyle and schema v1`() {
        val existingCutout = AutoCutoutConfig(enabled = true, frozenMatteUri = "proj_auto/v1_roto.zmat", frozenMatteRevision = 2L)
        val existingFace = FaceTrackConfig(
            samples = listOf(FaceTrackSample(timeMs = 500L, centerX = 0.5f, centerY = 0.4f, radiusX = 0.12f, radiusY = 0.15f)),
            autoBlurEnabled = true,
        )
        val existingLayer = LayerStyleConfig(enabled = true, strokeWidthPx = 4f)
        val v1 = Clip(
            id = "v1",
            mediaUri = "a.mp4",
            startTimeMs = 0L,
            durationMs = 2_000L,
            sourceDurationMs = 2_000L,
            trimStartMs = 0L,
            trimEndMs = 2_000L,
            visualEffects = ClipVisualEffects(
                autoCutout = existingCutout,
                faceTrack = existingFace,
                layerStyle = existingLayer,
            ),
        )
        val proj = sampleProject(videoClips = listOf(v1))
        val res = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.TALKING_HEAD)) { "id_x" }
        val outFx = res.project.videoClips().first().visualEffects
        assertNotNull(outFx)
        assertEquals(existingCutout.frozenMatteUri, outFx?.autoCutout?.frozenMatteUri)
        assertEquals(existingFace.samples.size, outFx?.faceTrack?.samples?.size)
        assertEquals(existingLayer.strokeWidthPx, outFx?.layerStyle?.strokeWidthPx ?: 0f, 1e-4f)
        assertEquals(VideoFilterPreset.WARM, outFx?.filter)

        // Verify schemaVersion = 1 JSON round-trip.
        val encoded = json.encodeToString(Project.serializer(), res.project)
        val decoded = json.decodeFromString(Project.serializer(), encoded)
        assertEquals(res.project.videoClips().size, decoded.videoClips().size)
        assertEquals(existingCutout.frozenMatteUri, decoded.videoClips().first().visualEffects?.autoCutout?.frozenMatteUri)
    }

    @Test
    fun `short clips never produce inverted or oversized transitions`() {
        val s1 = Clip(id = "s1", mediaUri = "a.mp4", startTimeMs = 0L, durationMs = 250L, sourceDurationMs = 250L, trimStartMs = 0L, trimEndMs = 250L)
        val s2 = Clip(id = "s2", mediaUri = "b.mp4", startTimeMs = 250L, durationMs = 250L, sourceDurationMs = 250L, trimStartMs = 0L, trimEndMs = 250L)
        val proj = sampleProject(videoClips = listOf(s1, s2))
        val res = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.CINEMATIC)) { "id_s" }
        val second = res.project.videoClips()[1]
        assertEquals(250L, second.durationMs)
        assertTrue("Transition must stay <= 35% of clip duration", (second.visualEffects?.fadeInMs ?: 0L) <= 90L)
    }

    @Test
    fun `smart pacing trim repositions sequential clips with zero timeline gaps`() {
        val v1 = Clip(id = "v1", mediaUri = "a.mp4", startTimeMs = 0L, durationMs = 5_000L, sourceDurationMs = 5_000L, trimStartMs = 0L, trimEndMs = 5_000L)
        val v2 = Clip(id = "v2", mediaUri = "b.mp4", startTimeMs = 5_000L, durationMs = 4_000L, sourceDurationMs = 4_000L, trimStartMs = 0L, trimEndMs = 4_000L)
        val proj = sampleProject(videoClips = listOf(v1, v2))
        val res = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.FAST_REEL, trimLongClips = true)) { "id_g" }
        val clips = res.project.videoClips()
        assertEquals(2, clips.size)
        assertEquals(0L, clips[0].startTimeMs)
        assertEquals(clips[0].durationMs, clips[1].startTimeMs)
        assertEquals(clips[0].durationMs + clips[1].durationMs, res.project.durationMs)
    }

    @Test
    fun `slow motion clip with sub-500ms source span does not throw on trim`() {
        val slow = Clip(
            id = "slow1",
            mediaUri = "slow.mp4",
            startTimeMs = 0L,
            durationMs = 4_000L,
            sourceDurationMs = 1_000L,
            trimStartMs = 0L,
            trimEndMs = 400L,
            playbackSpeed = 0.1f,
        )
        val proj = sampleProject(videoClips = listOf(slow))
        val res = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.FAST_REEL, trimLongClips = true)) { "id_sm" }
        assertEquals(1, res.project.videoClips().size)
        assertEquals(400L, res.project.videoClips().first().trimEndMs)
    }

    @Test
    fun `audio fade polish never produces overlapping fadeIn and fadeOut`() {
        val shortClip = Clip(
            id = "a1",
            mediaUri = "a.mp4",
            startTimeMs = 0L,
            durationMs = 500L,
            sourceDurationMs = 500L,
            trimStartMs = 0L,
            trimEndMs = 500L,
            audioFadeInMs = 400L,
            audioFadeOutMs = 0L,
        )
        val proj = sampleProject(videoClips = listOf(shortClip))
        val res = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.FAST_REEL, applyAudioPolish = true)) { "id_af" }
        val out = res.project.videoClips().first()
        assertTrue(
            "Fade in + fade out must not exceed clip duration",
            out.audioFadeInMs + out.audioFadeOutMs <= out.durationMs,
        )
    }

    @Test
    fun `disabling applyColorLook skips still image Ken Burns motion`() {
        val img = Clip(
            id = "img1",
            mediaUri = "photo.jpg",
            startTimeMs = 0L,
            durationMs = 2_000L,
            sourceDurationMs = 2_000L,
            trimStartMs = 0L,
            trimEndMs = 2_000L,
            isStillImage = true,
        )
        val proj = sampleProject(videoClips = listOf(img))
        val res = AutoEditEngine.apply(proj, AutoEditOptions(vibe = AutoEditVibe.CINEMATIC, applyColorLook = false)) { "id_img" }
        val anim = res.project.videoClips().first().animation
        assertEquals(ClipLoopAnimation.NONE, anim?.loopPreset ?: ClipLoopAnimation.NONE)
    }
}
