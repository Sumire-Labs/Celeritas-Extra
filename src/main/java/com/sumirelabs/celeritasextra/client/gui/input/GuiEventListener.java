/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.input;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.Interactable;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;

import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenRectangle;

/**
 * Keyboard and focus side of a GUI element. Celeritas's {@link Interactable} only carries mouse events and
 * Minecraft 1.12.2 has no focus navigation, so this provides the contract that modern Minecraft's
 * {@code GuiEventListener} gives the ported RSO widgets: focus state, key and character input, and the
 * {@link ComponentPath} protocol through which Tab and arrow keys move focus.
 */
public interface GuiEventListener extends Interactable {

    boolean isFocused();

    void setFocused(boolean focused);

    /**
     * The path focus should take for {@code event}, starting at this element, or {@code null} when focus
     * cannot move here or further inside.
     */
    default @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return null;
    }

    default @Nullable ComponentPath getCurrentFocusPath() {
        return this.isFocused() ? ComponentPath.leaf(this) : null;
    }

    /** Screen area used for arrow-key navigation. */
    default ScreenRectangle getRectangle() {
        return ScreenRectangle.empty();
    }

    default boolean isActive() {
        return true;
    }

    /** True while the element takes plain key presses as text, so the screen must not treat them as shortcuts. */
    default boolean capturesInput() {
        return false;
    }

    /** Tab moves through a container's children in ascending group order, keeping list order within a group. */
    default int getTabOrderGroup() {
        return 0;
    }

    default boolean keyPressed(InteractionContext context, KeyInput input) {
        return false;
    }

    /** Called with the typed character when no element consumed the same key press in {@link #keyPressed}. */
    default boolean charTyped(InteractionContext context, char character) {
        return false;
    }

}
