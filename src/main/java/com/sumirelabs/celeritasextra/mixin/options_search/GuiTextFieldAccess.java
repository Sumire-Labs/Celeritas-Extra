/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.options_search;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.GuiTextField;

/** Reads the text field's horizontal scroll, which only Cleanroom exposes publicly. */
@Mixin(GuiTextField.class)
public interface GuiTextFieldAccess {

    @Accessor("lineScrollOffset")
    int celeritasExtra$lineScrollOffset();

}
