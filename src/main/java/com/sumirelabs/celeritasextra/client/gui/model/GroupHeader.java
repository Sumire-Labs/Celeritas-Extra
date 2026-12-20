/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;

/**
 * The heading shown above an option group. Celeritas groups carry no name, so headings come from Celeritas
 * Extra's {@code OptionSections}; a heading may sit inside a parent heading, and collapsing the parent hides
 * everything under it.
 *
 * @param key                stable identity, used as the collapse key
 * @param collapsible        whether the section allows collapsing at all
 * @param initiallyCollapsed whether the section starts collapsed before the user toggles it
 */
public record GroupHeader(OptionIdentifier<?> key, TextComponent title, boolean collapsible, boolean initiallyCollapsed,
    @Nullable GroupHeader parent) {

    /** This heading and its ancestors, outermost first. */
    public List<GroupHeader> chain() {
        List<GroupHeader> chain = new ArrayList<>();
        for (GroupHeader header = this; header != null; header = header.parent) {
            chain.add(header);
        }
        Collections.reverse(chain);
        return chain;
    }

}
