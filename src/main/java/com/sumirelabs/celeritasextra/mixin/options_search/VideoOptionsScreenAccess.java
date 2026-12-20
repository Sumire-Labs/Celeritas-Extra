/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.options_search;

import org.embeddedt.embeddium.impl.gui.CeleritasVideoOptionsController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.taumc.celeritas.impl.gui.CeleritasVideoOptionsScreen;

import net.minecraft.client.gui.GuiScreen;

@Mixin(value = CeleritasVideoOptionsScreen.class, remap = false)
public interface VideoOptionsScreenAccess {

    @Accessor("prevScreen")
    GuiScreen celeritasExtra$prevScreen();

    @Accessor("controller")
    CeleritasVideoOptionsController celeritasExtra$controller();

}
