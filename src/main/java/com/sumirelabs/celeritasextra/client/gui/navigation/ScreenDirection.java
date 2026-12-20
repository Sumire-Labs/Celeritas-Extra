/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.navigation;

import java.util.Comparator;

/** A direction on screen; screen coordinates grow rightwards and downwards. */
public enum ScreenDirection {
    UP(ScreenAxis.VERTICAL, false),
    DOWN(ScreenAxis.VERTICAL, true),
    LEFT(ScreenAxis.HORIZONTAL, false),
    RIGHT(ScreenAxis.HORIZONTAL, true);

    private final ScreenAxis axis;
    private final boolean positive;

    ScreenDirection(ScreenAxis axis, boolean positive) {
        this.axis = axis;
        this.positive = positive;
    }

    public ScreenAxis getAxis() {
        return this.axis;
    }

    public boolean isPositive() {
        return this.positive;
    }

    public ScreenDirection getOpposite() {
        return switch (this) {
            case UP -> DOWN;
            case DOWN -> UP;
            case LEFT -> RIGHT;
            case RIGHT -> LEFT;
        };
    }

    /** Whether coordinate {@code a} lies further along this direction than {@code b}. */
    public boolean isAfter(int a, int b) {
        return this.positive ? a > b : a < b;
    }

    public boolean isBefore(int a, int b) {
        return this.positive ? a < b : a > b;
    }

    /** Orders coordinates from the nearest to the furthest along this direction. */
    public Comparator<Integer> coordinateValueComparator() {
        return this.positive ? Comparator.naturalOrder() : Comparator.reverseOrder();
    }
}
