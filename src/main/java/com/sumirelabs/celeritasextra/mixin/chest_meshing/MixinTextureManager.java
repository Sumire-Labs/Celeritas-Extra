/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.sumirelabs.celeritasextra.client.chest.ChestRecorder;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

/** Notes the texture a recorded block entity renderer binds. */
@Mixin(TextureManager.class)
public class MixinTextureManager {

    @Inject(method = "bindTexture", at = @At("HEAD"))
    private void celeritasExtra$recordTexture(ResourceLocation resource, CallbackInfo ci) {
        ChestRecorder.onBindTexture(resource);
    }

}
