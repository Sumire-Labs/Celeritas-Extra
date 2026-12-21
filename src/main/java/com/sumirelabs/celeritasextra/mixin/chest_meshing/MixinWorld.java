/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.sumirelabs.celeritasextra.client.chest.ModdedChests;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Takes a meshed modded chest back to its renderer when its lid may move or the blocks around it change. */
@Mixin(World.class)
public abstract class MixinWorld {

    @Shadow @Final public boolean isRemote;

    @Inject(method = "addBlockEvent", at = @At("HEAD"))
    private void celeritasExtra$chestEvent(BlockPos pos, Block block, int id, int param, CallbackInfo ci) {
        if (isRemote)
            ModdedChests.onBlockEvent((World) (Object) this, pos);
    }

    @Inject(method = "notifyBlockUpdate", at = @At("HEAD"))
    private void celeritasExtra$chestSurroundings(BlockPos pos, IBlockState oldState, IBlockState newState, int flags,
        CallbackInfo ci) {
        if (isRemote && oldState != newState)
            ModdedChests.onBlockChanged((World) (Object) this, pos);
    }

}
