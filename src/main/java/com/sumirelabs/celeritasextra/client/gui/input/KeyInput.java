/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.input;

import org.lwjgl.input.Keyboard;

/**
 * One key press as Minecraft 1.12.2 reports it to {@code GuiScreen.keyTyped}, with the modifier state
 * captured when it arrived. Stands in for the modern {@code KeyEvent} that the ported widgets expect.
 *
 * @param key       LWJGL 2 key code ({@link Keyboard}{@code .KEY_*})
 * @param character the typed character, or {@code '\0'} when the key types nothing
 * @param control   Ctrl, or Cmd on macOS, as {@code GuiScreen.isCtrlKeyDown()} reports it
 */
public record KeyInput(int key, char character, boolean shift, boolean control, boolean alt) {

    public static KeyInput of(int key) {
        return new KeyInput(key, '\0', false, false, false);
    }

    public boolean hasShiftDown() {
        return this.shift;
    }

    public boolean hasControlDown() {
        return this.control;
    }

    public boolean hasAltDown() {
        return this.alt;
    }

    /** Enter, numpad Enter or Space: the keys that press a focused control. */
    public boolean isSelection() {
        return this.key == Keyboard.KEY_RETURN || this.key == Keyboard.KEY_NUMPADENTER || this.key == Keyboard.KEY_SPACE;
    }

    public boolean isConfirmation() {
        return this.key == Keyboard.KEY_RETURN || this.key == Keyboard.KEY_NUMPADENTER;
    }

    public boolean isEscape() {
        return this.key == Keyboard.KEY_ESCAPE;
    }

    public boolean isLeft() {
        return this.key == Keyboard.KEY_LEFT;
    }

    public boolean isRight() {
        return this.key == Keyboard.KEY_RIGHT;
    }

    public boolean isSelectAll() {
        return this.isShortcut(Keyboard.KEY_A);
    }

    public boolean isCopy() {
        return this.isShortcut(Keyboard.KEY_C);
    }

    public boolean isPaste() {
        return this.isShortcut(Keyboard.KEY_V);
    }

    public boolean isCut() {
        return this.isShortcut(Keyboard.KEY_X);
    }

    private boolean isShortcut(int letter) {
        return this.key == letter && this.control && !this.shift && !this.alt;
    }

}
