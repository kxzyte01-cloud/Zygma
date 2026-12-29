package com.projectmediapro.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionCurvesTest {
    @Test fun curvesAreBoundedAndNonLinear() {
        assertEquals(0f, MotionCurves.cubicBezier(0f, 0.16f, 1f, 0.3f, 1f), 0.0001f)
        assertEquals(1f, MotionCurves.cubicBezier(1f, 0.16f, 1f, 0.3f, 1f), 0.0001f)
        assertTrue(MotionCurves.lyricPopIn(0.25f) > 0.6f)
        assertEquals(1f, MotionCurves.spring(1f), 0.0001f)
        assertTrue((1..99).map { MotionCurves.spring(it / 100f) }.any { it > 1.001f })
        assertTrue(MotionCurves.easeOutBack(0.6f) > 1f)
        assertEquals(0.5f, MotionCurves.smoothstep(0.5f), 0.0001f)
    }

    @Test fun cubicBezierSpeedIsFiniteAndPeaksInMiddleForEasyEase() {
        val startSpd = MotionCurves.cubicBezierSpeed(0.02f, 0.33f, 0.0f, 0.67f, 1.0f)
        val midSpd = MotionCurves.cubicBezierSpeed(0.5f, 0.33f, 0.0f, 0.67f, 1.0f)
        val endSpd = MotionCurves.cubicBezierSpeed(0.98f, 0.33f, 0.0f, 0.67f, 1.0f)
        assertTrue(startSpd.isFinite() && midSpd.isFinite() && endSpd.isFinite())
        assertTrue("Easy Ease speed should peak in the middle ($midSpd vs $startSpd/$endSpd)", midSpd > startSpd && midSpd > endSpd)
        assertEquals(0f, MotionCurves.cubicBezierSpeed(Float.NaN, 0.33f, 0f, 0.67f, 1f), 0.0001f)
    }

    @Test fun wiggleNoiseIsDeterministicBoundedAndNonConstant() {
        val a1 = MotionCurves.wiggleNoise(timeSec = 1.25, frequencyHz = 2.5, seed = 101, octaves = 2)
        val a2 = MotionCurves.wiggleNoise(timeSec = 1.25, frequencyHz = 2.5, seed = 101, octaves = 2)
        assertEquals(a1, a2, 0.0f)
        val samples = (0..40).map { step ->
            MotionCurves.wiggleNoise(timeSec = step * 0.1, frequencyHz = 2.0, seed = 77, octaves = 3)
        }
        assertTrue(samples.all { it.isFinite() && it in -1f..1f })
        assertTrue("Wiggle noise must vary across time", samples.max() - samples.min() > 0.25f)
        assertEquals(0f, MotionCurves.wiggleNoise(Double.NaN, 2.0, seed = 1), 0.0001f)
        assertEquals(0f, MotionCurves.wiggleNoise(1.0, 0.0, seed = 1), 0.0001f)
    }

    @Test fun holdEasingStepsOnlyAtEndAndHasZeroSpeed() {
        assertEquals(0f, KeyframeInterpolator.applyEasing(0f, KeyframeEasing.HOLD), 0.0001f)
        assertEquals(0f, KeyframeInterpolator.applyEasing(0.99f, KeyframeEasing.HOLD), 0.0001f)
        assertEquals(1f, KeyframeInterpolator.applyEasing(1f, KeyframeEasing.HOLD), 0.0001f)
        val holdFrame = OverlayKeyframe(easing = KeyframeEasing.HOLD)
        assertEquals(0f, KeyframeInterpolator.evaluateSpeed(0.5f, holdFrame), 0.0001f)
    }

    @Test fun basicCurveHelpersRejectNonFiniteInputs() {
        assertEquals(0f, MotionCurves.smoothstep(Float.NaN), 0.0001f)
        assertEquals(0f, MotionCurves.easeOutCubic(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(0f, MotionCurves.easeInCubic(Float.NEGATIVE_INFINITY), 0.0001f)
        assertEquals(0f, MotionCurves.easeOutBack(Float.NaN), 0.0001f)
        assertTrue(MotionCurves.easeOutBack(0.5f, Float.NaN).isFinite())
    }
}
