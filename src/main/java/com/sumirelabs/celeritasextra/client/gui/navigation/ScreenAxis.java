/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.navigation;

public enum ScreenAxis {
    HORIZONTAL,
    VERTICAL;

    public ScreenAxis orthogonal() {
        return this == HORIZONTAL ? VERTICAL : HORIZONTAL;
    }

    public ScreenDirection getPositive() {
        return this == HORIZONTAL ? ScreenDirection.RIGHT : ScreenDirection.DOWN;
    }

    public ScreenDirection getNegative() {
        return this == HORIZONTAL ? ScreenDirection.LEFT : ScreenDirection.UP;
    }
}
