/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.zoom;

import org.lwjgl.input.Keyboard;

import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions;
import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions.ZoomKeyMode;
import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions.ZoomSettings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The zoom key: narrows the field of view while it is held or toggled on, eases in and out, zooms further with the
 * mouse wheel, and tells the camera how far it is zoomed so it can slow the mouse and the view bobbing to match.
 * <p>
 * The key is read once per client tick. The zoom level is sampled once at the start of each frame, so every
 * projection drawn in a frame uses the same level.
 */
@Mod.EventBusSubscriber(Side.CLIENT)
@SideOnly(Side.CLIENT)
public final class Zoom {

    /** Each notch of the mouse wheel zooms in or out by this factor. */
    static final double SCROLL_STEP = 1.25;
    /** The furthest the mouse wheel zooms in, in notches past the zoom level. */
    public static final int MAX_SCROLL_STEPS = 10;

    private static final ZoomTransition TRANSITION = new ZoomTransition();
    private static KeyBinding key;
    private static boolean keyWasDown;
    private static boolean engaged;
    private static int scrollSteps;
    private static double level = 1.0;

    private Zoom() {}

    /** Registers the zoom key, by default C as in OptiFine, under the Celeritas Extra category of the controls. */
    public static void registerKey() {
        if (key != null)
            return;
        key = new KeyBinding("key.celeritasextra.zoom", KeyConflictContext.IN_GAME, Keyboard.KEY_C,
            "key.categories.celeritasextra");
        ClientRegistry.registerKeyBinding(key);
    }

    /** The zoom key, or {@code null} before the client initialized. */
    public static KeyBinding key() {
        return key;
    }

    /** Whether the zoom key is held, or toggled on. */
    public static boolean engaged() {
        return engaged;
    }

    /** How far the view is zoomed in this frame, as a divisor of the field of view; {@code 1} is no zoom. */
    public static double level() {
        return level;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || key == null)
            return;
        Minecraft mc = Minecraft.getMinecraft();
        int presses = 0;
        while (key.isPressed())
            presses++;
        // Forge counts a press for only one of the bindings that share a key, and C is also the vanilla toolbar
        // activator's key, which comes first. Every binding sharing the key is held down, though, so a press also
        // shows as the key going down.
        boolean down = key.isKeyDown();
        boolean pressed = presses > 0 || down && !keyWasDown;
        keyWasDown = down;
        if (mc.world == null || mc.player == null) {
            engaged = false;
            scrollSteps = 0;
            TRANSITION.reset(1.0);
            level = 1.0;
            return;
        }
        ZoomSettings settings = settings();
        boolean wanted;
        if (!settings.zoom)
            wanted = false;
        else if (settings.keyMode == ZoomKeyMode.TOGGLE)
            wanted = engaged ^ pressed;
        else
            wanted = down;
        if (wanted != engaged) {
            engaged = wanted;
            scrollSteps = 0;
        }
        update(settings, System.nanoTime());
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START)
            level = TRANSITION.level(System.nanoTime());
    }

    /** While zoomed, the mouse wheel zooms instead of changing the selected hotbar slot. */
    @SubscribeEvent
    public static void onMouse(MouseEvent event) {
        // A wheel event that also carries a button press still has to reach the game, as does any scroll in a screen.
        if (event.getDwheel() == 0 || event.getButton() != -1 || Minecraft.getMinecraft().currentScreen != null)
            return;
        if (scroll(Integer.signum(event.getDwheel())))
            event.setCanceled(true);
    }

    /**
     * Zooms one notch further in ({@code 1}) or out ({@code -1}) while zoomed.
     *
     * @return whether the scroll belongs to the zoom, even at its limits, rather than to the hotbar
     */
    public static boolean scroll(int direction) {
        ZoomSettings settings = settings();
        if (!engaged || !settings.scrollZoom || direction == 0)
            return false;
        int steps = MathHelper.clamp(scrollSteps + Integer.signum(direction), minScrollSteps(settings.level),
            MAX_SCROLL_STEPS);
        if (steps != scrollSteps) {
            scrollSteps = steps;
            update(settings, System.nanoTime());
        }
        return true;
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGameOverlayEvent.Pre event) {
        if (event.getType() == RenderGameOverlayEvent.ElementType.ALL && engaged && settings().hideHud)
            event.setCanceled(true);
    }

    /**
     * Narrows a field of view by the zoom.
     *
     * @param fov   the field of view the game would use, in degrees
     * @param world {@code true} for the world, {@code false} for the held item
     * @return the field of view to draw with
     */
    public static float fov(float fov, boolean world) {
        if (level <= 1.0 || !world && !settings().zoomHand)
            return fov;
        return (float) (fov / level);
    }

    /** The factor to turn the camera by for a mouse movement, so the view moves on screen as it does unzoomed. */
    public static float sensitivity() {
        int share = settings().relativeSensitivity;
        if (level <= 1.0 || share <= 0)
            return 1.0F;
        return (float) (1.0 / (1.0 + (level - 1.0) * share / 100.0));
    }

    /** The factor to scale the camera's view bobbing by, so it does not grow with the zoom. */
    public static float bobbing() {
        return level > 1.0 && settings().relativeViewBobbing ? (float) (1.0 / level) : 1.0F;
    }

    /** Whether the camera should move smoothly, as with the vanilla cinematic camera. */
    public static boolean cinematicCamera() {
        return (engaged || level > 1.0) && settings().cinematicCamera;
    }

    /** Moves towards the level the key and the mouse wheel ask for, if that changed. */
    private static void update(ZoomSettings settings, long now) {
        double target = engaged ? settings.level * Math.pow(SCROLL_STEP, scrollSteps) : 1.0;
        if (target == TRANSITION.target())
            return;
        boolean in = target > TRANSITION.level(now);
        int millis = in ? settings.zoomInTime : settings.zoomOutTime;
        TRANSITION.retarget(target, now, millis * 1_000_000L, in ? settings.zoomInCurve : settings.zoomOutCurve);
    }

    /** The furthest the mouse wheel zooms out, in notches below the zoom level, without going past no zoom. */
    static int minScrollSteps(int zoomLevel) {
        return -(int) Math.floor(Math.log(zoomLevel) / Math.log(SCROLL_STEP) + 1.0E-9);
    }

    private static ZoomSettings settings() {
        CeleritasExtraGameOptions options = CeleritasExtraClientMod.options();
        return options.zoomSettings;
    }

}
