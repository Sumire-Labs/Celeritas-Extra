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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/EnumOptionRow.java.
 * Celeritas cycling controls, which may hold any value type and list only allowed values; no narration, cursor shapes or Controlify guides.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.Objects;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.CyclingSpec;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;

final class EnumOptionRow<E> extends AbstractOptionRow {

    private static final int MAX_CONTENT_WIDTH = 70;

    private final Option<E> option;
    private final CyclingSpec<E> values;

    EnumOptionRow(LayoutBounds dim, GuiTheme theme, OptionStateStore optionStateStore, Option<E> option, CyclingSpec<E> values) {
        super(dim, theme, optionStateStore, option);
        this.option = option;
        this.values = values;
    }

    @Override
    public Option<E> getOption() {
        return this.option;
    }

    @Override
    protected int controlContentWidth() {
        return Math.min(MAX_CONTENT_WIDTH, this.font.getStringWidth(this.displayValue()));
    }

    @Override
    protected void renderControl(DrawContext context, int mouseX, int mouseY) {
        TextComponent value = this.displayValue();
        int valueWidth = this.font.getStringWidth(value);
        int x = this.rightAlignedControlX(valueWidth);
        int y = this.centeredTextY();

        this.drawString(context, value, x, y, 0xFFFFFFFF);
    }

    @Override
    protected boolean controlMouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        boolean reverse = context.isSpecialKeyDown(InteractionContext.SpecialKey.SHIFT);
        if (button == 1) {
            if (!RsoConfig.config().isReverseCyclingControls()) {
                return false;
            }

            reverse = true;
        } else if (button != 0) {
            return false;
        }

        if (!this.option.isAvailable()
            || !this.isMouseOverRow(mouseX, mouseY)) {
            return false;
        }

        this.cycleControl(context, reverse);

        return true;
    }

    @Override
    protected boolean controlKeyPressed(InteractionContext context, KeyInput input) {
        if (!this.isRowFocused() || !input.isSelection()) {
            return false;
        }

        this.cycleControl(context, input.hasShiftDown());

        return true;
    }

    @Override
    protected boolean activateControl(InteractionContext context) {
        this.cycleControl(context, context.isSpecialKeyDown(InteractionContext.SpecialKey.SHIFT));

        return true;
    }

    private TextComponent displayValue() {
        TextComponent value = this.values.nameOf(this.option.getValue());

        return this.option.isAvailable() ? value : this.formatDisabledControlValue(value);
    }

    private void cycleControl(InteractionContext context, boolean reverse) {
        E nextValue = this.nextValue(reverse);
        if (Objects.equals(nextValue, this.option.getValue())) {
            return;
        }

        this.option.setValue(nextValue);
        this.playClickSound(context);
    }

    private E nextValue(boolean reverse) {
        int count = this.values.values().size();
        int valueIndex = Math.max(0, this.values.indexOf(this.option.getValue()));

        valueIndex = reverse
            ? (valueIndex + count - 1) % count
            : (valueIndex + 1) % count;

        return this.values.values().get(valueIndex);
    }

}
