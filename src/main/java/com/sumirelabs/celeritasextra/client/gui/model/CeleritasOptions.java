/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.Arrays;

import javax.annotation.Nullable;

import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionGroup;

import com.sumirelabs.celeritasextra.client.gui.OptionSections;
import com.sumirelabs.celeritasextra.mixin.options_search.CyclingControlAccess;
import com.sumirelabs.celeritasextra.mixin.options_search.SliderControlAccess;

/**
 * Reads what the RSO pages and rows need from Celeritas options: ids, group headings and the settings hidden inside the
 * stock slider and cycling controls. Those settings come from accessor mixins, so this returns {@code null} where
 * the mixins are not applied (Nothirium, unit tests) and callers fall back to Celeritas's own control element.
 */
public final class CeleritasOptions {

    private CeleritasOptions() {}

    /** The option's id, or {@code null} when it has none to key UI state by. */
    public static @Nullable OptionIdentifier<?> id(Option<?> option) {
        OptionIdentifier<?> id = option.getId();
        return OptionIdentifier.isPresent(id) ? id : null;
    }

    /** The heading of {@code group}, or {@code null} when the group is shown without one. */
    public static @Nullable GroupHeader header(OptionGroup group) {
        return header(OptionSections.of(group));
    }

    private static @Nullable GroupHeader header(@Nullable OptionSections.Section section) {
        if (section == null) {
            return null;
        }
        return new GroupHeader(OptionIdentifier.create("celeritasextra", "section/" + section.id()), section.title(),
            section.collapsible(), section.initiallyCollapsed(), header(section.parent()));
    }

    public static @Nullable SliderSpec slider(@Nullable Control<?> control) {
        if (!(control instanceof SliderControl) || !((Object) control instanceof SliderControlAccess access)) {
            return null;
        }
        int min = access.celeritasExtra$min();
        int max = access.celeritasExtra$max();
        int step = access.celeritasExtra$interval();
        if (step <= 0 || max < min || access.celeritasExtra$formatter() == null) {
            return null;
        }
        return new SliderSpec(min, max, step, access.celeritasExtra$formatter());
    }

    @SuppressWarnings("unchecked")
    public static <T> @Nullable CyclingSpec<T> cycling(@Nullable Control<T> control) {
        if (!(control instanceof CyclingControl<T> cycling) || !((Object) control instanceof CyclingControlAccess access)) {
            return null;
        }
        Object[] values = access.celeritasExtra$allowedValues();
        var names = cycling.getNames();
        if (values == null || names == null || values.length == 0 || values.length != names.length) {
            return null;
        }
        return new CyclingSpec<>(Arrays.asList((T[]) values), Arrays.asList(names));
    }

}
