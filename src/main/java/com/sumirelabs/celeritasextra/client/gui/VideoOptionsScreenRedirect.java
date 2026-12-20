/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;

import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Opens the RSO screen in place of Celeritas's video settings screen while the new GUI is chosen. Celeritas's
 * screen still builds the option pages; when they cannot be read, or the RSO screen fails to start, Celeritas's
 * own screen opens instead.
 */
public final class VideoOptionsScreenRedirect {

    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        GuiScreen gui = event.getGui();
        if (!CeleritasExtraClientMod.options().extraSettings.useNewGui || !CeleritasOptionsHost.canHost(gui)) {
            return;
        }

        try {
            event.setGui(CeleritasOptionsHost.screenFor(gui));
        } catch (RuntimeException exception) {
            CeleritasExtraMod.LOGGER.error("Failed to open the RSO options screen; using Celeritas's screen", exception);
        }
    }

}
