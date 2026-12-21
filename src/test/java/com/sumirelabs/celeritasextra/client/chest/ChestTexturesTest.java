/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;

import org.junit.jupiter.api.Test;

import net.minecraft.util.ResourceLocation;

class ChestTexturesTest {

    @Test
    void aLearnedTextureGetsASpriteNamedAfterItsFile() {
        ResourceLocation sprite = ChestTextures
            .spriteName(new ResourceLocation("ironchest", "textures/model/chest/iron_chest.png"));
        assertEquals("chest/ironchest/textures/model/chest/iron_chest", sprite.getPath());
    }

    @Test
    void onlyImageLocationsAreReadFromTheSettings() {
        assertEquals(new ResourceLocation("quark", "textures/blocks/chests/oak.png"),
            ChestTextures.parse(" Quark:textures/blocks/chests/oak.png "));
        assertNull(ChestTextures.parse("textures/chest.png"), "no namespace");
        assertNull(ChestTextures.parse("quark:"), "no path");
        assertNull(ChestTextures.parse("quark:textures/blocks/chests/oak"), "not an image");
    }

    @Test
    void aRectangleIsOpaqueOnlyIfEveryPixelInItIs() {
        // A 4 by 2 image with one see-through pixel at (3, 1).
        BitSet opaque = new BitSet();
        opaque.set(0, 8);
        opaque.clear(1 * 4 + 3);

        assertTrue(ChestSprite.isOpaque(opaque, 4, 2, 0.0F, 0.0F, 0.75F, 1.0F), "left three columns");
        assertTrue(ChestSprite.isOpaque(opaque, 4, 2, 0.0F, 0.0F, 1.0F, 0.5F), "top row");
        assertFalse(ChestSprite.isOpaque(opaque, 4, 2, 0.5F, 0.5F, 1.0F, 1.0F), "bottom right");
        assertTrue(ChestSprite.isOpaque(opaque, 4, 2, 0.75F, 0.0F, 0.75F, 1.0F), "a line has no pixels");
        assertFalse(ChestSprite.isOpaque(new BitSet(), 0, 0, 0.0F, 0.0F, 1.0F, 1.0F), "no image");
    }

}
