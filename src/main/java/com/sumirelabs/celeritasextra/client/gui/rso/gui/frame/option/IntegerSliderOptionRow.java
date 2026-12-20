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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/IntegerSliderOptionRow.java.
 * Celeritas slider controls, DrawContext and InteractionContext; no narration, cursor shapes or Controlify guides.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.SliderSpec;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

final class IntegerSliderOptionRow extends AbstractOptionRow {

    private static final int SLIDER_WIDTH = 90;
    private static final int TRACK_HEIGHT = 10;
    private static final int THUMB_WIDTH = 4;
    private static final int VALUE_GAP = 6;

    private final Option<Integer> option;
    private final SliderSpec slider;
    private double thumbPosition;
    private boolean sliderHeld;
    private boolean editMode;
    private boolean drawSlider;
    private int contentWidth;

    IntegerSliderOptionRow(LayoutBounds dim, GuiTheme theme, OptionStateStore optionStateStore, Option<Integer> option, SliderSpec slider) {
        super(dim, theme, optionStateStore, option);
        this.option = option;
        this.slider = slider;
        this.thumbPosition = this.thumbPositionForValue(this.value());
        this.contentWidth = this.valueWidth();
    }

    @Override
    public Option<Integer> getOption() {
        return this.option;
    }

    @Override
    protected void prepareRender(int mouseX, int mouseY) {
        boolean canDrawSlider = this.option.isAvailable();
        this.drawSlider = canDrawSlider && (this.isMouseOverRow(mouseX, mouseY) || this.isRowFocused() || this.sliderHeld);
        int valueWidth = this.valueWidth();
        this.contentWidth = this.drawSlider ? SLIDER_WIDTH + VALUE_GAP + valueWidth : valueWidth;
    }

    @Override
    protected int controlContentWidth() {
        return this.contentWidth;
    }

    @Override
    protected void renderControl(DrawContext context, int mouseX, int mouseY) {
        TextComponent value = this.displayValue();
        int valueWidth = this.font.getStringWidth(value);
        int sliderX = this.sliderX();
        int sliderY = this.sliderY();

        if (this.drawSlider) {
            if (!this.sliderHeld) {
                this.thumbPosition = this.thumbPositionForValue(this.value());
            }

            int thumbX = sliderX + (int) (this.thumbPosition * SLIDER_WIDTH) - (THUMB_WIDTH / 2);
            int trackY = (int) (sliderY + (TRACK_HEIGHT / 2.0F) - 0.5D);

            this.drawRect(context, sliderX, trackY, sliderX + SLIDER_WIDTH, trackY + 1, this.theme.themeLighter);
            this.drawRect(context, thumbX, sliderY, thumbX + THUMB_WIDTH, sliderY + TRACK_HEIGHT, 0xFFFFFFFF);
            if (this.isRowFocused() && this.editMode && BaseWidget.isKeyboardFocusVisible()) {
                this.drawBorder(context, thumbX - 1, sliderY - 1, thumbX + THUMB_WIDTH + 1, sliderY + TRACK_HEIGHT + 1, 0xFFFFFFFF);
            }

            this.drawString(context, value, sliderX - valueWidth - VALUE_GAP, sliderY + (TRACK_HEIGHT / 2) - 4, 0xFFFFFFFF);
        } else {
            this.drawString(context, value, sliderX + SLIDER_WIDTH - valueWidth, sliderY + (TRACK_HEIGHT / 2) - 4, 0xFFFFFFFF);
        }
    }

    @Override
    protected boolean controlMouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        this.sliderHeld = false;
        if (!this.option.isAvailable()
            || button != 0
            || !this.isMouseOverRow(mouseX, mouseY)) {
            return false;
        }

        if (this.isMouseOverSlider(mouseX, mouseY)) {
            this.setValueFromMouse(mouseX);
            this.sliderHeld = true;
            this.actionButtons.holdLayout(true);
        }

