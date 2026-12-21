/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.function.Function;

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
 */
final class ChestSprite extends TextureAtlasSprite {

    private static final Logger LOGGER = LogManager.getLogger("Celeritas Extra");
    /** The highest mipmap level the video settings offer. */
    private static final int MAX_MIPMAP_LEVEL = 4;

    private float uScale = 1.0F;
    private float vScale = 1.0F;

    ChestSprite(ResourceLocation name) {
        super(name.toString());
    }

    /** The part of the sprite's width that the texture covers. */
    float uScale() {
        return uScale;
    }

    /** The part of the sprite's height that the texture covers. */
    float vScale() {
        return vScale;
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
        try (IResource resource = manager.getResource(location)) {
            image = TextureUtil.readBufferedImage(resource.getInputStream());
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not load chest texture {}; closed chests keep their renderer", location, e);
            return true;
        }
        int imageWidth = image.getWidth();
        int imageHeight = image.getHeight();
        int size = Math.max(imageWidth, imageHeight);
        int[] pixels = new int[size * size];
        image.getRGB(0, 0, imageWidth, imageHeight, pixels, 0, size);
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
