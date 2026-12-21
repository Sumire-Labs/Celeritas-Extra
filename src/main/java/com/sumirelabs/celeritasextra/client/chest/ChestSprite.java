/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.BitSet;
import java.util.function.Function;

import javax.annotation.Nullable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

/**
 * A chest texture in the block atlas. The atlas only takes square images, and the double chest textures are twice
 * as wide as they are tall, so the image is placed in the top left of a clear square and the scales map the model's
 * texture coordinates onto it.
 * <p>
 * A texture learned from a modded chest renderer is read from its own file rather than from where the sprite's
 * name points, and the sprite keeps which pixels are opaque, so a chest drawn with transparent parts stays with its
 * renderer.
 */
final class ChestSprite extends TextureAtlasSprite {

    private static final Logger LOGGER = LogManager.getLogger("Celeritas Extra");
    /** The highest mipmap level the video settings offer. */
    private static final int MAX_MIPMAP_LEVEL = 4;
    /** The least alpha the terrain's cutout layers keep, out of 255. */
    private static final int OPAQUE_ALPHA = 128;
    /** Texture coordinates on a pixel boundary may be off by this much. */
    private static final float EDGE = 1.0E-3F;

    @Nullable private final ResourceLocation file;
    private float uScale = 1.0F;
    private float vScale = 1.0F;
    private int imageWidth;
    private int imageHeight;
    /** The pixels of the image that are at least half opaque, row by row. */
    private BitSet opaque = new BitSet();

    ChestSprite(ResourceLocation name) {
        this(name, null);
    }

    /**
     * @param file the image to read, or null to read it from where the sprite's name points
     */
    ChestSprite(ResourceLocation name, @Nullable ResourceLocation file) {
        super(name.toString());
        this.file = file;
    }

    /** The part of the sprite's width that the texture covers. */
    float uScale() {
        return uScale;
    }

    /** The part of the sprite's height that the texture covers. */
    float vScale() {
        return vScale;
    }

    /**
     * Whether every pixel in a rectangle of the image is at least half opaque, so that the terrain's layers and the
     * renderer draw it alike. The rectangle is in texture coordinates, from 0 to 1 across the image.
     */
    boolean isOpaque(float u0, float v0, float u1, float v1) {
        return isOpaque(opaque, imageWidth, imageHeight, u0, v0, u1, v1);
    }

    /**
     * Whether every pixel in a rectangle of an image is set in {@code opaque}, which holds the image's pixels row by
     * row. An image without pixels is not opaque.
     */
    static boolean isOpaque(BitSet opaque, int width, int height, float u0, float v0, float u1, float v1) {
        if (width == 0 || height == 0)
            return false;
        int left = pixel(Math.min(u0, u1), width, EDGE);
        int right = pixel(Math.max(u0, u1), width, -EDGE);
        int top = pixel(Math.min(v0, v1), height, EDGE);
        int bottom = pixel(Math.max(v0, v1), height, -EDGE);
        for (int y = top; y < bottom; y++) {
            int row = y * width;
            if (left < right && opaque.nextClearBit(row + left) < row + right)
                return false;
        }
        return true;
    }

    /** The pixel edge nearest a texture coordinate, nudged inwards so a coordinate on an edge keeps to it. */
    private static int pixel(float coordinate, int size, float nudge) {
        double edge = nudge > 0.0F ? Math.floor(coordinate * size + nudge) : Math.ceil(coordinate * size + nudge);
        return (int) Math.max(0, Math.min(size, edge));
    }

    @Override
    public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
        return true;
    }

    /** Returns false when the sprite is ready, as the atlas expects: true leaves it out of the atlas. */
    @Override
    public boolean load(IResourceManager manager, ResourceLocation location,
        Function<ResourceLocation, TextureAtlasSprite> textureGetter) {
        BufferedImage image;
        ResourceLocation source = file != null ? file : location;
        try (IResource resource = manager.getResource(source)) {
            image = TextureUtil.readBufferedImage(resource.getInputStream());
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not load chest texture {}; closed chests keep their renderer", source, e);
            return true;
        }
        int imageWidth = image.getWidth();
        int imageHeight = image.getHeight();
        int size = Math.max(imageWidth, imageHeight);
        int[] pixels = new int[size * size];
        image.getRGB(0, 0, imageWidth, imageHeight, pixels, 0, size);
        BitSet opaque = new BitSet(imageWidth * imageHeight);
        for (int y = 0; y < imageHeight; y++) {
            for (int x = 0; x < imageWidth; x++) {
                if (pixels[y * size + x] >>> 24 >= OPAQUE_ALPHA)
                    opaque.set(y * imageWidth + x);
            }
        }
        this.opaque = opaque;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        width = size;
        height = size;
        uScale = (float) imageWidth / size;
        vScale = (float) imageHeight / size;
        // The atlas fills in the mipmap levels from the first one.
        int levels = Math.max(MAX_MIPMAP_LEVEL, Minecraft.getMinecraft().gameSettings.mipmapLevels) + 1;
        int[][] frame = new int[levels][];
        frame[0] = pixels;
        clearFramesTextureData();
        framesTextureData.add(frame);
        return false;
    }

}
