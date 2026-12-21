/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.TexturedQuad;

/** Reads a model box's quads, which the chest models are baked from. */
@Mixin(ModelBox.class)
public interface ModelBoxAccess {

    @Accessor("quadList")
    TexturedQuad[] celeritasExtra$quadList();

}
