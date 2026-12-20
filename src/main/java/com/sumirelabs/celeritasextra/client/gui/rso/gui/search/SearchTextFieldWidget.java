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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/search/SearchTextFieldWidget.java.
 * Celeritas input and text types; option text is read through this widget's font; no cursor shapes.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.search;

import java.util.List;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionsScreenUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultOrder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.TextFieldWidget;

public class SearchTextFieldWidget extends TextFieldWidget {

    private static final int CLEAR_BUTTON_SIZE = 12;
    private static final int CLEAR_BUTTON_RIGHT_PADDING = 4;
    private static final int CLEAR_BUTTON_TEXT_GAP = 4;
    private static final TextComponent CLEAR_BUTTON_LABEL = TextComponent.literal("x");

    private final OptionSearch optionSearch;
    private final OptionsScreenUiState uiState;
    private final int tabDimHeight;
    private final Runnable refreshSearchResults;

    public SearchTextFieldWidget(LayoutBounds dim, List<ModOptions> modOptions, OptionsScreenUiState uiState, int tabDimHeight, Runnable refreshSearchResults) {
        super(dim, TextComponent.translatable("rso.search_bar_empty"));
        this.uiState = uiState;
        this.tabDimHeight = tabDimHeight;
        this.refreshSearchResults = refreshSearchResults;
        this.optionSearch = new OptionSearch(modOptions, this.font);

        String lastSearch = this.uiState.lastSearch().get();
        if (lastSearch != null && !lastSearch.trim().isEmpty()) {
            this.write(lastSearch);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        if (!this.showClearButton()) {
            return;
        }

        LayoutBounds buttonBounds = this.clearButtonBounds();
        boolean hovered = buttonBounds.contains(mouseX, mouseY);
        if (hovered) {
            this.drawRect(context, buttonBounds.x(), buttonBounds.y(), buttonBounds.getLimitX(), buttonBounds.getLimitY(), GuiThemes.DEFAULT_BUTTON.bgHighlight);
        }

        int textX = buttonBounds.getCenterX() - this.getStringWidth(CLEAR_BUTTON_LABEL) / 2;
        int textY = buttonBounds.getCenterY() - this.font.lineHeight() / 2;
        this.drawString(context, CLEAR_BUTTON_LABEL, textX, textY, hovered ? GuiThemes.DEFAULT_BUTTON.themeLighter : GuiThemes.DEFAULT_BUTTON.themeDarker);
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        if (button == 0 && this.showClearButton() && this.clearButtonBounds().contains(mouseX, mouseY)) {
            this.setFocused(true);
            this.onInteraction();
            this.clearText();
            return true;
        }

        return super.mouseClicked(context, mouseX, mouseY, button);
    }

    @Override
    public int getInnerWidth() {
        int width = super.getInnerWidth();
        if (this.showClearButton()) {
            width -= CLEAR_BUTTON_SIZE + CLEAR_BUTTON_TEXT_GAP;
        }

        return Math.max(0, width);
    }

    @Override
    protected void onTextChanged(String query) {
        String trimmedQuery = query.trim();
        boolean searchActive = !trimmedQuery.isEmpty();
        this.uiState.lastSearch().set(trimmedQuery);

        List<SearchResultEntry> results = List.of();
        if (this.isEditable() && searchActive) {
            results = this.optionSearch.query(query);
        }

        this.uiState.setHighlightedOptions(results);
        if (this.uiState.updateSearchResults(searchActive, results)) {
            this.uiState.lastSearchIndex().set(null);
            this.refreshSearchResults.run();
        }
    }

    @Override
    protected void onInteraction() {
        this.uiState.clearSelectedOptions();
    }

    @Override
    protected boolean onSubmit(InteractionContext context, KeyInput input) {
        if (!this.isEditable()) {
            return true;
        }

        List<OptionSearch.NavigationTarget> targets = this.optionSearch.navigationTargets(this.uiState, SearchResultOrder.DEFAULT);
        int total = targets.size();
        if (total == 0) {
            return true;
        }

        boolean reverse = input.hasShiftDown();
        Integer lastIndex = this.uiState.lastSearchIndex().get();
        int targetIndex = lastIndex == null
            ? (reverse ? total - 1 : 0)
            : Math.floorMod(lastIndex + (reverse ? -1 : 1), total);
        OptionSearch.NavigationTarget target = targets.get(targetIndex);

        target.optionUiState().setSelected(true);
        this.uiState.lastSearchIndex().set(targetIndex);
        this.uiState.tabFrameSelectedTab().set(target.tabKey());
        this.uiState.scrollSelectedTabIntoView().set(true);
        this.uiState.optionPageScrollBarOffset().set(target.scrollOffset(this.tabDimHeight));
        this.refreshSearchResults.run();

        return true;
    }

    private boolean showClearButton() {
        return this.isVisible() && this.hasText();
    }

    private LayoutBounds clearButtonBounds() {
        int x = this.getLimitX() - CLEAR_BUTTON_RIGHT_PADDING - CLEAR_BUTTON_SIZE;
        int y = this.getY() + (this.getHeight() - CLEAR_BUTTON_SIZE) / 2;

        return new LayoutBounds(x, y, CLEAR_BUTTON_SIZE, CLEAR_BUTTON_SIZE);
    }

}
