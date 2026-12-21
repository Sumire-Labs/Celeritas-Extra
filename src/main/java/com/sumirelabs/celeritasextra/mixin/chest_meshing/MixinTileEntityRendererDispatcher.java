/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sumirelabs.celeritasextra.client.chest.ChestRecorder;

import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;

/** Records a block entity renderer's call when chest meshing wants to learn how it draws. */
@Mixin(TileEntityRendererDispatcher.class)
public class MixinTileEntityRendererDispatcher {

    @WrapOperation(method = "render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/tileentity/TileEntitySpecialRenderer;render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V"))
    private void celeritasExtra$recordChest(TileEntitySpecialRenderer<TileEntity> renderer, TileEntity tile, double x,
        double y, double z, float partialTicks, int destroyStage, float alpha, Operation<Void> original) {
        if (!ChestRecorder.begin(tile, renderer, x, y, z, destroyStage)) {
            original.call(renderer, tile, x, y, z, partialTicks, destroyStage, alpha);
            return;
        }
        try {
            original.call(renderer, tile, x, y, z, partialTicks, destroyStage, alpha);
        } finally {
            ChestRecorder.end();
        }
    }

}
