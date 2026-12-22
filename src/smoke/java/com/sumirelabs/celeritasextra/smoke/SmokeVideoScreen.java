/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.lang.reflect.Field;
import java.util.List;

import com.sumirelabs.celeritasextra.compat.nothirium.NothiriumOptionsAdapter;
import com.sumirelabs.celeritasextra.mixin.video_settings.GuiVideoSettingsAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The vanilla video screen that Nothirium players get, with the Extra Settings button that the Nothirium adapter adds.
 * Celeritas only replaces the screen behind the options screen's button, so the smoke run can open it directly.
 */
final class SmokeVideoScreen {

    private static boolean registered;
    /** Lays the Done row out as one player's mods did, before the adapter places its button. */
    static boolean crowd;

    private SmokeVideoScreen() {}

    static void register() {
        if (registered)
            return;
        registered = true;
        NothiriumOptionsAdapter.register();
        MinecraftForge.EVENT_BUS.register(new SmokeVideoScreen());
    }

    static void open() {
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen(new GuiVideoSettings(null, mc.gameSettings));
    }

    /** A button to the left of a narrowed Done button, and two small ones after it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void crowdDoneRow(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!crowd || !(event.getGui() instanceof GuiVideoSettings))
            return;
        int width = event.getGui().width;
        int height = event.getGui().height;
        for (GuiButton button : event.getButtonList()) {
            if (button.id == 200) {
                button.x = width / 2 + 5;
                button.width = 100;
            }
        }
        event.getButtonList().add(new GuiButton(9001, width / 2 - 155, height - 27, 150, 20, "Other mod..."));
        event.getButtonList().add(new GuiButton(9002, width / 2 + 105, height - 27, 20, 20, "*"));
        event.getButtonList().add(new GuiButton(9003, width / 2 + 125, height - 27, 30, 20, ""));
    }

    /** Where the button and the option list are on the open screen. */
    static String layout() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (!(screen instanceof GuiVideoSettings))
            return "the video screen is not open";
        GuiSlot list = ((GuiVideoSettingsAccess) screen).celeritasExtra$optionsRowList();
        GuiButton extra = extraButton(screen);
        return "screen " + screen.width + "x" + screen.height + ", list " + list.top + ".." + list.bottom
            + (extra == null ? "" : ", button " + extra.x + "," + extra.y + " " + extra.width + "x" + extra.height);
    }

    /** What is wrong with the button on the open screen: empty when it sits below the list, clear of every button. */
    static String problems() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (!(screen instanceof GuiVideoSettings))
            return "; the video screen is not open";
        GuiButton extra = extraButton(screen);
        if (extra == null)
            return "; no Extra Settings button";
        GuiSlot list = ((GuiVideoSettingsAccess) screen).celeritasExtra$optionsRowList();
        StringBuilder problems = new StringBuilder();
        if (extra.y < list.bottom)
            problems.append("; covers the option list");
        if (list.bottom - list.top < list.slotHeight)
            problems.append("; the list has no room for an option");
        if (extra.y + extra.height > screen.height)
            problems.append("; off the screen");
        for (GuiButton button : buttons(screen)) {
            if (button != extra && button.visible && extra.x < button.x + button.width
                && extra.x + extra.width > button.x && extra.y < button.y + button.height
                && extra.y + extra.height > button.y)
                problems.append("; covers " + button.displayString);
        }
        return problems.toString();
    }

    private static GuiButton extraButton(GuiScreen screen) {
        for (GuiButton button : buttons(screen)) {
            if (button.getClass().getSimpleName().equals("ExtraButton"))
                return button;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<GuiButton> buttons(GuiScreen screen) {
        try {
            Field field = GuiScreen.class.getDeclaredField("buttonList");
            field.setAccessible(true);
            return (List<GuiButton>) field.get(screen);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

}
