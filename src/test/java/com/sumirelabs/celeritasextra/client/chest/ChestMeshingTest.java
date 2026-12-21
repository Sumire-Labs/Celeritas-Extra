/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sumirelabs.celeritasextra.client.chest.ChestGeometry.Part;
import com.sumirelabs.celeritasextra.client.chest.ChestModels.Texture;

import net.minecraft.block.BlockChest;

class ChestMeshingTest {

    @Test
    void aChestStaysWithItsRendererUntilTheLidHasStoppedForAWholeTick() {
        assertFalse(ChestMeshing.isLidMoving(0, 0.0F, 0.0F), "closed and unused");
        assertTrue(ChestMeshing.isLidMoving(1, 0.0F, 0.0F), "opened this tick, before the lid moves");
        assertTrue(ChestMeshing.isLidMoving(0, 0.5F, 0.6F), "closing");
        // The renderer interpolates from the previous angle, so the last tick of closing still shows the lid open.
        assertTrue(ChestMeshing.isLidMoving(0, 0.0F, 0.1F), "the last frames of closing");
    }

    @Test
    void aChestBesideTheSameKindAlongItsRowIsAHalf() {
        assertEquals(Part.SINGLE, ChestModels.part(false, false));
        assertEquals(Part.FIRST, ChestModels.part(false, true));
        assertEquals(Part.SECOND, ChestModels.part(true, false));
    }

    @Test
    void texturesFollowTheChestRenderer() {
        assertEquals(Texture.NORMAL, ChestModels.texture(BlockChest.Type.BASIC, false, false));
        assertEquals(Texture.TRAPPED_DOUBLE, ChestModels.texture(BlockChest.Type.TRAP, false, true));
        // Christmas replaces both kinds of chest.
        assertEquals(Texture.CHRISTMAS, ChestModels.texture(BlockChest.Type.TRAP, true, false));
        assertEquals(Texture.CHRISTMAS_DOUBLE, ChestModels.texture(BlockChest.Type.BASIC, true, true));
        for (Texture texture : Texture.values())
            assertEquals(texture.name().endsWith("_DOUBLE"), texture.isDouble(), texture.name());
        assertEquals("minecraft:entity/chest/ender", Texture.ENDER.sprite.toString());
    }

}
