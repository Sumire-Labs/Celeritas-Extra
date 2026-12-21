/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.sumirelabs.celeritasextra.client.chest.ChestMeshState;
import com.sumirelabs.celeritasextra.client.chest.ChestMeshing;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.world.World;

/** Follows the lid of an ender chest. */
@Mixin(TileEntityEnderChest.class)
public abstract class MixinTileEntityEnderChest implements ChestMeshState {

    @Shadow public float lidAngle;
    @Shadow public float prevLidAngle;
    @Shadow public int numPlayersUsing;

    @Unique private boolean celeritasExtra$lidMoving;

    @Override
    public boolean celeritasExtra$isLidMoving() {
        return celeritasExtra$lidMoving;
    }

    @Override
    public void celeritasExtra$setLidMoving(boolean moving) {
        celeritasExtra$lidMoving = moving;
    }

    @Inject(method = "update", at = @At("RETURN"))
    private void celeritasExtra$followLid(CallbackInfo ci) {
        TileEntity self = (TileEntity) (Object) this;
        World world = self.getWorld();
        if (world != null && world.isRemote)
            ChestMeshing.setLidMoving(self, ChestMeshing.isLidMoving(numPlayersUsing, lidAngle, prevLidAngle));
    }

}
