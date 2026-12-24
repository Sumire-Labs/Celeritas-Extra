/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.scalingguis;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

public class ScalingGuisCompatTest {

    /** Same public members as ScalingGUIs' CustomScales. */
    public static class Scales {

        public int guiScale;
        public int hudScale;
        public int tooltipScale;

    }

    /** Same public members as ScalingGUIs' ConfigHandler. */
    public static class Handler {

        public static Scales customScales;
        static int[] saved;

        public static void saveConfigs() {
            saved = new int[]{customScales.guiScale, customScales.hudScale, customScales.tooltipScale};
        }

    }

    public static class ChangedHandler {

        public static Scales customScales;

    }

    @Test
    void movesTheHudAndTooltipsWhileTheyEqualTheMainScale() throws ReflectiveOperationException {
        assertArrayEquals(new int[]{2, 2, 2}, change(3, 3, 3, 2));
    }

    @Test
    void keepsScalesThePlayerSetApart() throws ReflectiveOperationException {
        assertArrayEquals(new int[]{4, 2, 4}, change(3, 2, 3, 4));
        assertArrayEquals(new int[]{4, 4, 1}, change(3, 3, 1, 4));
    }

    @Test
    void keepsTheFollowMainScaleValue() throws ReflectiveOperationException {
        assertArrayEquals(new int[]{2, 9, 9}, change(3, 9, 9, 2));
        assertArrayEquals(new int[]{2, 9, 9}, change(9, 9, 9, 2));
    }

    @Test
    void readsTheMainScaleAfterScalingGuisReloadsItsSettings() throws ReflectiveOperationException {
        Handler.customScales = scales(3, 3, 3);
        ScalingGuisCompat compat = new ScalingGuisCompat(Handler.class);
        assertEquals(3, compat.mainScale());
        Handler.customScales = scales(1, 1, 1);
        assertEquals(1, compat.mainScale());
    }

    @Test
    void rejectsAnUnknownLayout() {
        assertThrows(NoSuchMethodException.class, () -> new ScalingGuisCompat(ChangedHandler.class));
    }

    private static int[] change(int gui, int hud, int tooltip, int target) throws ReflectiveOperationException {
        Handler.customScales = scales(gui, hud, tooltip);
        Handler.saved = null;
        new ScalingGuisCompat(Handler.class).setMainScale(target);
        return Handler.saved;
    }

    private static Scales scales(int gui, int hud, int tooltip) {
        Scales scales = new Scales();
        scales.guiScale = gui;
        scales.hudScale = hud;
        scales.tooltipScale = tooltip;
        return scales;
    }

}
