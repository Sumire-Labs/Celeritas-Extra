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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/BooleanOptionRow.java.
 * Celeritas tick-box options, DrawContext and InteractionContext; no narration, cursor shapes or Controlify guides.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;

final class BooleanOptionRow extends AbstractOptionRow {

    private static final int CONTENT_WIDTH = 30;
    private static final int CHECKBOX_SIZE = 10;
    private static final int DISABLED_CORNER_SIZE = 3;
    private static final int DISABLED_COLOR = 0xFFAAAAAA;

    private final Option<Boolean> option;

    BooleanOptionRow(LayoutBounds dim, GuiTheme theme, OptionStateStore optionStateStore, Option<Boolean> option) {
        super(dim, theme, optionStateStore, option);
        this.option = option;
    }

    @Override
    public Option<Boolean> getOption() {
        return this.option;
    }

    @Override
    protected int controlContentWidth() {
        return CONTENT_WIDTH;
    }

    @Override
    protected void renderControl(DrawContext context, int mouseX, int mouseY) {
        LayoutBounds checkboxDim = this.checkboxDim();
        boolean enabled = this.option.isAvailable();
        boolean checked = this.isChecked();
        int color = this.checkboxColor(enabled, checked);

        if (checked) {
            this.drawRect(
                context,
                checkboxDim.x() + 2,
                checkboxDim.y() + 2,
                checkboxDim.getLimitX() - 2,
                checkboxDim.getLimitY() - 2,
                color
            );
        }

        if (enabled) {
            this.drawBorder(context, checkboxDim.x(), checkboxDim.y(), checkboxDim.getLimitX(), checkboxDim.getLimitY(), color);
        } else {
            this.drawDisabledCorners(context, checkboxDim, color);
        }
    }

    @Override
    protected boolean activateControl(InteractionContext context) {
        if (!this.option.isAvailable()) {
            return false;
        }

        this.option.setValue(!this.isChecked());
        this.playClickSound(context);

        return true;
    }

    private boolean isChecked() {
        return Boolean.TRUE.equals(this.option.getValue());
    }

    private LayoutBounds checkboxDim() {
        int x = this.rightAlignedControlX(CHECKBOX_SIZE);
        int y = this.getDimensions().getCenterY() - CHECKBOX_SIZE / 2;

        return new LayoutBounds(x, y, CHECKBOX_SIZE, CHECKBOX_SIZE);
    }

    private int checkboxColor(boolean enabled, boolean checked) {
        if (!enabled) {
            return DISABLED_COLOR;
        }

        return checked ? this.theme.theme : 0xFFFFFFFF;
    }

    private void drawDisabledCorners(DrawContext context, LayoutBounds dim, int color) {
        int size = DISABLED_CORNER_SIZE;
        this.drawRect(context, dim.x(), dim.y(), dim.x() + size, dim.y() + 1, color);
        this.drawRect(context, dim.x(), dim.y(), dim.x() + 1, dim.y() + size, color);
        this.drawRect(context, dim.getLimitX() - size, dim.y(), dim.getLimitX(), dim.y() + 1, color);
        this.drawRect(context, dim.getLimitX() - 1, dim.y(), dim.getLimitX(), dim.y() + size, color);
        this.drawRect(context, dim.x(), dim.getLimitY() - 1, dim.x() + size, dim.getLimitY(), color);
        this.drawRect(context, dim.x(), dim.getLimitY() - size, dim.x() + 1, dim.getLimitY(), color);
        this.drawRect(context, dim.getLimitX() - size, dim.getLimitY() - 1, dim.getLimitX(), dim.getLimitY(), color);
        this.drawRect(context, dim.getLimitX() - 1, dim.getLimitY() - size, dim.getLimitX(), dim.getLimitY(), color);
    }

}
