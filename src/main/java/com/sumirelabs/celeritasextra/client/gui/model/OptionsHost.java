/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.List;

/**
 * Where the options screen gets its options and sends their changes. Upstream reads both from Sodium's config
 * manager; here they come from the option pages Celeritas built for its own screen.
 */
public interface OptionsHost {

    /** The option pages, grouped by mod, in the order the tab rail lists them. */
    List<ModOptions> modOptions();

    /** Tabs that run an action, each listed after the pages of its group. */
    List<ActionTab> actionTabs();

    boolean anyOptionChanged();

    /** Applies and saves every changed option, then runs the side effects their flags ask for. */
    void applyAllOptions();

    /** Discards pending changes by reading every option back from its storage. */
    void resetAllOptions();

}
