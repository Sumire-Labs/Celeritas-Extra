/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.List;
import java.util.Objects;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;

/**
 * The values a Celeritas cycling control steps through, in order, and the label of each. Celeritas has already
 * dropped values that are not allowed, so every entry is selectable.
 */
public record CyclingSpec<T>(List<T> values, List<TextComponent> names) {

    public CyclingSpec {
        values = List.copyOf(values);
        names = List.copyOf(names);
        if (values.isEmpty() || values.size() != names.size()) {
            throw new IllegalArgumentException(values.size() + " values but " + names.size() + " names");
        }
    }

    /** Position of {@code value} in {@link #values}, or -1 when it is not one of them. */
    public int indexOf(T value) {
        for (int i = 0; i < this.values.size(); i++) {
            if (Objects.equals(this.values.get(i), value)) {
                return i;
            }
        }
        return -1;
    }

    /** Label of {@code value}; a value outside the list is shown by its string form. */
    public TextComponent nameOf(T value) {
        int index = this.indexOf(value);
        return index >= 0 ? this.names.get(index) : TextComponent.literal(String.valueOf(value));
    }

}
