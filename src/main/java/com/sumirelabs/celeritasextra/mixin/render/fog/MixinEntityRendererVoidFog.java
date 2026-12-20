/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.render.fog;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;

import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.world.WorldProvider;

/**
 * Suppresses the void fog that darkens the view near and below the world bottom.
 * <p>
 * In 1.12.2 {@code EntityRenderer.updateFogColor} stores the camera height multiplied by
 * {@link WorldProvider#getVoidFogYFactor()} in a local, and scales the fog color by its square while
 * that value is below {@code 1.0}. When void fog is disabled this raises the stored value to at least
 * {@code 1.0}, so no height darkens the fog. Changing only the factor is not enough: superflat worlds
 * already use a factor of {@code 1.0}, and no factor brightens a camera at or below y = 0.
 * <p>
 * Blindness scales the same local after this store, so it still darkens the fog as in vanilla.
 */
@Mixin(EntityRenderer.class)
public class MixinEntityRendererVoidFog {

    @ModifyVariable(method = "updateFogColor(F)V", slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;getVoidFogYFactor()D")), at = @At(value = "STORE", ordinal = 0), ordinal = 0)
    private double celeritasExtra$clampVoidFog(double voidFogBrightness) {
        if (!CeleritasExtraClientMod.options().detailSettings.voidFog) {
            return Math.max(voidFogBrightness, 1.0D);
        }
        return voidFogBrightness;
    }

}
