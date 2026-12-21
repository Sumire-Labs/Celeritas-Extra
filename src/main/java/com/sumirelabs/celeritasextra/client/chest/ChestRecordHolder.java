/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import javax.annotation.Nullable;

/** What chest meshing keeps on every block entity; a mixin adds it to TileEntity. */
public interface ChestRecordHolder {

    /** The mesh the block entity is drawn with, read by meshing threads. */
    @Nullable
    ChestMesh celeritasExtra$chestMesh();

    void celeritasExtra$setChestMesh(@Nullable ChestMesh mesh);

    /** How the block entity's renderer has drawn lately, on the main thread only. */
    @Nullable
    ChestTrack celeritasExtra$chestTrack();

    void celeritasExtra$setChestTrack(@Nullable ChestTrack track);

}
