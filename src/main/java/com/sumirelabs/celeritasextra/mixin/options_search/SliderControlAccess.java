/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.options_search;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.taumc.celeritas.api.options.control.ControlValueFormatter;
import org.taumc.celeritas.api.options.control.SliderControl;

@Mixin(value = SliderControl.class, remap = false)
public interface SliderControlAccess {

    @Accessor("min")
    int celeritasExtra$min();

    @Accessor("max")
    int celeritasExtra$max();

    @Accessor("interval")
    int celeritasExtra$interval();

    @Accessor("mode")
    ControlValueFormatter celeritasExtra$formatter();

}
