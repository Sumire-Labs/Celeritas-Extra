/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.celeritas;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.taumc.celeritas.impl.render.terrain.compile.task.ChunkBuilderMeshingTask;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.sumirelabs.celeritasextra.client.chest.ChestMeshing;
import com.sumirelabs.celeritasextra.client.chest.ModdedChests;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;

/**
 * Leaves a chest claimed for the terrain out of the section's block entity list. The section's block loop then
 * meshes the chest's block, and the mesh and the list are uploaded together.
 */
@Mixin(value = ChunkBuilderMeshingTask.class, remap = false)
public class MixinChunkBuilderMeshingTask {

    @WrapOperation(method = "execute(Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildContext;Lorg/embeddedt/embeddium/impl/util/task/CancellationToken;)Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildOutput;", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/tileentity/TileEntityRendererDispatcher;getRenderer(Lnet/minecraft/tileentity/TileEntity;)Lnet/minecraft/client/renderer/tileentity/TileEntitySpecialRenderer;", remap = true))
    private TileEntitySpecialRenderer<?> celeritasExtra$meshClosedChest(TileEntityRendererDispatcher dispatcher,
        TileEntity tile, Operation<TileEntitySpecialRenderer<?>> original, @Local IBlockState state) {
        TileEntitySpecialRenderer<?> renderer = original.call(dispatcher, tile);
        // Both claims run for every block entity, so each thread's claim always belongs to the block it meshes.
        boolean vanilla = ChestMeshing.claim(tile, state, renderer);
        boolean modded = ModdedChests.claim(tile);
        return vanilla || modded ? null : renderer;
    }

}
