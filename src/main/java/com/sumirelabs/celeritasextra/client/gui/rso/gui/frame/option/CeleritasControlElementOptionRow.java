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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/SodiumControlElementOptionRow.java.
 * Wraps Celeritas's ControlElement instead of Sodium's. Celeritas elements have fixed bounds and no keyboard or focus support, so the element is rebuilt on relayout and the row draws its own focus border.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.util.Dim2i;
import org.taumc.celeritas.api.options.control.ControlElement;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

/**
 * Last-resort compatibility row for custom Celeritas controls. Celeritas's ControlElement owns the whole
 * row, so this wrapper delegates row rendering and input to it instead of mixing it into RSO's row
 * chrome.
 */
final class CeleritasControlElementOptionRow extends BaseWidget implements OptionRow {

    private final Option<?> option;
    private ControlElement<?> element;

    CeleritasControlElementOptionRow(LayoutBounds dim, Option<?> option) {
        super(dim);
        this.option = option;
        this.element = this.createElement(dim);
    }

    @Override
    public Option<?> getOption() {
        return this.option;
    }

    @Override
    public void setDim(LayoutBounds dim) {
        super.setDim(dim);
        this.element = this.createElement(dim);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.element.render(context, mouseX, mouseY, delta);
        if (this.shouldRenderFocusBorder(this.isFocused())) {
            this.drawBorder(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), GuiThemes.OPTION_FOCUS_BORDER);
        }
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        return this.element.mouseClicked(context, mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(InteractionContext context, double mouseX, double mouseY, int button) {
        return this.element.mouseReleased(context, mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(InteractionContext context, double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return this.element.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(InteractionContext context, double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return this.element.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.element.isMouseOver(mouseX, mouseY);
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent navigation) {
        return this.isFocused() || !this.option.isAvailable() ? null : ComponentPath.leaf(this);
    }

    @Override
    public void releaseActionButtonLayoutHold() {
    }

    @Override
    public boolean handleBackNavigation() {
        return false;
    }

    @Override
    public boolean undoFocusedActionButton(InteractionContext context) {
        return false;
    }

    @Override
    public void clearActionButtonFocus() {
    }

    private ControlElement<?> createElement(LayoutBounds dim) {
        return this.option.getControl().createElement(new Dim2i(dim.x(), dim.y(), dim.width(), dim.height()));
    }

}
