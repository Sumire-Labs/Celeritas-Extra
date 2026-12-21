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
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;

/**
 * Follows the lid of a chest. The half of a double chest at the lower X or Z draws the whole chest from its own
 * lid, so it decides for both halves.
 */
@Mixin(TileEntityChest.class)
public abstract class MixinTileEntityChest implements ChestMeshState {

    @Shadow public float lidAngle;
    @Shadow public float prevLidAngle;
    @Shadow public int numPlayersUsing;
    @Shadow public TileEntityChest adjacentChestXNeg;
    @Shadow public TileEntityChest adjacentChestXPos;
    @Shadow public TileEntityChest adjacentChestZNeg;
    @Shadow public TileEntityChest adjacentChestZPos;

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
        if (world == null || !world.isRemote || adjacentChestXNeg != null || adjacentChestZNeg != null)
            return;
        boolean moving = ChestMeshing.isLidMoving(numPlayersUsing, lidAngle, prevLidAngle);
        ChestMeshing.setLidMoving(self, moving);
        if (adjacentChestXPos != null)
            ChestMeshing.setLidMoving(adjacentChestXPos, moving);
        if (adjacentChestZPos != null)
            ChestMeshing.setLidMoving(adjacentChestZPos, moving);
    }

}
