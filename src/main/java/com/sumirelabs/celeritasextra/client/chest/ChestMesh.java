/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.BlockRenderLayer;

/**
 * A modded chest drawn as terrain: what its renderer drew, baked into models for the blocks it covers. A mesh never
 * changes, so meshing threads can read it while the main thread replaces it.
 */
public final class ChestMesh {

    /** Meshes from before the last resource reload or change of settings are not used. */
    final int generation;
    /** The recording the mesh was made from, to compare later recordings with. */
    final ChestObservation observation;
    /** The layer the models are drawn in, or null when the renderer draws nothing. */
    @Nullable final BlockRenderLayer layer;
    /** The models of the chest's own block and the blocks beside it that it reaches into. */
    final Map<ChestGeometry.Cell, IBakedModel> cells;

    ChestMesh(int generation, ChestObservation observation, @Nullable BlockRenderLayer layer,
        Map<ChestGeometry.Cell, IBakedModel> cells) {
        this.generation = generation;
        this.observation = observation;
        this.layer = layer;
        this.cells = Map.copyOf(cells);
    }

}
