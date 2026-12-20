/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.navigation;

import javax.annotation.Nullable;

import com.sumirelabs.celeritasextra.client.gui.input.ContainerEventHandler;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;

/** A chain of containers ending in the element that holds keyboard focus. */
public sealed interface ComponentPath {

    static ComponentPath leaf(GuiEventListener component) {
        return new Leaf(component);
    }

    /** Prepends {@code container}; a missing child path stays missing. */
    static @Nullable ComponentPath path(ContainerEventHandler container, @Nullable ComponentPath childPath) {
        return childPath == null ? null : new Path(container, childPath);
    }

    GuiEventListener component();

    GuiEventListener leafComponent();

    /** Focuses (or unfocuses) every element along the path, telling each container which child holds focus. */
    void applyFocus(boolean focused);

    record Leaf(GuiEventListener component) implements ComponentPath {

        @Override
        public GuiEventListener leafComponent() {
            return this.component;
        }

        @Override
        public void applyFocus(boolean focused) {
            this.component.setFocused(focused);
        }

    }

    record Path(ContainerEventHandler component, ComponentPath childPath) implements ComponentPath {

        @Override
        public GuiEventListener leafComponent() {
            return this.childPath.leafComponent();
        }

        @Override
        public void applyFocus(boolean focused) {
            this.component.setFocused(focused ? this.childPath.component() : null);
            this.childPath.applyFocus(focused);
        }

    }

}
