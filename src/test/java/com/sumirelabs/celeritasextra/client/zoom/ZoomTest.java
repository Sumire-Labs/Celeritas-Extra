/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.zoom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoomTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void everyCurveStartsAtZeroEndsAtOneAndNeverTurnsBack() {
        for (ZoomCurve curve : ZoomCurve.values()) {
            assertEquals(0.0, curve.apply(0.0), 1.0E-12, curve.name());
            assertEquals(1.0, curve.apply(1.0), 1.0E-12, curve.name());
            assertEquals(0.0, curve.apply(-0.5), 0.0, curve.name());
            assertEquals(1.0, curve.apply(1.5), 0.0, curve.name());
            double previous = 0.0;
            for (int i = 1; i <= 1000; i++) {
                double value = curve.apply(i / 1000.0);
                assertTrue(value >= previous - 1.0E-12, curve.name() + " turns back at " + i / 1000.0);
                assertTrue(value <= 1.0 + 1.0E-12, curve.name() + " overshoots at " + i / 1000.0);
                previous = value;
            }
        }
    }

    @Test
    void easeOutMirrorsEaseInAndInOutIsHalfWayAtTheMiddle() {
        ZoomCurve[][] pairs = {{ZoomCurve.EASE_IN_SINE, ZoomCurve.EASE_OUT_SINE, ZoomCurve.EASE_IN_OUT_SINE},
            {ZoomCurve.EASE_IN_QUAD, ZoomCurve.EASE_OUT_QUAD, ZoomCurve.EASE_IN_OUT_QUAD},
            {ZoomCurve.EASE_IN_CUBIC, ZoomCurve.EASE_OUT_CUBIC, ZoomCurve.EASE_IN_OUT_CUBIC},
            {ZoomCurve.EASE_IN_EXPO, ZoomCurve.EASE_OUT_EXPO, ZoomCurve.EASE_IN_OUT_EXPO}};
        for (ZoomCurve[] curves : pairs) {
            for (int i = 0; i <= 20; i++) {
                double t = i / 20.0;
                assertEquals(1.0 - curves[0].apply(1.0 - t), curves[1].apply(t), 1.0E-9, curves[1].name());
            }
            assertEquals(0.5, curves[2].apply(0.5), 1.0E-9, curves[2].name());
            assertTrue(curves[0].apply(0.25) < 0.25, curves[0].name() + " starts slowly");
            assertTrue(curves[1].apply(0.25) > 0.25, curves[1].name() + " starts quickly");
        }
    }

    @Test
    void transitionMovesEvenlyOnALogarithmicScaleAndEndsOnTime() {
        var transition = new ZoomTransition();
        assertEquals(1.0, transition.level(0L));
        transition.retarget(4.0, 0L, SECOND, ZoomCurve.LINEAR);
        assertEquals(1.0, transition.level(0L), 1.0E-12);
        // Half the time doubles the view, the other half doubles it again.
        assertEquals(2.0, transition.level(SECOND / 2), 1.0E-9);
        assertFalse(transition.finished(SECOND - 1));
        assertEquals(4.0, transition.level(SECOND));
        assertEquals(4.0, transition.level(5 * SECOND));
        assertTrue(transition.finished(SECOND));
        assertEquals(4.0, transition.target());
    }

    @Test
    void turningBackHalfWayStartsFromTheCurrentLevel() {
        var transition = new ZoomTransition();
        transition.retarget(4.0, 0L, SECOND, ZoomCurve.EASE_OUT_EXPO);
        double halfWay = transition.level(SECOND / 4);
        transition.retarget(1.0, SECOND / 4, SECOND / 2, ZoomCurve.LINEAR);
        assertEquals(halfWay, transition.level(SECOND / 4), 1.0E-12);
        assertTrue(transition.level(SECOND / 2) < halfWay);
        assertEquals(1.0, transition.level(SECOND / 4 + SECOND / 2));
    }

    @Test
    void zeroDurationJumpsAndResetStopsAMove() {
        var transition = new ZoomTransition();
        transition.retarget(6.0, 100L, 0L, ZoomCurve.LINEAR);
        assertEquals(6.0, transition.level(100L));
        transition.retarget(2.0, 200L, SECOND, ZoomCurve.LINEAR);
        transition.reset(1.0);
        assertEquals(1.0, transition.level(300L));
        assertEquals(1.0, transition.target());
        assertTrue(transition.finished(300L));
    }

    @Test
    void mouseWheelZoomsOutNoFurtherThanNoZoom() {
        for (int level = 2; level <= 10; level++) {
            int steps = Zoom.minScrollSteps(level);
            assertTrue(steps < 0, "level " + level);
            assertTrue(level * Math.pow(Zoom.SCROLL_STEP, steps) >= 1.0, "level " + level);
            assertTrue(level * Math.pow(Zoom.SCROLL_STEP, steps - 1) < 1.0, "level " + level);
        }
    }

}
