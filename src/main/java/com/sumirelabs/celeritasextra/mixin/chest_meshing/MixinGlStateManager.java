/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.sumirelabs.celeritasextra.client.chest.ChestRecorder;

import net.minecraft.client.renderer.GlStateManager;

/**
 * Follows the drawing state a recorded chest is drawn in, and notices drawing besides the chest model. The draw
 * calls are hot, so they pass their first argument through rather than taking a callback.
 */
@Mixin(GlStateManager.class)
public class MixinGlStateManager {

    @Inject(method = "enableBlend", at = @At("HEAD"))
    private static void celeritasExtra$blendOn(CallbackInfo ci) {
        ChestRecorder.onBlend(true);
    }

    @Inject(method = "disableBlend", at = @At("HEAD"))
    private static void celeritasExtra$blendOff(CallbackInfo ci) {
        ChestRecorder.onBlend(false);
    }

    @Inject(method = "enableCull", at = @At("HEAD"))
    private static void celeritasExtra$cullOn(CallbackInfo ci) {
        ChestRecorder.onCull(true);
    }

    @Inject(method = "disableCull", at = @At("HEAD"))
    private static void celeritasExtra$cullOff(CallbackInfo ci) {
        ChestRecorder.onCull(false);
    }

    @Inject(method = "color(FFFF)V", at = @At("HEAD"))
    private static void celeritasExtra$colour(float red, float green, float blue, float alpha, CallbackInfo ci) {
        ChestRecorder.onColour(red, green, blue, alpha);
    }

    @ModifyVariable(method = "glBegin", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static int celeritasExtra$begin(int mode) {
        ChestRecorder.onDraw();
        return mode;
    }

    @ModifyVariable(method = "glDrawArrays", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static int celeritasExtra$drawArrays(int mode) {
        ChestRecorder.onDraw();
        return mode;
    }

    @ModifyVariable(method = "callList", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static int celeritasExtra$callList(int list) {
        ChestRecorder.onDraw();
        return list;
    }

}
