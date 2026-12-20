/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.navigation;

/** Screen-space rectangle used by arrow-key navigation; {@code right} and {@code bottom} are exclusive. */
public record ScreenRectangle(int x, int y, int width, int height) {

    private static final ScreenRectangle EMPTY = new ScreenRectangle(0, 0, 0, 0);

    public static ScreenRectangle empty() {
        return EMPTY;
    }

    public int left() {
        return this.x;
    }

    public int top() {
        return this.y;
    }

    public int right() {
        return this.x + this.width;
    }

    public int bottom() {
        return this.y + this.height;
    }

    public int getBoundInDirection(ScreenDirection direction) {
        return switch (direction) {
            case UP -> this.top();
            case DOWN -> this.bottom();
            case LEFT -> this.left();
            case RIGHT -> this.right();
        };
    }

    public int getCenterInAxis(ScreenAxis axis) {
        return axis == ScreenAxis.HORIZONTAL ? this.x + this.width / 2 : this.y + this.height / 2;
    }

    /** The one-pixel strip along the given edge. */
    public ScreenRectangle getBorder(ScreenDirection direction) {
        return switch (direction) {
            case UP -> new ScreenRectangle(this.x, this.y, this.width, 1);
            case DOWN -> new ScreenRectangle(this.x, this.bottom() - 1, this.width, 1);
            case LEFT -> new ScreenRectangle(this.x, this.y, 1, this.height);
            case RIGHT -> new ScreenRectangle(this.right() - 1, this.y, 1, this.height);
        };
    }

    /** Whether the two spans along {@code axis} meet; touching edges count. */
    public boolean overlapsInAxis(ScreenRectangle other, ScreenAxis axis) {
        int start = Math.max(this.getBoundInDirection(axis.getNegative()), other.getBoundInDirection(axis.getNegative()));
        int end = Math.min(this.getBoundInDirection(axis.getPositive()), other.getBoundInDirection(axis.getPositive()));
        return start <= end;
    }

    public boolean containsPoint(int x, int y) {
        return x >= this.left() && x < this.right() && y >= this.top() && y < this.bottom();
    }

}
