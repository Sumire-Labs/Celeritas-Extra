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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/state/OptionsScreenUiState.java.
 * Minecraft Identifier is replaced with Celeritas OptionIdentifier.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.state;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.taumc.celeritas.api.options.OptionIdentifier;

public final class OptionsScreenUiState implements OptionStateStore {

    private final Holder<String> tabFrameSelectedTab = new Holder<>(null);
    private final Holder<String> tabFrameSelectedGroup = new Holder<>(null);
    private final Holder<Integer> tabFrameScrollBarOffset = new Holder<>(0);
    private final Holder<Boolean> scrollSelectedTabIntoView = new Holder<>(false);
    private final Holder<Integer> optionPageScrollBarOffset = new Holder<>(0);
    private final Holder<String> lastSearch = new Holder<>("");
    private final Holder<Integer> lastSearchIndex = new Holder<>(null);
    private final List<SearchResultEntry> searchResults = new ArrayList<>();
    private boolean searchActive;
    private final Set<String> manuallyCollapsedTabGroups = new HashSet<>();
    private final Set<OptionIdentifier<?>> collapsedOptionGroups = new HashSet<>();
    private final Map<String, OptionIdentifier<?>> focusedOptionIdsByTab = new HashMap<>();
    private final Map<OptionIdentifier<?>, OptionUiState> optionUiStates = new HashMap<>();
    private final Map<OptionIdentifier<?>, OptionLayoutState> optionLayoutStates = new HashMap<>();

    public Holder<String> tabFrameSelectedTab() {
        return tabFrameSelectedTab;
    }

    public Holder<String> tabFrameSelectedGroup() {
        return tabFrameSelectedGroup;
    }

    public Holder<Integer> tabFrameScrollBarOffset() {
        return tabFrameScrollBarOffset;
    }

    public Holder<Boolean> scrollSelectedTabIntoView() {
        return scrollSelectedTabIntoView;
    }

    public Holder<Integer> optionPageScrollBarOffset() {
        return optionPageScrollBarOffset;
    }

    public Set<String> manuallyCollapsedTabGroups() {
        return manuallyCollapsedTabGroups;
    }

    @Override
    public Set<OptionIdentifier<?>> collapsedOptionGroups() {
        return collapsedOptionGroups;
    }

    public Map<String, OptionIdentifier<?>> focusedOptionIdsByTab() {
        return focusedOptionIdsByTab;
    }

    public Holder<String> lastSearch() {
        return lastSearch;
    }

    public Holder<Integer> lastSearchIndex() {
        return lastSearchIndex;
    }

    @Override
    public boolean searchActive() {
        return this.searchActive;
    }

    @Override
    public List<SearchResultEntry> searchResults() {
        return List.copyOf(searchResults);
    }

    @Override
    public OptionUiState optionUiState(OptionIdentifier<?> id) {
        return this.optionUiStates.computeIfAbsent(id, unused -> new OptionUiState());
    }

    @Override
    public OptionLayoutState optionLayoutState(OptionIdentifier<?> id) {
        return this.optionLayoutStates.computeIfAbsent(id, unused -> new OptionLayoutState());
    }

    public void setHighlightedOptions(List<SearchResultEntry> results) {
        this.optionUiStates.values().forEach(OptionUiState::clearHighlight);
        results.forEach(result -> this.optionUiState(result.optionId()).setHighlighted(true));
    }

    public void clearSelectedOptions() {
        this.optionUiStates.values().forEach(state -> state.setSelected(false));
    }

    public void clearOptionUiStates() {
        this.optionUiStates.clear();
        this.optionLayoutStates.clear();
    }

    public boolean updateSearchResults(boolean active, List<SearchResultEntry> results) {
        if (this.searchActive == active && this.searchResults.equals(results)) {
            return false;
        }
        this.searchActive = active;
        this.searchResults.clear();
        this.searchResults.addAll(results);
        return true;
    }

}
