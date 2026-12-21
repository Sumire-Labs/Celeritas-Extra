/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

/** Implemented by the chest block entities: whether the lid moves, which keeps the chest out of the terrain. */
public interface ChestMeshState {

    boolean celeritasExtra$isLidMoving();

    void celeritasExtra$setLidMoving(boolean moving);

}
