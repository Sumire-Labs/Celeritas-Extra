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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/AbstractOptionRow.java.
 * Celeritas Option, DrawContext and InteractionContext; no narration, cursor shapes, Controlify guides or hidden controls.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.List;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.gui.framework.TextFormattingStyle;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.input.ContainerEventHandler;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.input.MouseState;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.action.OptionActionButtonController;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

abstract class AbstractOptionRow extends BaseWidget implements ContainerEventHandler, OptionRow {

    protected static final int CONTROL_RIGHT_PADDING = 6;
    private static final int SEARCH_RESULT_MARKER = 0x66FFFFFF;
    private static final int SEARCH_RESULT_MARKER_WIDTH = 2;
    private static final String FORMAT_ITALIC = "\u00A7o";
    private static final String FORMAT_WHITE = "\u00A7f";
    private static final String FORMAT_DISABLED = "\u00A77\u00A7m";

    protected final OptionActionButtonController actionButtons;
    protected final GuiTheme theme;
    private final OptionStateStore optionStateStore;
    private final Option<?> option;
    private boolean rowFocused;
    private boolean dragging;

    AbstractOptionRow(LayoutBounds dim, GuiTheme theme, OptionStateStore optionStateStore, Option<?> option) {
        super(dim);
        this.theme = theme;
        this.optionStateStore = optionStateStore;
        this.option = option;
        this.actionButtons = new OptionActionButtonController(
            this::visibleBounds,
            () -> this.option
        );
    }

    @Override
    public Option<?> getOption() {
        return this.option;
    }

    private int getContentWidth() {
        return this.controlContentWidth() + this.actionButtons.actionButtonWidth();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (!MouseState.isLeftButtonDown()) {
            this.releaseMouseHold();
            this.actionButtons.releaseLayoutHold();
        }

        this.prepareRender(mouseX, mouseY);
        this.renderRow(context, mouseX, mouseY);
        this.renderControl(context, mouseX, mouseY);
        this.actionButtons.render(context, mouseX, mouseY);
    }

