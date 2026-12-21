/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;

/** One closed chest block, baked for the terrain. */
final class ChestBakedModel implements IBakedModel {

    private final List<BakedQuad> unculled;
    private final Map<EnumFacing, List<BakedQuad>> culled = new EnumMap<>(EnumFacing.class);
    private final TextureAtlasSprite sprite;

    ChestBakedModel(List<ChestGeometry.Quad> quads, TextureAtlasSprite sprite) {
        this.sprite = sprite;
        List<BakedQuad> unculled = new ArrayList<>();
        for (ChestGeometry.Quad quad : quads) {
            BakedQuad baked = bake(quad, sprite);
            if (quad.cullFace() == null)
                unculled.add(baked);
            else
                culled.computeIfAbsent(quad.cullFace(), face -> new ArrayList<>()).add(baked);
        }
        this.unculled = List.copyOf(unculled);
        culled.replaceAll((face, list) -> List.copyOf(list));
    }

    /** Packs the quad in the vertex layout of Forge's baked models: position, colour, texture and normal. */
    static BakedQuad bake(ChestGeometry.Quad quad, TextureAtlasSprite sprite) {
        int[] data = new int[28];
        EnumFacing face = quad.face();
        int normal = (face.getXOffset() * 127 & 0xFF) | (face.getYOffset() * 127 & 0xFF) << 8
            | (face.getZOffset() * 127 & 0xFF) << 16;
        // A chest sprite may hold its texture in part of the sprite; another mod's sprite covers all of it.
        float uScale = sprite instanceof ChestSprite chest ? chest.uScale() : 1.0F;
        float vScale = sprite instanceof ChestSprite chest ? chest.vScale() : 1.0F;
        for (int i = 0; i < 4; i++) {
            ChestGeometry.Vertex vertex = quad.vertices()[i];
            int offset = i * 7;
            data[offset] = Float.floatToRawIntBits(vertex.x());
            data[offset + 1] = Float.floatToRawIntBits(vertex.y());
            data[offset + 2] = Float.floatToRawIntBits(vertex.z());
            data[offset + 3] = -1;
            data[offset + 4] = Float.floatToRawIntBits(sprite.getInterpolatedU(vertex.u() * uScale * 16.0F));
            data[offset + 5] = Float.floatToRawIntBits(sprite.getInterpolatedV(vertex.v() * vScale * 16.0F));
            data[offset + 6] = normal;
        }
        return new BakedQuad(data, -1, face, sprite, true, DefaultVertexFormats.ITEM);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
        return side == null ? unculled : culled.getOrDefault(side, Collections.emptyList());
    }

    /** Flat lighting, like the block entity renderer. */
    @Override
    public boolean isAmbientOcclusion() {
        return false;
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
        return sprite;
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
