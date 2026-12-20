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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/widget/FlatButtonWidget.java.
 * Celeritas input types; the Controlify-only tryPress and label decorator are omitted.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.widget;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;

public class FlatButtonWidget extends BaseWidget {

    public static final GuiTheme DEFAULT_THEME = GuiThemes.DEFAULT_BUTTON;

    private final TextComponent label;
    private final Runnable action;
    private final boolean drawBackground;
    private final boolean drawFrame;
    private final boolean leftAlign;
    private final GuiTheme theme;
    private boolean selected;
    private boolean enabled = true;
    private boolean visible = true;

    public FlatButtonWidget(LayoutBounds dim, TextComponent label, Runnable action, boolean drawBackground, boolean leftAlign) {
        this(dim, label, action, drawBackground, !drawBackground, leftAlign, DEFAULT_THEME);
    }

    public FlatButtonWidget(LayoutBounds dim, TextComponent label, Runnable action, boolean drawBackground, boolean drawFrame, boolean leftAlign, GuiTheme theme) {
        super(dim);
        this.label = label;
        this.action = action;
        this.drawBackground = drawBackground;
        this.drawFrame = drawFrame;
        this.leftAlign = leftAlign;
        this.theme = theme;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (!this.visible) {
            return;
        }

        this.hovered = this.isMouseOver(mouseX, mouseY);

        if (this.drawBackground) {
            this.drawRect(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), this.backgroundColor());
        }

        int textWidth = this.font.getStringWidth(this.label);
        int textX = this.leftAlign ? this.getX() + 8 : this.getCenterX() - textWidth / 2;
        int textY = this.getCenterY() - this.font.lineHeight() / 2;

        this.drawString(context, this.label, textX, textY, this.textColor());

        if (this.enabled && this.selected) {
            this.drawRect(context, this.getX(), this.getLimitY() - 1, this.getLimitX(), this.getLimitY(), GuiThemes.SELECTED_UNDERLINE);
        }

        if (this.drawFrame || (this.enabled && this.shouldRenderFocusBorder())) {
            this.drawBorder(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), GuiThemes.FLAT_BUTTON_FOCUS_BORDER);
        }
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        if (!this.enabled || !this.visible || button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        this.doAction(context);
        return true;
    }

    @Override
    public boolean keyPressed(InteractionContext context, KeyInput input) {
        if (!this.enabled || !this.visible || !this.isFocused() || !input.isSelection()) {
            return false;
        }

        this.doAction(context);
        return true;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return this.enabled && this.visible ? super.nextFocusPath(event) : null;
    }

    @Override
    public boolean isActive() {
        return this.enabled && this.visible;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public boolean isVisible() {
        return this.visible;
    }

    private int backgroundColor() {
        if (!this.enabled) {
            return this.theme.bgInactive;
        }
        return this.hovered ? this.theme.bgHighlight : this.theme.bgDefault;
    }

    private int textColor() {
        return this.enabled ? this.theme.themeLighter : this.theme.themeDarker;
    }

    private void doAction(InteractionContext context) {
        this.action.run();
        this.playClickSound(context);
    }

}
