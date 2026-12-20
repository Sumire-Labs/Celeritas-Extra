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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/widget/BaseWidget.java.
 * Built on Celeritas DrawContext and the GuiEventListener/ComponentPath focus layer; no narration or cursor shapes on 1.12.2.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.widget;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.gui.widgets.AbstractWidget;
import org.taumc.celeritas.impl.gui.VintageDrawContext;

import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenRectangle;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;

/**
 * Upstream renders with the shadowed text default of modern {@code GuiGraphics}; the helpers here keep that.
 * Font metrics come from one shared {@link FontMetricsProvider}, which the options screen installs.
 */
public abstract class BaseWidget extends AbstractWidget implements GuiEventListener {

    private static @Nullable FontMetricsProvider fontMetrics;
    private static boolean keyboardFocusVisible;

    protected final FontMetricsProvider font;
    protected boolean focused;
    protected boolean hovered;
    private LayoutBounds dim;

    protected BaseWidget(LayoutBounds dim) {
        this.font = fontMetrics();
        this.dim = dim;
    }

    /** Installs the metrics used by widgets created afterwards; {@code null} falls back to a new Celeritas context. */
    public static void setFontMetrics(@Nullable FontMetricsProvider metrics) {
        fontMetrics = metrics;
    }

    private static FontMetricsProvider fontMetrics() {
        if (fontMetrics == null) {
            fontMetrics = new VintageDrawContext();
        }
        return fontMetrics;
    }

    public void setDim(LayoutBounds dim) {
        this.dim = dim;
    }

    public LayoutBounds getDimensions() {
        return this.dim;
    }

    public int getX() {
        return this.dim.x();
    }

    public int getY() {
        return this.dim.y();
    }

    public int getWidth() {
        return this.dim.width();
    }

    public int getHeight() {
        return this.dim.height();
    }

    public int getLimitX() {
        return this.dim.getLimitX();
    }

    public int getLimitY() {
        return this.dim.getLimitY();
    }

    public int getCenterX() {
        return this.dim.getCenterX();
    }

    public int getCenterY() {
        return this.dim.getCenterY();
    }

    public boolean isHovered() {
        return this.hovered;
    }

    public static boolean isKeyboardFocusVisible() {
        return keyboardFocusVisible;
    }

    public static void setKeyboardFocusVisible(boolean keyboardFocusVisible) {
        BaseWidget.keyboardFocusVisible = keyboardFocusVisible;
    }

    protected boolean shouldRenderFocusBorder() {
        return this.shouldRenderFocusBorder(this.isFocused());
    }

    protected boolean shouldRenderFocusBorder(boolean focused) {
        if (!focused) {
            return false;
        }
        return switch (RsoConfig.config().getFocusBorderMode()) {
            case ALWAYS -> true;
            case KEYBOARD -> isKeyboardFocusVisible();
            case NEVER -> false;
        };
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.dim.contains(mouseX, mouseY);
    }

    @Override
    public ScreenRectangle getRectangle() {
        return new ScreenRectangle(this.getX(), this.getY(), this.getWidth(), this.getHeight());
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return this.isFocused() ? null : ComponentPath.leaf(this);
    }

    @Override
    public boolean isFocused() {
        return this.focused;
    }

    @Override
    public void setFocused(boolean focused) {
        this.focused = focused;
    }

    protected void drawString(DrawContext context, String text, int x, int y, int color) {
        context.drawString(TextComponent.literal(text), x, y, color, true);
    }

    protected void drawString(DrawContext context, TextComponent text, int x, int y, int color) {
        context.drawString(text, x, y, color, true);
    }

    protected void drawCenteredString(DrawContext context, TextComponent text, int x, int y, int color) {
        context.drawString(text, x - this.font.getStringWidth(text) / 2, y, color, true);
    }

    protected int getStringWidth(TextComponent text) {
        return this.font.getStringWidth(text);
    }

    protected void drawRect(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        context.fill(x1, y1, x2, y2, color);
    }

    protected void drawBorder(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        border(context, x1, y1, x2, y2, color);
    }

    public static void border(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        context.fill(x1, y1, x2, y1 + 1, color);
        context.fill(x1, y2 - 1, x2, y2, color);
        context.fill(x1, y1, x1 + 1, y2, color);
        context.fill(x2 - 1, y1, x2, y2, color);
    }

    protected void playClickSound(InteractionContext context) {
        context.playClickSound();
    }

    protected String truncateTextToFit(String text, int maxWidth) {
        String ellipsis = "...";
        int ellipsisWidth = this.font.getStringWidth(ellipsis);

        if (this.font.getStringWidth(text) <= maxWidth) {
            return text;
        }

        maxWidth -= ellipsisWidth;
        int high = text.length() - ellipsis.length();
        int low = 1;

        while (high - low > 1) {
            int mid = (high + low) / 2;
            if (this.font.getStringWidth(text.substring(0, mid)) > maxWidth) {
                high = mid;
            } else {
                low = mid;
            }
        }

        return text.substring(0, low).trim() + ellipsis;
    }

}
