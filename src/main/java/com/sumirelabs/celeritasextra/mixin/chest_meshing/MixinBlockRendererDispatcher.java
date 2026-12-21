/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.sumirelabs.celeritasextra.client.chest.ChestMeshing;
import com.sumirelabs.celeritasextra.client.chest.ChestModels;
import com.sumirelabs.celeritasextra.client.chest.ModdedChests;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Draws a chest claimed for the terrain as a baked model. Going through the model path keeps the renderer's
 * own block pipeline, lighting and face culling. A modded chest's models join the block's own model when the block
 * has one.
 */
@Mixin(BlockRendererDispatcher.class)
public class MixinBlockRendererDispatcher {

    @ModifyExpressionValue(method = "renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/BufferBuilder;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/state/IBlockState;getRenderType()Lnet/minecraft/util/EnumBlockRenderType;"))
    private EnumBlockRenderType celeritasExtra$meshClaimedChest(EnumBlockRenderType type,
        @Local(argsOnly = true) IBlockState state, @Local(argsOnly = true) BlockPos pos,
        @Local(argsOnly = true) IBlockAccess world, @Share("claimedChest") LocalBooleanRef claimed,
        @Share("moddedChests") LocalRef<List<IBakedModel>> modded, @Share("ownModel") LocalBooleanRef ownModel) {
        if (type == EnumBlockRenderType.ENTITYBLOCK_ANIMATED && ChestMeshing.isClaimed(pos)) {
            claimed.set(true);
            return EnumBlockRenderType.MODEL;
        }
        if (type == EnumBlockRenderType.LIQUID)
            return type;
        List<IBakedModel> chests = ModdedChests.models(state, pos, world);
        if (chests == null)
            return type;
        modded.set(chests);
        ownModel.set(type == EnumBlockRenderType.MODEL);
        return EnumBlockRenderType.MODEL;
    }

    @WrapOperation(method = "renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/BufferBuilder;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/BlockRendererDispatcher;getModelForState(Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/client/renderer/block/model/IBakedModel;"))
    private IBakedModel celeritasExtra$claimedChestModel(BlockRendererDispatcher dispatcher, IBlockState state,
        Operation<IBakedModel> original, @Local(argsOnly = true) BlockPos pos,
        @Local(argsOnly = true) IBlockAccess world, @Share("claimedChest") LocalBooleanRef claimed,
        @Share("moddedChests") LocalRef<List<IBakedModel>> modded, @Share("ownModel") LocalBooleanRef ownModel) {
        if (claimed.get()) {
            IBakedModel model = ChestModels.model(state, pos, world);
            if (model != null)
                return model;
        }
        List<IBakedModel> chests = modded.get();
        if (chests != null)
            return ModdedChests.combine(ownModel.get() ? original.call(dispatcher, state) : null, chests);
        return original.call(dispatcher, state);
    }

}
