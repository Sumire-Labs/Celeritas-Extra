/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.function.BooleanSupplier;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;

/**
 * A tab that runs an action instead of showing a page, such as Celeritas's shader pack tab. Upstream models these
 * as external pages inside a mod's options; Celeritas keeps them apart from its option pages.
 *
 * @param configId the {@link ModOptions#configId()} of the group the tab is listed under
 * @param onSelect runs when the tab is chosen; Celeritas's tabs answer whether the tab should become selected
 */
public record ActionTab(String configId, OptionIdentifier<?> id, TextComponent title, BooleanSupplier onSelect) {
}
