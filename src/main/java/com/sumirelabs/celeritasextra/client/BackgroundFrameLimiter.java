/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import org.lwjgl.opengl.Display;

import com.sumirelabs.celeritasextra.compat.window.WindowCompat;

import net.minecraft.client.Minecraft;

/** Limits drawing without dropping the 20 Hz client tick/network processing cadence. */
public final class BackgroundFrameLimiter {

    private static final FrameSchedule SCHEDULE = new FrameSchedule();
    private static boolean renderFrame = true;
    private static int frameLimit;

    private BackgroundFrameLimiter() {}

    public static int currentLimit() {
        var settings = CeleritasExtraClientMod.options().extraSettings;
        if (!Display.isCreated())
            return 0;
        Minecraft mc = Minecraft.getMinecraft();
        boolean menu = mc.world == null && mc.currentScreen != null;
        int inactive = settings.inactiveFpsLimit, minimized = settings.minimizedFpsLimit;
        // Without a background limit the window state cannot change the result, so it is not queried.
        int requested = inactive > 0 || minimized > 0
            ? selectLimit(Display.isActive(), WindowCompat.isVisible(), inactive, minimized)
            : 0;
        int menuLimit = settings.menuFpsLimit;
        requested = combineMenuLimit(requested, menu, menuLimit);
        int nativeLimit = menu ? 30 : mc.gameSettings.limitFramerate;
        int normal = normalLimit(nativeLimit, menu, menuLimit);
        return requested > 0 ? Math.min(normal, requested) : 0;
    }

    public static int normalLimit(int vanilla, boolean menu, int menuLimit) {
        return menu && menuLimit > 0 ? menuLimit : vanilla;
    }

    public static int combineMenuLimit(int background, boolean menu, int menuLimit) {
        if (!menu || menuLimit == 0)
            return background;
        return background > 0 ? Math.min(background, menuLimit) : menuLimit;
    }

    public static int currentNormalLimit(int vanilla) {
        Minecraft mc = Minecraft.getMinecraft();
        return normalLimit(vanilla, mc.world == null && mc.currentScreen != null,
            CeleritasExtraClientMod.options().extraSettings.menuFpsLimit);
    }

    public static int selectLimit(boolean active, boolean visible, int inactive, int minimized) {
        // Minimized takes precedence. A disabled minimized limit inherits the unfocused limit.
        return !visible && minimized > 0 ? minimized : !active || !visible ? inactive : 0;
    }

    public static int loopLimit(int vanilla, int requested) {
        return requested > 0 ? Math.max(20, Math.min(vanilla, requested)) : vanilla;
    }

    public static void beginFrame(long now) {
        frameLimit = currentLimit();
        renderFrame = SCHEDULE.allow(now, frameLimit);
    }

    /** The limit chosen when the current frame began; the game loop asks for it several times per frame. */
    public static int frameLimit() {
        return frameLimit;
    }

    public static boolean shouldRender() {
        return renderFrame;
    }

    public static final class FrameSchedule {

        private long nextDraw;
        private int previousLimit;
        private boolean scheduled;

        public boolean allow(long now, int limit) {
            boolean changed = limit != previousLimit;
            previousLimit = limit;
            if (limit <= 0 || limit >= 20) {
                scheduled = false;
                return true;
            }
            long interval = 1_000_000_000L / limit;
            if (changed || !scheduled) {
                scheduled = true;
                nextDraw = now + interval;
                return true;
            }
            if (now - nextDraw < 0)
                return false;
            // Keep fractional-loop time instead of rounding every interval up to a full loop.
            nextDraw += interval;
            // A stall should start a fresh schedule, without a burst of catch-up frames.
            if (now - nextDraw >= 0)
                nextDraw = now + interval;
            return true;
        }

    }

}
