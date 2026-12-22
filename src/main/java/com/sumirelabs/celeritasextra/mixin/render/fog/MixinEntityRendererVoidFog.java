/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.render.fog;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.world.WorldProvider;

/**
 * Suppresses the void fog that darkens the view near and below the world bottom.
 * <p>
 * In 1.12.2 {@code EntityRenderer.updateFogColor} multiplies the camera height by
 * {@link WorldProvider#getVoidFogYFactor()}, and scales the fog color by the square of that product while it is
 * below {@code 1.0}. When void fog is disabled this raises the product to at least {@code 1.0}, so no height darkens
 * the fog. Changing only the factor is not enough: superflat worlds already use a factor of {@code 1.0}, and no factor
 * brightens a camera at or below y = 0.
 * <p>
 * It changes the multiplication itself rather than the local it is stored in. Minecraft's own classes carry no local
 * variable table outside the development environment, and the locals Mixin works out there did not match that store,
 * so the injection failed and {@code EntityRenderer} could not load.
 * <p>
 * Blindness scales the product after this, so it still darkens the fog as in vanilla.
 */
@Mixin(EntityRenderer.class)
public class MixinEntityRendererVoidFog {

    @Definition(id = "getVoidFogYFactor", method = "Lnet/minecraft/world/WorldProvider;getVoidFogYFactor()D")
    @Expression("? * ?.getVoidFogYFactor()")
    @ModifyExpressionValue(method = "updateFogColor(F)V", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double celeritasExtra$clampVoidFog(double voidFogBrightness) {
        if (!CeleritasExtraClientMod.options().detailSettings.voidFog) {
            return Math.max(voidFogBrightness, 1.0D);
        }
        return voidFogBrightness;
    }

}
