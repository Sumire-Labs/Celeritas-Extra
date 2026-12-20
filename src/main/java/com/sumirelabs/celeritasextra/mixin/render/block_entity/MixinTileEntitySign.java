/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.render.block_entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.sumirelabs.celeritasextra.client.SignTextCache;

import net.minecraft.tileentity.TileEntitySign;

/** Gives every sign its own text cache, created on the first render. */
@Mixin(TileEntitySign.class)
public class MixinTileEntitySign implements SignTextCache.Holder {

    @Unique private SignTextCache celeritasExtra$textCache;

    @Override
    public SignTextCache celeritasExtra$signTextCache() {
        if (celeritasExtra$textCache == null)
            celeritasExtra$textCache = new SignTextCache(((TileEntitySign) (Object) this).signText.length);
        return celeritasExtra$textCache;
    }

}
