/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import java.util.EnumMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.SimpleBakedModel;
import net.minecraft.client.renderer.color.BlockColors;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;

import static org.junit.jupiter.api.Assertions.*;

class ItemFrameModelCacheTest {

    private static BakedQuad quad(EnumFacing face, int tint, int seed) {
        int[] data = new int[28];
        for (int i = 0; i < data.length; i++)
            data[i] = seed * 31 + i;
        return new BakedQuad(data, tint, face, null, true, DefaultVertexFormats.ITEM);
    }

    /** What BlockModelRenderer.renderModelBrightnessColorQuads emits with brightness and color 1.0. */
    private static int[] vanilla(List<BakedQuad> quads) {
        var buffer = new BufferBuilder(256);
        buffer.begin(7, DefaultVertexFormats.ITEM);
        for (var quad : quads) {
            buffer.addVertexData(quad.getVertexData());
            buffer.putColorRGB_F4(1.0F, 1.0F, 1.0F);
            var normal = quad.getFace().getDirectionVec();
            buffer.putNormal(normal.getX(), normal.getY(), normal.getZ());
        }
        int[] data = StaticItemVertexCache.capture(buffer, 0);
        buffer.finishDrawing();
        return data;
    }

    @Test
    void bakedVerticesMatchVanillaBytesForEveryFace() {
        var quads = List.of(quad(EnumFacing.DOWN, -1, 1), quad(EnumFacing.UP, 0, 2), quad(EnumFacing.NORTH, -1, 3),
            quad(EnumFacing.SOUTH, 2, 4), quad(EnumFacing.WEST, -1, 5), quad(EnumFacing.EAST, -1, 6));
        assertArrayEquals(vanilla(quads), ItemFrameModelCache.bake(quads));
    }

    @Test
    void bakingLeavesTheSourceQuadsUntouched() {
        var quad = quad(EnumFacing.SOUTH, -1, 7);
        int[] before = quad.getVertexData().clone();
        ItemFrameModelCache.bake(List.of(quad));
        assertArrayEquals(before, quad.getVertexData());
    }

    @Test
    void onlyTheVanillaWhiteFrameDrawIsReplaced() {
        var faces = new EnumMap<EnumFacing, List<BakedQuad>>(EnumFacing.class);
        for (var face : EnumFacing.values())
            faces.put(face, List.of(quad(face, -1, face.ordinal())));
        var model = new SimpleBakedModel(List.of(), faces, false, false, null, ItemCameraTransforms.DEFAULT,
            ItemOverrideList.NONE);
        var cache = new ItemFrameModelCache();
        var renderer = new BlockModelRenderer(new BlockColors());
        var subclass = new BlockModelRenderer(new BlockColors()) {
            // Any subclass may override the draw that the cache replaces.
        };
        assertFalse(cache.draw(renderer, null, 1.0F, 1.0F, 1.0F, 1.0F));
        assertFalse(cache.draw(renderer, model, 0.5F, 1.0F, 1.0F, 1.0F));
        assertFalse(cache.draw(renderer, model, 1.0F, 1.0F, 0.0F, 1.0F));
        assertFalse(cache.draw(subclass, model, 1.0F, 1.0F, 1.0F, 1.0F));
        assertFalse(cache.hasEntries());
    }

}
