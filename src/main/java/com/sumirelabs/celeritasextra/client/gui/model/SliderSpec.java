/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.control.ControlValueFormatter;

/** Range, step and value text of a Celeritas slider, read from its {@code SliderControl}. */
public record SliderSpec(int min, int max, int step, ControlValueFormatter formatter) {

    public SliderSpec {
        if (step <= 0) {
            throw new IllegalArgumentException("step must be positive: " + step);
        }
        if (max < min) {
            throw new IllegalArgumentException("max " + max + " is below min " + min);
        }
    }

    public TextComponent format(int value) {
        return this.formatter.format(value);
    }

}
