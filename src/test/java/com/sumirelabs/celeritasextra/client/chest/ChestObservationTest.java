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

import net.minecraft.client.model.ModelChest;
import net.minecraft.client.model.ModelLargeChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

class ChestObservationTest {

    private static final ModelChest MODEL = new ModelChest();
    private static final ResourceLocation TEXTURE = new ResourceLocation("examplemod", "textures/chest.png");
    private static final float[] POSE = ChestGeometry.vanillaPose(EnumFacing.SOUTH, false);

    @Test
    void theSameChestDrawnTwiceMatches() {
        float[] nudged = POSE.clone();
        nudged[7] += 1.0E-4F;
        assertTrue(chest(MODEL, TEXTURE, POSE, true).sameAs(chest(MODEL, TEXTURE, nudged, true)));
    }

    @Test
    void anyChangeOfModelTexturePoseOrLidIsAChange() {
        ChestObservation closed = chest(MODEL, TEXTURE, POSE, true);
        assertFalse(closed.sameAs(chest(new ModelChest(), TEXTURE, POSE, true)), "another model");
        assertFalse(closed.sameAs(chest(MODEL, new ResourceLocation("examplemod", "textures/other.png"), POSE,
            true)), "another texture");
        assertFalse(closed.sameAs(chest(MODEL, TEXTURE, ChestGeometry.vanillaPose(EnumFacing.NORTH, false), true)),
            "turned");
        assertFalse(closed.sameAs(chest(MODEL, TEXTURE, POSE, false)), "opened");
        assertFalse(closed.sameAs(ChestObservation.empty()));
        assertFalse(closed.sameAs(null));
    }

    @Test
    void emptyAndRejectedRecordingsCompareByWhatHappened() {
        assertTrue(ChestObservation.empty().sameAs(ChestObservation.empty()));
        assertTrue(ChestObservation.rejected("tints the chest").sameAs(ChestObservation.rejected("tints the chest")));
        assertFalse(ChestObservation.rejected("tints the chest").sameAs(ChestObservation.rejected("blends the chest")));
    }

    @Test
    void theDoubleChestModelMakesALargeRecording() {
        assertTrue(chest(new ModelLargeChest(), TEXTURE, POSE, true).large());
        assertFalse(chest(MODEL, TEXTURE, POSE, true).large());
    }

    @Test
    void aRecordingKeepsItsOwnCopyOfThePose() {
        float[] pose = POSE.clone();
        ChestObservation observation = chest(MODEL, TEXTURE, pose, true);
        pose[3] = 100.0F;
        assertEquals(POSE[3], observation.pose()[3]);
    }

    private static ChestObservation chest(ModelChest model, ResourceLocation texture, float[] pose, boolean closed) {
        return ChestObservation.chest(model, texture, pose, closed);
    }

}
