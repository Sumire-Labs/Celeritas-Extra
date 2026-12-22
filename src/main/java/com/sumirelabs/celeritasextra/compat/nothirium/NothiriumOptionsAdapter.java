/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.nothirium;

import java.util.List;

import com.sumirelabs.celeritasextra.client.gui.Translations;
import com.sumirelabs.celeritasextra.mixin.video_settings.GuiVideoSettingsAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Adds an entry to the vanilla video screen without linking either Sodium-derived GUI. */
public final class NothiriumOptionsAdapter {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;
    /** Vanilla's spacing of button rows, and its gap between the option list and the Done row. */
    private static final int ROW_HEIGHT = 24;
    private static final int LIST_GAP = 5;

    private NothiriumOptionsAdapter() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new NothiriumOptionsAdapter());
    }

    @SubscribeEvent
    public void addButton(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof GuiVideoSettings))
            return;
        List<GuiButton> buttons = event.getButtonList();
        // Use a distinct button type so other mods' numeric IDs cannot trigger our action.
        if (buttons.stream().anyMatch(ExtraButton.class::isInstance))
            return;
        GuiScreen gui = event.getGui();
        GuiSlot list = ((GuiVideoSettingsAccess) gui).celeritasExtra$optionsRowList();
        Placement placement = place(buttons, gui.width, gui.height, list.top, list.bottom, list.slotHeight);
        if (placement == null)
            return;
        if (placement.done != null)
            placement.done.width = placement.width;
        list.bottom = placement.listBottom;
        buttons.add(new ExtraButton(placement.x, placement.y, placement.width));
    }

    /**
     * Finds a row for the button below the option list: the Done row if it has room, otherwise a new row above it
     * taken from the bottom of the list, so the button never covers an option. Other mods' buttons in a row push it
     * one row further up. Only when the list would have no room left for an option does it share the Done button's
     * place.
     */
    static Placement place(List<GuiButton> buttons, int width, int height, int listTop, int listBottom,
        int slotHeight) {
        int x = width / 2 - BUTTON_WIDTH / 2;
        for (int y = height - 27; y - LIST_GAP - listTop >= slotHeight; y -= ROW_HEIGHT) {
            if (!overlaps(buttons, x, y, BUTTON_WIDTH, BUTTON_HEIGHT))
                return new Placement(x, y, BUTTON_WIDTH, Math.min(listBottom, y - LIST_GAP), null);
        }
        GuiButton done = buttons.stream().filter(b -> b.id == 200).findFirst().orElse(null);
        if (done == null)
            return null;
        return new Placement(done.x + done.width / 2 + 2, done.y, Math.max(1, done.width / 2 - 2), listBottom,
            done);
    }

    private static boolean overlaps(List<GuiButton> buttons, int x, int y, int width, int height) {
        return buttons.stream().anyMatch(b -> b.visible && x < b.x + b.width && x + width > b.x
            && y < b.y + b.height && y + height > b.y);
    }

    /** Where the button goes, where the option list now ends, and the Done button it shares a place with, if any. */
    static final class Placement {

        final int x;
        final int y;
        final int width;
        final int listBottom;
        final GuiButton done;

        Placement(int x, int y, int width, int listBottom, GuiButton done) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.listBottom = listBottom;
            this.done = done;
        }

    }

    @SubscribeEvent
    public void openSettings(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!(event.getGui() instanceof GuiVideoSettings) || !(event.getButton() instanceof ExtraButton))
            return;
        event.setCanceled(true);
        Minecraft.getMinecraft().gameSettings.saveOptions();
        Minecraft.getMinecraft().displayGuiScreen(new VanillaExtraOptionsScreen(event.getGui()));
    }

    private static final class ExtraButton extends GuiButton {

        private ExtraButton(int x, int y, int width) {
            super(-1, x, y, width, 20, Translations.format("celeritasextra.gui.extra_settings"));
        }

    }

}
