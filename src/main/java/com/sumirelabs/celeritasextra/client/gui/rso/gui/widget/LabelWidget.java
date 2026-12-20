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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/widget/LabelWidget.java.
 * Celeritas text and input types; collapse keys are Celeritas OptionIdentifiers; no Controlify guides.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.widget;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;

public class LabelWidget extends BaseWidget {

    private static final int TEXT_PADDING = 5;
    private static final int CHEVRON_GAP = 4;
    private static final String CHEVRON_COLLAPSED = "\u25B6";
    private static final String CHEVRON_EXPANDED = "\u25BC";

    private final TextComponent text;
    private final int color;
    private final @Nullable GuiTheme theme;
    private final @Nullable OptionIdentifier<?> collapseKey;
    private final @Nullable Runnable onToggle;
    private boolean collapsed;

    public LabelWidget(LayoutBounds dim, TextComponent text, int color) {
        this(dim, text, color, null, null, null, false);
    }

    public LabelWidget(LayoutBounds dim, TextComponent text, int color, @Nullable OptionIdentifier<?> collapseKey, @Nullable Runnable onToggle, boolean collapsed) {
        this(dim, text, color, null, collapseKey, onToggle, collapsed);
    }

    public LabelWidget(LayoutBounds dim, TextComponent text, int color, @Nullable GuiTheme theme, @Nullable OptionIdentifier<?> collapseKey, @Nullable Runnable onToggle, boolean collapsed) {
        super(dim);
        this.text = text;
        this.color = color;
        this.theme = theme;
        this.collapseKey = collapseKey;
        this.onToggle = onToggle;
        this.collapsed = collapsed;
    }

    public @Nullable OptionIdentifier<?> collapseKey() {
        return this.collapseKey;
    }

    public void setCollapsed(boolean collapsed) {
        this.collapsed = collapsed;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (this.onToggle == null) {
            int textWidth = this.getStringWidth(this.text);
            int x = this.getCenterX() - (textWidth / 2);
            this.drawString(context, this.text, x, this.getY(), this.color);
            return;
        }

        this.hovered = this.isMouseOver(mouseX, mouseY);

        if (this.theme != null) {
            this.drawRect(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), this.hovered ? this.theme.bgHighlight : this.theme.bgDefault);
        }

        int textY = (int) (this.getY() + Math.ceil((double) (this.getHeight() - this.font.lineHeight()) / 2));
        String chevron = this.collapsed ? CHEVRON_COLLAPSED : CHEVRON_EXPANDED;
        int chevronX = this.getX() + TEXT_PADDING;
        this.drawString(context, chevron, chevronX, textY, this.color);
        this.drawString(context, this.text, chevronX + this.font.getStringWidth(chevron) + CHEVRON_GAP, textY, this.color);

        if (this.shouldRenderFocusBorder()) {
            this.drawBorder(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), GuiThemes.OPTION_FOCUS_BORDER);
        }
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        if (this.onToggle != null && button == 0 && this.isMouseOver(mouseX, mouseY)) {
            this.onToggle.run();
            this.playClickSound(context);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(InteractionContext context, KeyInput input) {
        if (this.onToggle != null && this.isFocused() && input.isSelection()) {
            this.onToggle.run();
            this.playClickSound(context);
            return true;
        }
        return false;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        if (this.onToggle == null || this.isFocused()) {
            return null;
        }
        return ComponentPath.leaf(this);
    }

    @Override
    public boolean isActive() {
        return this.onToggle != null;
    }

    @Override
    public boolean isFocused() {
        return this.onToggle != null && this.focused;
    }

    @Override
    public void setFocused(boolean focused) {
        if (this.onToggle != null) {
            this.focused = focused;
        }
    }

}
