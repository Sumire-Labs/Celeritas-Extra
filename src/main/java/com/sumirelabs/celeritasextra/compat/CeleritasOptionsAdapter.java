/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat;

import org.taumc.celeritas.api.OptionGUIConstructionEvent;
import org.taumc.celeritas.api.OptionGroupConstructionEvent;

import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraOptionsListener;
import com.sumirelabs.celeritasextra.client.gui.VideoOptionsScreenRedirect;

import net.minecraftforge.common.MinecraftForge;

/** Loaded only when Celeritas is installed. */
public final class CeleritasOptionsAdapter {

    private CeleritasOptionsAdapter() {}

    public static void register() {
        OptionGUIConstructionEvent.BUS.addListener(CeleritasExtraOptionsListener::onCeleritasOptionsConstruct);
        OptionGroupConstructionEvent.BUS.addListener(CeleritasExtraOptionsListener::onOptionGroupConstruct);
        MinecraftForge.EVENT_BUS.register(new VideoOptionsScreenRedirect());
    }

}
