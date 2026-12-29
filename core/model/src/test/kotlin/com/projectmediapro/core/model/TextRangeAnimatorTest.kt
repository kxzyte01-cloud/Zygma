package com.projectmediapro.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRangeAnimatorTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `tokenize separates words and characters cleanly while coalescing tail beyond cap`() {
        val wordTokens = TextRangeAnimatorEvaluator.tokenize("Hello  world\nnow", TextAnimatorUnit.WORD)
        assertEquals(3, TextRangeAnimatorEvaluator.countAnimatedTokens(wordTokens))
        val animatedWords = wordTokens.filter { it.animatedIndex >= 0 }.map { "Hello  world\nnow".substring(it.startIndex, it.endIndex) }
        assertEquals(listOf("Hello", "world", "now"), animatedWords)

        val charTokens = TextRangeAnimatorEvaluator.tokenize("A B", TextAnimatorUnit.CHARACTER)
        assertEquals(2, TextRangeAnimatorEvaluator.countAnimatedTokens(charTokens))

        val huge = "a".repeat(10_000)
        val capped = TextRangeAnimatorEvaluator.tokenize(huge, TextAnimatorUnit.CHARACTER, maxAnimatedTokens = 240)
        assertEquals(240, TextRangeAnimatorEvaluator.countAnimatedTokens(capped))
        assertEquals("Tail tokens must coalesce into a single final span", 240, capped.size)
        assertEquals(10_000, capped.last().endIndex)
    }

    @Test
    fun `forward, reverse, and center-out orders stagger token visibility accurately for odd and even counts`() {
        val fwd = TextRangeAnimatorConfig(
            preset = TextAnimatorPreset.FADE_UP,
            unit = TextAnimatorUnit.WORD,
            order = TextAnimatorOrder.FORWARD,
            staggerMs = 100L,
            elementDurationMs = 200L,
        )
        val firstAt50 = TextRangeAnimatorEvaluator.evaluateToken(fwd, 0, 3, elapsedMs = 50L, clipDurationMs = 2_000L)
        val lastAt50 = TextRangeAnimatorEvaluator.evaluateToken(fwd, 2, 3, elapsedMs = 50L, clipDurationMs = 2_000L)
        assertTrue(firstAt50.isVisible)
        assertFalse(lastAt50.isVisible)

        val rev = fwd.copy(order = TextAnimatorOrder.REVERSE)
        val firstRevAt50 = TextRangeAnimatorEvaluator.evaluateToken(rev, 0, 3, elapsedMs = 50L, clipDurationMs = 2_000L)
        val lastRevAt50 = TextRangeAnimatorEvaluator.evaluateToken(rev, 2, 3, elapsedMs = 50L, clipDurationMs = 2_000L)
        assertFalse(firstRevAt50.isVisible)
        assertTrue(lastRevAt50.isVisible)

        // Odd count (3): index 1 starts at 0ms.
        val center = fwd.copy(order = TextAnimatorOrder.CENTER_OUT)
        val midAt50 = TextRangeAnimatorEvaluator.evaluateToken(center, 1, 3, elapsedMs = 50L, clipDurationMs = 2_000L)
        val edgeAt50 = TextRangeAnimatorEvaluator.evaluateToken(center, 0, 3, elapsedMs = 50L, clipDurationMs = 2_000L)
        assertTrue(midAt50.isVisible)
        assertFalse(edgeAt50.isVisible)

        // Even count (4): inner pair (1, 2) must start immediately at rank 0 (visible by 50ms), outer pair (0, 3) later.
        val evenInnerLeft = TextRangeAnimatorEvaluator.evaluateToken(center, 1, 4, elapsedMs = 50L, clipDurationMs = 2_000L)
        val evenInnerRight = TextRangeAnimatorEvaluator.evaluateToken(center, 2, 4, elapsedMs = 50L, clipDurationMs = 2_000L)
        val evenOuter = TextRangeAnimatorEvaluator.evaluateToken(center, 0, 4, elapsedMs = 50L, clipDurationMs = 2_000L)
        assertTrue(evenInnerLeft.isVisible)
        assertTrue(evenInnerRight.isVisible)
        assertFalse(evenOuter.isVisible)
    }

    @Test
    fun `all presets produce finite transforms and complete reveal inside short clips even at 240 tokens`() {
        for (preset in TextAnimatorPreset.entries) {
            if (preset == TextAnimatorPreset.NONE) continue
            val cfg = TextRangeAnimatorConfig(
                preset = preset,
                unit = TextAnimatorUnit.CHARACTER,
                staggerMs = 400L,
                elementDurationMs = 1_500L,
            )
            val mid = TextRangeAnimatorEvaluator.evaluateToken(cfg, animatedIndex = 120, totalAnimatedTokens = 240, elapsedMs = 500L, clipDurationMs = 1_000L)
            val end = TextRangeAnimatorEvaluator.evaluateToken(cfg, animatedIndex = 239, totalAnimatedTokens = 240, elapsedMs = 1_000L, clipDurationMs = 1_000L)
            assertTrue("$preset mid must be finite", mid.opacity.isFinite() && mid.scale.isFinite() && mid.offsetXEm.isFinite() && mid.offsetYEm.isFinite())
            assertTrue("$preset final token must be visible by clip end", end.isVisible)
            if (preset != TextAnimatorPreset.WAVE_BOUNCE) {
                assertEquals("$preset should settle to full opacity at clip end", 1f, end.opacity, 0.01f)
            }
        }
    }

    @Test
    fun `TextOverlayStyle sanitizes inactive animator to null and preserves schema v1 compatibility`() {
        val styleWithNone = TextOverlayStyle(rangeAnimator = TextRangeAnimatorConfig(preset = TextAnimatorPreset.NONE)).sanitized()
        assertNull(styleWithNone.rangeAnimator)

        val styleWithOutOfRange = TextOverlayStyle(
            rangeAnimator = TextRangeAnimatorConfig(
                preset = TextAnimatorPreset.POP_SCALE,
                staggerMs = -50L,
                elementDurationMs = 99_999L,
            ),
        ).sanitized()
        assertEquals(TextRangeAnimatorConfig.MIN_STAGGER_MS, styleWithOutOfRange.rangeAnimator?.staggerMs)
        assertEquals(TextRangeAnimatorConfig.MAX_ELEMENT_DURATION_MS, styleWithOutOfRange.rangeAnimator?.elementDurationMs)

        // Legacy schemaVersion=1 JSON without rangeAnimator field must deserialize cleanly.
        val legacyJson = """{"fontFamily":"SANS","isBold":true,"textSizeFraction":0.06}"""
        val decoded = json.decodeFromString(TextOverlayStyle.serializer(), legacyJson)
        assertNull(decoded.rangeAnimator)
        assertEquals(TextFontFamily.SANS, decoded.fontFamily)
    }

    @Test
    fun `character tokenization keeps combining marks intact and ultra-short clips finish revealing`() {
        val combining = "e\u0301a"
        val tokens = TextRangeAnimatorEvaluator.tokenize(combining, TextAnimatorUnit.CHARACTER)
        assertEquals(2, TextRangeAnimatorEvaluator.countAnimatedTokens(tokens))
        assertEquals("e\u0301", combining.substring(tokens[0].startIndex, tokens[0].endIndex))
        assertEquals("a", combining.substring(tokens[1].startIndex, tokens[1].endIndex))

        val cfg = TextRangeAnimatorConfig(
            preset = TextAnimatorPreset.POP_SCALE,
            unit = TextAnimatorUnit.CHARACTER,
            staggerMs = 400L,
            elementDurationMs = 1500L,
        )
        val lastAtEnd = TextRangeAnimatorEvaluator.evaluateToken(
            config = cfg,
            animatedIndex = 239,
            totalAnimatedTokens = 240,
            elapsedMs = 1L,
            clipDurationMs = 1L,
        )
        assertTrue("Last token must be visible at end of 1ms clip", lastAtEnd.isVisible)
        assertEquals(1f, lastAtEnd.opacity, 1e-4f)
    }
}
