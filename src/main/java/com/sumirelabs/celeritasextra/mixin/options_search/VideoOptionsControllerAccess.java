/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.options_search;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.embeddedt.embeddium.impl.gui.CeleritasVideoOptionsController;
import org.embeddedt.embeddium.impl.gui.frame.tab.Tab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionPage;

/** Lets the RSO screen show the pages Celeritas built and reuse the screen's apply side effects and extra tabs. */
@Mixin(value = CeleritasVideoOptionsController.class, remap = false)
public interface VideoOptionsControllerAccess {

    /** Every page, including those other mods added through {@code OptionGUIConstructionEvent}. */
    @Accessor("pages")
    List<OptionPage> celeritasExtra$pages();

    @Invoker("applyFlagSideEffects")
    void celeritasExtra$applyFlagSideEffects(Set<OptionFlag> flags);

    @Invoker("createExtraTabs")
    void celeritasExtra$createExtraTabs(Map<String, List<Tab<?>>> tabs);

}
