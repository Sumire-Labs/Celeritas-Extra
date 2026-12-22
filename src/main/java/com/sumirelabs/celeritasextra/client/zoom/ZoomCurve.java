/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.zoom;

import com.sumirelabs.celeritasextra.client.gui.Translations;

/**
 * How a zoom moves from one level to the next over its duration: maps the elapsed share of the duration
 * ({@code 0..1}) to the share of the way already travelled ({@code 0..1}).
 * <p>
 * Stored by ordinal, so the order of the constants is part of the config format and must not change.
 */
public enum ZoomCurve {

    LINEAR("celeritasextra.zoom_curve.linear"),
    EASE_IN_SINE("celeritasextra.zoom_curve.ease_in_sine"),
    EASE_OUT_SINE("celeritasextra.zoom_curve.ease_out_sine"),
    EASE_IN_OUT_SINE("celeritasextra.zoom_curve.ease_in_out_sine"),
    EASE_IN_QUAD("celeritasextra.zoom_curve.ease_in_quad"),
    EASE_OUT_QUAD("celeritasextra.zoom_curve.ease_out_quad"),
    EASE_IN_OUT_QUAD("celeritasextra.zoom_curve.ease_in_out_quad"),
    EASE_IN_CUBIC("celeritasextra.zoom_curve.ease_in_cubic"),
    EASE_OUT_CUBIC("celeritasextra.zoom_curve.ease_out_cubic"),
    EASE_IN_OUT_CUBIC("celeritasextra.zoom_curve.ease_in_out_cubic"),
    EASE_IN_EXPO("celeritasextra.zoom_curve.ease_in_expo"),
    EASE_OUT_EXPO("celeritasextra.zoom_curve.ease_out_expo"),
    EASE_IN_OUT_EXPO("celeritasextra.zoom_curve.ease_in_out_expo");

    private final String translationKey;

    ZoomCurve(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getLocalizedName() {
        return Translations.format(translationKey);
    }

    /**
     * Returns the share of the way travelled after the share {@code t} of the duration.
     *
     * @param t the elapsed share of the duration; clamped to {@code 0..1}
     * @return {@code 0} at the start and {@code 1} at the end
     */
    public double apply(double t) {
        if (t <= 0.0)
            return 0.0;
        if (t >= 1.0)
            return 1.0;
        return switch (this) {
            case LINEAR -> t;
            case EASE_IN_SINE -> 1.0 - Math.cos(t * Math.PI / 2.0);
            case EASE_OUT_SINE -> Math.sin(t * Math.PI / 2.0);
            case EASE_IN_OUT_SINE -> (1.0 - Math.cos(t * Math.PI)) / 2.0;
            case EASE_IN_QUAD -> t * t;
            case EASE_OUT_QUAD -> 1.0 - (1.0 - t) * (1.0 - t);
            case EASE_IN_OUT_QUAD -> t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(2.0 - 2.0 * t, 2.0) / 2.0;
            case EASE_IN_CUBIC -> t * t * t;
            case EASE_OUT_CUBIC -> 1.0 - Math.pow(1.0 - t, 3.0);
            case EASE_IN_OUT_CUBIC -> t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(2.0 - 2.0 * t, 3.0) / 2.0;
            // The exponential curves are scaled so that they still start at 0 and end at 1.
            case EASE_IN_EXPO -> (Math.pow(2.0, 10.0 * t) - 1.0) / 1023.0;
            case EASE_OUT_EXPO -> (1.0 - Math.pow(2.0, -10.0 * t)) * 1024.0 / 1023.0;
            case EASE_IN_OUT_EXPO -> t < 0.5 ? EASE_IN_EXPO.apply(2.0 * t) / 2.0
                : 0.5 + EASE_OUT_EXPO.apply(2.0 * t - 1.0) / 2.0;
        };
    }

    /** Lists the stored numbers with their names, for the config file's comment. */
    public static String describeOrdinals() {
        var text = new StringBuilder();
        for (ZoomCurve curve : values()) {
            if (text.length() > 0)
                text.append(", ");
            text.append(curve.ordinal()).append('=').append(curve.name());
        }
        return text.toString();
    }

}