        return true;
    }

    @Override
    public boolean mouseDragged(InteractionContext context, double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (!this.sliderHeld || button != 0 || !this.option.isAvailable()) {
            return false;
        }

        this.actionButtons.holdLayout(true);
        this.setValueFromMouse(mouseX);

        return true;
    }

    @Override
    public boolean mouseReleased(InteractionContext context, double mouseX, double mouseY, int button) {
        if (button != 0 || !this.sliderHeld) {
            return false;
        }

        this.sliderHeld = false;
        this.actionButtons.releaseLayoutHold();
        this.playClickSound(context);

        return true;
    }

    @Override
    public boolean mouseScrolled(InteractionContext context, double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!RsoConfig.config().isShiftScrollSliderAdjustments()
            || !this.option.isAvailable()
            || !context.isSpecialKeyDown(InteractionContext.SpecialKey.SHIFT)
            || !this.isMouseOverSlider(mouseX, mouseY)) {
            return false;
        }

        return this.adjustValue((int) verticalAmount);
    }

    @Override
    protected boolean controlKeyPressed(InteractionContext context, KeyInput input) {
        if (!this.isRowFocused()) {
            return false;
        }

        if (input.isSelection()) {
            this.editMode = !this.editMode;
            return true;
        }

        if (this.editMode) {
            if (input.isLeft()) {
                return this.adjustValue(-1);
            } else if (input.isRight()) {
                return this.adjustValue(1);
            }
        }

        return false;
    }

    @Override
    protected boolean activateControl(InteractionContext context) {
        this.editMode = !this.editMode;

        return true;
    }

    @Override
    public boolean handleBackNavigation() {
        if (!this.editMode) {
            return false;
        }

        this.editMode = false;
        return true;
    }

    @Override
    protected void releaseMouseHold() {
        this.sliderHeld = false;
    }

    @Override
    protected void onControlFocusLost() {
        this.editMode = false;
    }

    private int value() {
        Integer value = this.option.getValue();
        return value == null ? this.slider.min() : value;
    }

    private TextComponent displayValue() {
        TextComponent value = this.slider.format(this.value());

        return this.option.isAvailable() ? value : this.formatDisabledControlValue(value);
    }

    private int valueWidth() {
        return this.font.getStringWidth(this.displayValue());
    }

    private int sliderX() {
        return this.rightAlignedControlX(SLIDER_WIDTH);
    }

    private int sliderY() {
        return this.getDimensions().getCenterY() - TRACK_HEIGHT / 2;
    }

    private boolean isMouseOverSlider(double mouseX, double mouseY) {
        int sliderX = this.sliderX();
        int sliderY = this.sliderY();

        return mouseX >= sliderX
            && mouseX < sliderX + SLIDER_WIDTH
            && mouseY >= sliderY
            && mouseY < sliderY + TRACK_HEIGHT;
    }

    private double thumbPositionForValue(int value) {
        int min = this.slider.min();
        int max = this.slider.max();

        if (max == min) {
            return 0.0D;
        }

        return Math.clamp((double) (value - min) / (double) (max - min), 0.0D, 1.0D);
    }

    private int valueForThumbPosition() {
        int step = this.slider.step();
        int min = this.slider.min();
        int max = this.slider.max();

        return Math.clamp(min + step * (int) Math.round(this.thumbPosition * (max - min) / (double) step), min, max);
    }

    private void setValueFromMouse(double mouseX) {
        this.thumbPosition = Math.clamp((mouseX - this.sliderX()) / (double) SLIDER_WIDTH, 0.0D, 1.0D);
        this.option.setValue(this.valueForThumbPosition());
    }

    private boolean adjustValue(int direction) {
        if (direction == 0) {
            return false;
        }

        int value = this.value();
        int nextValue = Math.clamp(value + this.slider.step() * direction, this.slider.min(), this.slider.max());

        if (nextValue == value) {
            return false;
        }

        this.option.setValue(nextValue);
        this.thumbPosition = this.thumbPositionForValue(this.value());

        return true;
    }

}
