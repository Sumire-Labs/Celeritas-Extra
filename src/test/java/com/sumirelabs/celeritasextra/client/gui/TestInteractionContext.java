/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;

/** Celeritas 2.6 made the clipboard methods abstract; tests keep an in-memory clipboard. */
abstract class TestInteractionContext implements InteractionContext {

    private String clipboard = "";

    @Override
    public String getClipboard() {
        return clipboard;
    }

    @Override
    public void setClipboard(String text) {
        clipboard = text;
    }

}
