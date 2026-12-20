/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.input;

import java.util.function.BooleanSupplier;

import javax.annotation.Nullable;

import org.lwjgl.input.Mouse;

/** Polled mouse button state, replaceable in tests where LWJGL's mouse is never created. */
public final class MouseState {

    private static final BooleanSupplier LWJGL_LEFT_BUTTON = () -> Mouse.isCreated() && Mouse.isButtonDown(0);

    private static BooleanSupplier leftButton = LWJGL_LEFT_BUTTON;

    private MouseState() {}

    public static boolean isLeftButtonDown() {
        return leftButton.getAsBoolean();
    }

    /** Replaces the left button source; {@code null} restores LWJGL polling. */
    public static void setLeftButtonSource(@Nullable BooleanSupplier source) {
        leftButton = source == null ? LWJGL_LEFT_BUTTON : source;
    }

}
