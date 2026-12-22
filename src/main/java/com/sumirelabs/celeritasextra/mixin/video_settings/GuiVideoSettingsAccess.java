/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.video_settings;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiVideoSettings;

/** Reads the vanilla video screen's option list, so the Extra Settings button can take a row from under it. */
@Mixin(GuiVideoSettings.class)
public interface GuiVideoSettingsAccess {

    @Accessor("optionsRowList")
    GuiListExtended celeritasExtra$optionsRowList();

}
