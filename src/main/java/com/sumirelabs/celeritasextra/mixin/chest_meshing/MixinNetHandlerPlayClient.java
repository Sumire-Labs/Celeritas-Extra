/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sumirelabs.celeritasextra.client.chest.ModdedChests;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

/** Takes a meshed modded chest back to its renderer when the server sends new data for it. */
@Mixin(NetHandlerPlayClient.class)
public class MixinNetHandlerPlayClient {

    @Shadow private WorldClient world;

    @Inject(method = "handleUpdateTileEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V", shift = At.Shift.AFTER))
    private void celeritasExtra$chestData(SPacketUpdateTileEntity packet, CallbackInfo ci) {
        if (world != null)
            ModdedChests.onTileData(world, packet.getPos());
    }

    @WrapOperation(method = "handleChunkData", at = @At(value = "INVOKE", target = "Lnet/minecraft/tileentity/TileEntity;handleUpdateTag(Lnet/minecraft/nbt/NBTTagCompound;)V", remap = false))
    private void celeritasExtra$chestTag(TileEntity tile, NBTTagCompound tag, Operation<Void> original) {
        original.call(tile, tag);
        ModdedChests.onTileData(tile);
    }

}
