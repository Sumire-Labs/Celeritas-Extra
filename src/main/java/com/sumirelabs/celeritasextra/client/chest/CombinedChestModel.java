/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;

/** A block's own model, if it has one, with the chest models drawn at the block. */
final class CombinedChestModel implements IBakedModel {

    @Nullable private final IBakedModel base;
    private final List<IBakedModel> chests;

    CombinedChestModel(@Nullable IBakedModel base, List<IBakedModel> chests) {
        if (chests.isEmpty())
            throw new IllegalArgumentException("A combined chest model needs a chest");
        this.base = base;
        this.chests = List.copyOf(chests);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
        List<BakedQuad> quads = new ArrayList<>();
        if (base != null)
            quads.addAll(base.getQuads(state, side, rand));
        for (IBakedModel chest : chests)
            quads.addAll(chest.getQuads(state, side, rand));
        return quads;
    }

    @Override
    public boolean isAmbientOcclusion() {
        return base != null && base.isAmbientOcclusion();
    }

    @Override
    public boolean isAmbientOcclusion(IBlockState state) {
        return base != null && base.isAmbientOcclusion(state);
    }

    @Override
    public boolean isGui3d() {
        return false;
    }

    @Override
    public boolean isBuiltInRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
        return base != null ? base.getParticleTexture() : chests.get(0).getParticleTexture();
    }

    @Override
    public ItemCameraTransforms getItemCameraTransforms() {
        return ItemCameraTransforms.DEFAULT;
    }

    @Override
    public ItemOverrideList getOverrides() {
        return ItemOverrideList.NONE;
    }

}
