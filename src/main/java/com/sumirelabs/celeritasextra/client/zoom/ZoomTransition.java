/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.zoom;

/**
 * Moves the zoom level towards a target over time.
 * <p>
 * Levels are divisors of the field of view: {@code 1} is no zoom and {@code 4} shows a quarter of the angle. The
 * level moves on a logarithmic scale, so doubling the zoom takes as long at any level and the view seems to move
 * at an even pace. A new target starts from wherever the level is at that moment, so turning back half way never
 * jumps. Time is passed in, in nanoseconds, to keep this testable.
 */
final class ZoomTransition {

    private double from = 1.0;
    private double to = 1.0;
    private long start;
    private long duration;
    private ZoomCurve curve = ZoomCurve.LINEAR;

    /** The level this transition ends at. */
    double target() {
        return to;
    }

    /**
     * Starts moving from the current level to {@code target}.
     *
     * @param target   the level to end at, at least {@code 1}
     * @param now      the current time in nanoseconds
     * @param duration how long the move takes in nanoseconds; {@code 0} or less jumps straight to the target
     * @param curve    how the move eases in and out
     */
    void retarget(double target, long now, long duration, ZoomCurve curve) {
        this.from = level(now);
        this.to = target;
        this.start = now;
        this.duration = duration;
        this.curve = curve;
    }

    /** Jumps to {@code level} at once. */
    void reset(double level) {
        this.from = level;
        this.to = level;
        this.duration = 0L;
    }

    /** Returns the level at the time {@code now}, in nanoseconds. */
    double level(long now) {
        long elapsed = now - start;
        if (duration <= 0L || elapsed >= duration || from == to)
            return to;
        double eased = curve.apply(Math.max(0L, elapsed) / (double) duration);
        return Math.exp(Math.log(from) + (Math.log(to) - Math.log(from)) * eased);
    }

    /** Whether the level has reached the target at the time {@code now}. */
    boolean finished(long now) {
        return duration <= 0L || now - start >= duration || from == to;
    }

}
