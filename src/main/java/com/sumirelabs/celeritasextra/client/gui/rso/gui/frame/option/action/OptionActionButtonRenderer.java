/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2021 FlashyReese
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 *
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/action/OptionActionButtonRenderer.java.
 * Drawn through Celeritas DrawContext; the disabled icon tint goes through TintedBlit; no cursor shapes on 1.12.2.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.action;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;

import com.sumirelabs.celeritasextra.client.gui.draw.TintedBlit;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

final class OptionActionButtonRenderer {

    private static final int ICON_SIZE = 10;
    private static final int BACKGROUND = 0x66000000;
    private static final int BACKGROUND_HOVERED = 0xA0000000;
    private static final int BACKGROUND_DISABLED = 0x33000000;
    private static final int BORDER_FOCUSED = 0xFFFFFFFF;
    private static final int ICON_TINT_DISABLED = 0x66FFFFFF;

    private OptionActionButtonRenderer() {}

    static LayoutBounds buttonBounds(LayoutBounds rowBounds, int buttonsFromRight) {
        int size = rowBounds.height();
        int x = rowBounds.getLimitX() - size * buttonsFromRight;
        return new LayoutBounds(x, rowBounds.y(), size, size);
    }

    /** @param icon texture location, such as {@code celeritasextra:textures/gui/reset_to_default.png} */
    static void render(DrawContext context, String icon, LayoutBounds buttonBounds, int mouseX, int mouseY, boolean focused, boolean active) {
        boolean hovered = active && buttonBounds.contains(mouseX, mouseY);
        context.fill(buttonBounds.x(), buttonBounds.y(), buttonBounds.getLimitX(), buttonBounds.getLimitY(), active ? (hovered ? BACKGROUND_HOVERED : BACKGROUND) : BACKGROUND_DISABLED);

        if (focused && BaseWidget.isKeyboardFocusVisible()) {
            BaseWidget.border(context, buttonBounds.x(), buttonBounds.y(), buttonBounds.getLimitX(), buttonBounds.getLimitY(), BORDER_FOCUSED);
        }

        int iconX = buttonBounds.getCenterX() - ICON_SIZE / 2;
        int iconY = buttonBounds.getCenterY() - ICON_SIZE / 2;
        TintedBlit.blit(context, icon, iconX, iconY, ICON_SIZE, ICON_SIZE, active ? 0xFFFFFFFF : ICON_TINT_DISABLED);
    }

}
