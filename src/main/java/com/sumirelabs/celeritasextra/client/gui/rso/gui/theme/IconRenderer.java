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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/theme/IconRenderer.java.
 * Drawn through Celeritas DrawContext; the monochrome tint goes through TintedBlit (fixed-function colour on 1.12.2).
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.theme;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;

import com.sumirelabs.celeritasextra.client.gui.draw.TintedBlit;

public final class IconRenderer {

    private IconRenderer() {}

    /**
     * Draws the whole texture as a square icon inset by {@code spacing} and returns the horizontal space it took.
     *
     * @param icon texture location, such as {@code celeritasextra:textures/gui/icon.png}
     */
    public static int renderIconWithSpacing(DrawContext context, String icon, int color, boolean monochrome, int x, int y, int height, int spacing) {
        int iconSize = height - spacing * 2;
        int iconX = x + spacing;
        int iconY = y + height / 2 - iconSize / 2;

        TintedBlit.blit(context, icon, iconX, iconY, iconSize, iconSize, monochrome ? color : 0xFFFFFFFF);

        return spacing * 2 + iconSize;
    }

}
