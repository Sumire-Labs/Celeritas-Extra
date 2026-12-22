/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.zoom;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sumirelabs.celeritasextra.client.zoom.Zoom;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.EntityRenderer;

/**
 * Applies the zoom to the camera.
 * <ul>
 *   <li>Divides the field of view after Forge's FOV event, so other mods' changes are zoomed too. The held item
 *       keeps its own field of view unless the zoom is set to include it.</li>
 *   <li>Scales how far the mouse turns the camera, so the view moves on screen as it does unzoomed.</li>
 *   <li>Shrinks the camera's view bobbing, which the zoom would otherwise magnify. The held item's bobbing, drawn by
 *       the same method, is left alone.</li>
 *   <li>Turns on the smooth camera while zoomed when asked, without changing the vanilla setting.</li>
 * </ul>
 */
@Mixin(EntityRenderer.class)
public abstract class MixinEntityRendererZoom {

    /** Set while {@code applyBobbing} moves the camera rather than the held item. */
    @Unique
    private boolean celeritasExtra$cameraBobbing;

    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
    private void celeritasExtra$zoomFov(float partialTicks, boolean useFOVSetting, CallbackInfoReturnable<Float> cir) {
        float fov = cir.getReturnValueF();
        float zoomed = Zoom.fov(fov, useFOVSetting);
        if (zoomed != fov)
            cir.setReturnValue(zoomed);
    }

    /**
     * Scales the mouse turn. Forge turns the player here directly. Cleanroom passes the turn to
     * {@code InputHooks.onMouseTurn}, which fires its {@code MouseTurnEvent} and then turns the player, so the vanilla
     * call is gone. That hook takes the same values, and scaling them before the event lets its listeners see the
     * zoomed turn. Either game has one of the two calls, so the check that the injection landed still holds.
     */
    @WrapOperation(method = "updateCameraAndRender", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;turn(FF)V"),
        @At(value = "INVOKE", remap = false,
            target = "Lcom/cleanroommc/client/input/InputHooks;onMouseTurn(Lnet/minecraft/client/entity/EntityPlayerSP;FF)V")
    })
    private void celeritasExtra$zoomSensitivity(EntityPlayerSP player, float yaw, float pitch,
        Operation<Void> original) {
        float scale = Zoom.sensitivity();
        original.call(player, yaw * scale, pitch * scale);
    }

    @ModifyExpressionValue(method = {"updateRenderer", "updateCameraAndRender"}, at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/settings/GameSettings;smoothCamera:Z"))
    private boolean celeritasExtra$zoomCinematicCamera(boolean smoothCamera) {
        return smoothCamera || Zoom.cinematicCamera();
    }

    @WrapOperation(method = "setupCameraTransform", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/EntityRenderer;applyBobbing(F)V"))
    private void celeritasExtra$markCameraBobbing(EntityRenderer renderer, float partialTicks,
        Operation<Void> original) {
        celeritasExtra$cameraBobbing = true;
        try {
            original.call(renderer, partialTicks);
        } finally {
            celeritasExtra$cameraBobbing = false;
        }
    }

    // The bobbing moves and tilts the camera by amounts that grow with the walk's bob, so scaling each
    // amount scales the whole bob.

    @ModifyArg(method = "applyBobbing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"), index = 0)
    private float celeritasExtra$zoomBobbingX(float x) {
        return celeritasExtra$cameraBobbing ? x * Zoom.bobbing() : x;
    }

    @ModifyArg(method = "applyBobbing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"), index = 1)
    private float celeritasExtra$zoomBobbingY(float y) {
        return celeritasExtra$cameraBobbing ? y * Zoom.bobbing() : y;
    }

    @ModifyArg(method = "applyBobbing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/GlStateManager;rotate(FFFF)V"), index = 0)
    private float celeritasExtra$zoomBobbingTilt(float angle) {
        return celeritasExtra$cameraBobbing ? angle * Zoom.bobbing() : angle;
    }

}
