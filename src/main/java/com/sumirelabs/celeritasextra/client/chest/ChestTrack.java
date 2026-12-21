/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import javax.annotation.Nullable;

/** How a block entity's renderer has drawn in recent ticks. Used on the main thread only. */
public final class ChestTrack {

    /** The latest recording. */
    @Nullable ChestObservation last;
    /** How many recordings in a row matched {@link #last}, one a tick at most. */
    int count;
    /** The tick of the latest recording. */
    long lastTick = Long.MIN_VALUE;
    /** No recording before this tick. */
    long nextTick = Long.MIN_VALUE;

    /** Starts over, and waits until {@code nextTick} before recording again. */
    void restart(long nextTick) {
        last = null;
        count = 0;
        this.nextTick = nextTick;
    }

}
