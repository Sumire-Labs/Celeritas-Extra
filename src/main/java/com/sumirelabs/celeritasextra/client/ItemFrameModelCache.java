/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.pipeline.ForgeBlockModelRenderer;

/**
 * Draws the item frame's wooden frame in one call. Vanilla issues one immediate draw per quad of the frame model,
 * which is the same for every frame, so the vertices vanilla would emit are baked once per model.
 */
public final class ItemFrameModelCache {

    public static final ItemFrameModelCache INSTANCE = new ItemFrameModelCache();
    private static final int MAX_MODELS = 8, MAX_QUADS = 1024;
    private static final int INTS_PER_QUAD = DefaultVertexFormats.ITEM.getIntegerSize() * 4;
    private static final int COLOR = 3, NORMAL = 6;
    /** Vanilla's query order: the six faces, then the unculled quads. */
    private static final EnumFacing[] SIDES = {EnumFacing.DOWN, EnumFacing.UP, EnumFacing.NORTH, EnumFacing.SOUTH,
        EnumFacing.WEST, EnumFacing.EAST, null};
    private static final Entry UNSUPPORTED = new Entry(null, null);

    private final Map<IBakedModel, Entry> entries = new IdentityHashMap<>();

    ItemFrameModelCache() {}

    /** Draws {@code model} like {@link BlockModelRenderer#renderModelBrightnessColor}; false means draw it normally. */
    public boolean draw(BlockModelRenderer renderer, IBakedModel model, float brightness, float red, float green,
        float blue) {
        // A renderer subclass may override the draw this replaces.
        Class<?> type = renderer.getClass();
        if (brightness != 1.0F || red != 1.0F || green != 1.0F || blue != 1.0F || model == null
            || type != BlockModelRenderer.class && type != ForgeBlockModelRenderer.class)
            return false;
        Entry entry = entries.get(model);
        if (entry == null) {
            if (entries.size() >= MAX_MODELS)
                clear();
            entry = build(model);
            entries.put(model, entry);
        } else if (entry != UNSUPPORTED && !entry.matches(model)) {
            // The model returns different quads over time; leave it to vanilla.
            entry.delete();
            entry = UNSUPPORTED;
            entries.put(model, entry);
        }
        if (entry == UNSUPPORTED)
            return false;
        if (!entry.uploadAttempted) {
            entry.uploadAttempted = true;
            if (StaticItemVbo.supports(DefaultVertexFormats.ITEM))
                entry.vbo = StaticItemVbo.upload(entry.vertices);
        }
        if (entry.vbo != null) {
            entry.vbo.draw();
        } else {
            var tessellator = Tessellator.getInstance();
            var buffer = tessellator.getBuffer();
            buffer.begin(7, DefaultVertexFormats.ITEM);
            buffer.addVertexData(entry.vertices);
            tessellator.draw();
        }
        return true;
    }

    public boolean hasEntries() {
        return !entries.isEmpty();
    }

    public void clear() {
        entries.values().forEach(Entry::delete);
        entries.clear();
    }

    private static Entry build(IBakedModel model) {
        var quads = new ArrayList<BakedQuad>();
        for (var side : SIDES) {
            var sideQuads = model.getQuads(null, side, 0L);
            if (sideQuads == null)
                return UNSUPPORTED;
            quads.addAll(sideQuads);
        }
        if (quads.isEmpty() || quads.size() > MAX_QUADS)
            return UNSUPPORTED;
        for (var quad : quads) {
            if (!eligible(quad))
                return UNSUPPORTED;
        }
        return new Entry(quads.toArray(new BakedQuad[0]), bake(quads));
    }

    private static boolean eligible(BakedQuad quad) {
        if (quad == null || !StaticItemGeometry.isStaticQuad(quad) || quad.getFormat() != DefaultVertexFormats.ITEM
            || quad.getFace() == null || quad.getVertexData().length != INTS_PER_QUAD)
            return false;
        var sprite = quad.getSprite();
        // Do not bypass renderer sprite-activation hooks or dynamic UV updates.
        return sprite == null || sprite.getClass() == TextureAtlasSprite.class && !sprite.hasAnimationMetadata();
    }

    /** The bytes vanilla emits per quad: source vertices, opaque white and the face normal. */
    static int[] bake(List<BakedQuad> quads) {
        int stride = DefaultVertexFormats.ITEM.getIntegerSize();
        int[] data = new int[quads.size() * INTS_PER_QUAD];
        for (int i = 0; i < quads.size(); i++) {
            var quad = quads.get(i);
            int base = i * INTS_PER_QUAD;
            System.arraycopy(quad.getVertexData(), 0, data, base, INTS_PER_QUAD);
            var normal = quad.getFace().getDirectionVec();
            int packed = ((byte) ((int) (normal.getX() * 127.0F)) & 255)
                | ((byte) ((int) (normal.getY() * 127.0F)) & 255) << 8
                | ((byte) ((int) (normal.getZ() * 127.0F)) & 255) << 16;
            for (int vertex = 0; vertex < 4; vertex++) {
                // putColorRGB_F4(1, 1, 1) writes 255 to every channel, so byte order does not matter.
                data[base + vertex * stride + COLOR] = -1;
                data[base + vertex * stride + NORMAL] = packed;
            }
        }
        return data;
    }

    private static final class Entry {

        final BakedQuad[] quads;
        final int[] vertices;
        StaticItemVbo vbo;
        boolean uploadAttempted;

        Entry(BakedQuad[] quads, int[] vertices) {
            this.quads = quads;
            this.vertices = vertices;
        }

        /** Same quads in the same order as when baked; lists may be rebuilt per call. */
        boolean matches(IBakedModel model) {
            int index = 0;
            for (var side : SIDES) {
                var sideQuads = model.getQuads(null, side, 0L);
                if (sideQuads == null || index + sideQuads.size() > quads.length)
                    return false;
                for (int i = 0, size = sideQuads.size(); i < size; i++) {
                    if (sideQuads.get(i) != quads[index++])
                        return false;
                }
            }
            return index == quads.length;
        }

        void delete() {
            if (vbo != null)
                vbo.delete();
            vbo = null;
        }

    }

}
