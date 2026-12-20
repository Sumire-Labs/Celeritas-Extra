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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/tab/TabButtonWidget.java.
 * Celeritas: the mod theme is the shared GuiTheme in ModOptions; narration is dropped.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

final class TabButtonWidget extends BaseWidget {

    private static final int TEXT_X = 10;
    private static final int SELECTION_WIDTH = 2;

    private final Tab<?> tab;
    private final GuiTheme theme;
    private final Runnable action;
    private boolean selected;

    TabButtonWidget(LayoutBounds dim, Tab<?> tab, boolean selected, Runnable action) {
        super(dim);
        this.tab = tab;
        this.selected = selected;
        this.action = action;
        this.theme = RsoConfig.config().isColorThemes()
            ? tab.getModOptions().theme()
            : GuiThemes.DEFAULT_BUTTON;
    }

    void setSelected(boolean selected) {
        this.selected = selected;
    }

    Tab<?> tab() {
        return this.tab;
    }

    boolean isSelected() {
        return this.selected;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.hovered = this.isMouseOver(mouseX, mouseY);
        this.drawRect(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), this.backgroundColor());

        TextComponent label = this.tab.getTitle();
        int textY = this.getCenterY() - this.font.lineHeight() / 2;
        this.drawString(context, label, this.getX() + TEXT_X, textY, this.textColor());

        if (this.selected) {
            this.drawRect(context, this.getX(), this.getY(), this.getX() + SELECTION_WIDTH, this.getLimitY(), this.theme.theme);
        }

        if (this.shouldRenderFocusBorder()) {
            this.drawBorder(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), GuiThemes.OPTION_FOCUS_BORDER);
        }
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        if (button == 0 && this.isMouseOver(mouseX, mouseY)) {
            this.doAction(context);
            return true;
        }

        return false;
    }

    @Override
    public boolean keyPressed(InteractionContext context, KeyInput input) {
        if (this.isFocused() && input.isSelection()) {
            this.doAction(context);
            return true;
        }

        return false;
    }

    private void doAction(InteractionContext context) {
        this.action.run();
        this.playClickSound(context);
    }

    private int backgroundColor() {
        return this.hovered ? this.theme.bgHighlight : this.theme.bgDefault;
    }

    private int textColor() {
        if (!RsoConfig.config().isColorThemes()) {
            return this.theme.themeLighter;
        }

        if (this.selected) {
            return this.theme.themeLighter;
        }

        return this.hovered ? this.theme.theme : this.theme.themeDarker;
    }

}
