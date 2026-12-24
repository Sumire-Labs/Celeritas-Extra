/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.scalingguis;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.fml.common.Loader;

/**
 * Reads and changes the scales that ScalingGUIs keeps in its own file.
 * <p>
 * ScalingGUIs writes them over the vanilla GUI scale whenever a screen opens and on every tick without one, so a
 * change to the vanilla setting alone is undone at once. Its own button is only on the vanilla video settings screen,
 * which Celeritas and Pintonium replace. Actinium offers that button itself.
 */
public final class ScalingGuisCompat {

    private static final String MOD_ID = "scalingguis";
    /** ScalingGUIs' HUD and tooltip value for "same as the main GUI scale". */
    private static final int FOLLOW_MAIN = 9;

    private final Field scales;
    private final Field gui;
    private final Field hud;
    private final Field tooltip;
    private final Method save;

    ScalingGuisCompat(Class<?> configHandler) throws ReflectiveOperationException {
        this.scales = configHandler.getField("customScales");
        this.gui = this.scales.getType().getField("guiScale");
        this.hud = this.scales.getType().getField("hudScale");
        this.tooltip = this.scales.getType().getField("tooltipScale");
        this.save = configHandler.getMethod("saveConfigs");
    }

    /** Returns null without ScalingGUIs, or when its settings are not laid out as expected. */
    public static ScalingGuisCompat find() {
        if (!Loader.isModLoaded(MOD_ID))
            return null;
        try {
            return new ScalingGuisCompat(Class.forName("spazley.scalingguis.handlers.ConfigHandler"));
        } catch (ReflectiveOperationException | LinkageError unsupported) {
            CeleritasExtraMod.LOGGER.warn("Unsupported ScalingGUIs version; change the GUI scale in its own settings",
                unsupported);
            return null;
        }
    }

    public int mainScale() {
        try {
            return this.gui.getInt(this.scales.get(null));
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Cannot read the ScalingGUIs scale", failure);
        }
    }

    /** Changes the scale for the renderer's own GUI Scale option, and lays the open screen out again. */
    public void apply(GameSettings settings, int scale) {
        // Resizing reopens the screen, where ScalingGUIs applies its own scale, so change that one first.
        setMainScale(scale);
        settings.guiScale = scale;
        Minecraft mc = Minecraft.getMinecraft();
        mc.resize(mc.displayWidth, mc.displayHeight);
    }

    /**
     * Changes and saves the main scale. ScalingGUIs starts with the HUD and tooltip scales equal to the main one, so
     * those move along while they are still equal. A HUD or tooltip scale the player set apart is kept.
     */
    public void setMainScale(int scale) {
        try {
            Object current = this.scales.get(null);
            int previous = this.gui.getInt(current);
            this.gui.setInt(current, scale);
            for (Field other : new Field[]{this.hud, this.tooltip}) {
                int value = other.getInt(current);
                if (value == previous && value != FOLLOW_MAIN)
                    other.setInt(current, scale);
            }
            this.save.invoke(null);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot change the ScalingGUIs scale", failure);
        }
    }

}
