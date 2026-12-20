/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.navigation;

/** A request to move keyboard focus. */
public sealed interface FocusNavigationEvent {

    /** Tab ({@code forward}) or Shift+Tab. */
    record TabNavigation(boolean forward) implements FocusNavigationEvent {
    }

    /** An arrow key. */
    record ArrowNavigation(ScreenDirection direction) implements FocusNavigationEvent {
    }

}
