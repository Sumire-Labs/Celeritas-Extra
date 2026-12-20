/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.List;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;

/**
 * One mod's option pages, grouped the way the RSO screen shows them under a tab header. Upstream reads this
 * from Sodium's per-mod config; here it is assembled from Celeritas option pages. The accessor names match the
 * ones the ported RSO code calls.
 *
 * @param configId       mod id, used as the tab group key
 * @param theme          tab and accent colours; Celeritas has no per-mod themes, so callers pass a shared one
 * @param icon           texture location of the header icon, or {@code null} for none
 * @param iconMonochrome whether {@code icon} is a white mask to be tinted with the theme colour
 */
public record ModOptions(String configId, TextComponent name, String version, GuiTheme theme, @Nullable String icon,
    boolean iconMonochrome, List<OptionPage> pages) {

    public ModOptions {
        pages = List.copyOf(pages);
    }

}
