/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.tileentity.TileEntityChestRenderer;

/** Reads whether the chest renderer uses its Christmas textures, so the baked chests match. */
@Mixin(TileEntityChestRenderer.class)
public interface TileEntityChestRendererAccess {

    @Accessor("isChristmas")
    boolean celeritasExtra$isChristmas();

}
