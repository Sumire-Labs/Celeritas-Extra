/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import javax.annotation.Nullable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.sumirelabs.celeritasextra.client.chest.ChestMesh;
import com.sumirelabs.celeritasextra.client.chest.ChestRecordHolder;
import com.sumirelabs.celeritasextra.client.chest.ChestTrack;

import net.minecraft.tileentity.TileEntity;

/** Gives every block entity a place for its chest mesh and its renderer's recent recordings. */
@Mixin(TileEntity.class)
public abstract class MixinTileEntity implements ChestRecordHolder {

    @Unique @Nullable private volatile ChestMesh celeritasExtra$chestMesh;
    @Unique @Nullable private ChestTrack celeritasExtra$chestTrack;

    @Override
    @Nullable
    public ChestMesh celeritasExtra$chestMesh() {
        return celeritasExtra$chestMesh;
    }

    @Override
    public void celeritasExtra$setChestMesh(@Nullable ChestMesh mesh) {
        celeritasExtra$chestMesh = mesh;
    }

    @Override
    @Nullable
    public ChestTrack celeritasExtra$chestTrack() {
        return celeritasExtra$chestTrack;
    }

    @Override
    public void celeritasExtra$setChestTrack(@Nullable ChestTrack track) {
        celeritasExtra$chestTrack = track;
    }

}