    @Override
    public final boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        return this.actionButtons.mouseClicked(context, mouseX, mouseY, button)
            || this.controlMouseClicked(context, mouseX, mouseY, button);
    }

    @Override
    public final boolean keyPressed(InteractionContext context, KeyInput input) {
        return this.actionButtons.keyPressedFocusedChild(context, input)
            || this.controlKeyPressed(context, input);
    }

    protected boolean controlMouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        return this.tryActivateControl(context, mouseX, mouseY, button);
    }

    protected boolean controlKeyPressed(InteractionContext context, KeyInput input) {
        return this.rowFocused && input.isSelection() && this.activateControl(context);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return super.isMouseOver(mouseX, mouseY)
            || this.actionButtons.isMouseOver(mouseX, mouseY);
    }

    @Override
    public boolean isFocused() {
        return this.rowFocused || this.actionButtons.getFocused() != null;
    }

    @Override
    public void setFocused(boolean focused) {
        this.rowFocused = focused;
        if (!focused) {
            this.actionButtons.clearFocus();
            this.onControlFocusLost();
        }
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent navigation) {
        OptionActionButtonController.FocusPathResult result = this.actionButtons
            .nextFocusPath(this, this, this.rowFocused, navigation);
        if (result.handled()) {
            return result.path();
        }

        if (!this.getOption().isAvailable() || this.isFocused()) {
            return null;
        }

        return ComponentPath.leaf(this);
    }

    @Override
    public @Nullable ComponentPath getCurrentFocusPath() {
        return this.actionButtons.currentFocusPath(this, this, this.rowFocused);
    }

    @Override
    public boolean isDragging() {
        return this.dragging;
    }

    @Override
    public void setDragging(boolean dragging) {
        this.dragging = dragging;
    }

    @Override
    public @Nullable GuiEventListener getFocused() {
        return this.actionButtons.getFocused();
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        this.actionButtons.setFocused(focused);
        if (focused != null) {
            this.rowFocused = false;
            this.onControlFocusLost();
        }
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return this.actionButtons.children();
    }

    @Override
    public void releaseActionButtonLayoutHold() {
        this.actionButtons.releaseLayoutHold();
    }

    @Override
    public boolean handleBackNavigation() {
        return false;
    }

    @Override
    public boolean undoFocusedActionButton(InteractionContext context) {
        return this.actionButtons.undoFocusedButton(context);
    }

    @Override
    public void clearActionButtonFocus() {
        this.actionButtons.clearFocus();
    }

    protected int controlLimitX() {
        return this.getLimitX() - this.actionButtons.actionButtonWidth();
    }

    protected boolean isRowFocused() {
        return this.rowFocused;
    }

    protected boolean isMouseOverRow(double mouseX, double mouseY) {
        return mouseX >= this.getX()
            && mouseX < this.controlLimitX()
            && mouseY >= this.getY()
            && mouseY < this.getLimitY();
    }

    protected int centeredTextY() {
        return (int) (this.getY() + Math.ceil((double) (this.getHeight() - this.font.lineHeight()) / 2));
    }

    protected int rightAlignedControlX(int width) {
        return this.controlLimitX() - CONTROL_RIGHT_PADDING - width;
    }

    protected void prepareRender(int mouseX, int mouseY) {
    }

    protected void releaseMouseHold() {
    }

    protected void onControlFocusLost() {
    }

    protected TextComponent formatDisabledControlValue(TextComponent value) {
        return value.withStyle(TextFormattingStyle.GRAY, TextFormattingStyle.ITALIC);
    }

    protected abstract int controlContentWidth();

    protected abstract void renderControl(DrawContext context, int mouseX, int mouseY);

    protected abstract boolean activateControl(InteractionContext context);

    private void renderRow(DrawContext context, int mouseX, int mouseY) {
        Option<?> option = this.getOption();
        String label = this.truncateLabel(this.font.extractString(option.getName()));
        String formattedLabel = this.formatLabel(option, label);
        int rowLimitX = this.controlLimitX();
        OptionUiState optionUiState = this.optionUiState();
        boolean selectedSearchResult = this.isSelectedSearchResult(optionUiState);

        this.hovered = this.isMouseOverRow(mouseX, mouseY);
        this.drawRect(
            context,
            this.getX(),
            this.getY(),
            rowLimitX,
            this.getLimitY(),
            this.hovered || selectedSearchResult ? 0xE0000000 : 0x40000000
        );
        this.renderSearchResultMarker(context, optionUiState);
        this.drawString(context, formattedLabel, this.getX() + CONTROL_RIGHT_PADDING, this.centeredTextY(), 0xFFFFFFFF);

        int borderColor = this.rowBorderColor(optionUiState);
        if (borderColor != 0) {
            this.drawBorder(context, this.getX(), this.getY(), rowLimitX, this.getLimitY(), borderColor);
        }
    }

    private void renderSearchResultMarker(DrawContext context, @Nullable OptionUiState optionUiState) {
        if (optionUiState == null || !optionUiState.isHighlighted() || optionUiState.isSelected()) {
            return;
        }

        this.drawRect(context, this.getX(), this.getY(), this.getX() + SEARCH_RESULT_MARKER_WIDTH, this.getLimitY(), SEARCH_RESULT_MARKER);
    }

    private int rowBorderColor(@Nullable OptionUiState optionUiState) {
        if (this.shouldRenderFocusBorder(this.isRowFocused())) {
            return GuiThemes.OPTION_FOCUS_BORDER;
        }

        return this.isSelectedSearchResult(optionUiState) ? GuiThemes.OPTION_FOCUS_BORDER : 0;
    }

    private boolean isSelectedSearchResult(@Nullable OptionUiState optionUiState) {
        return optionUiState != null && optionUiState.isHighlighted() && optionUiState.isSelected();
    }

    private @Nullable OptionUiState optionUiState() {
        OptionIdentifier<?> id = CeleritasOptions.id(this.option);
        if (id == null) {
            return null;
        }

        return this.optionStateStore.optionUiState(id);
    }

    private String truncateLabel(String label) {
        return this.truncateTextToFit(label, this.getWidth() - this.getContentWidth() - 20);
    }

    private String formatLabel(Option<?> option, String label) {
        String formattedLabel;

        if (option.isAvailable()) {
            formattedLabel = option.hasChanged()
                ? FORMAT_ITALIC + label
                : FORMAT_WHITE + label;
        } else {
            formattedLabel = FORMAT_DISABLED + label;
        }

        return formattedLabel;
    }

    private boolean tryActivateControl(InteractionContext context, double mouseX, double mouseY, int button) {
        return button == 0
            && this.isMouseOverRow(mouseX, mouseY)
            && this.activateControl(context);
    }

    private LayoutBounds visibleBounds() {
        return this.getDimensions();
    }

}
