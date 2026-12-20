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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/search/OptionSearch.java.
 * Celeritas options: text is resolved through the font, includes Celeritas Extra section titles and has formatting codes removed; tabs are keyed by page id.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.search;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.OptionSections;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab.Tab;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionLayoutState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultOrder;
import com.sumirelabs.celeritasextra.client.gui.rso.search.SearchIndex;
import com.sumirelabs.celeritasextra.client.gui.rso.search.SearchResult;

final class OptionSearch {

    private static final Pattern FORMATTING_CODE = Pattern.compile("§[0-9a-fk-orA-FK-OR]");

    private final List<SearchableOption> options;
    private final SearchIndex<SearchableOption> searchIndex;

    OptionSearch(List<ModOptions> modOptionsList, FontMetricsProvider font) {
        List<SearchableOption> options = new ArrayList<>();

        for (ModOptions modOptions : modOptionsList) {
            for (OptionPage page : modOptions.pages()) {
                String tabKey = Tab.key(page.getId());
                for (OptionGroup group : page.getGroups()) {
                    for (Option<?> option : group.getOptions()) {
                        OptionIdentifier<?> id = CeleritasOptions.id(option);
                        if (id == null) {
                            continue;
                        }

                        options.add(new SearchableOption(
                            id,
                            tabKey,
                            option,
                            searchableText(option, font)));
                    }
                }
            }
        }

        this.options = List.copyOf(options);
        this.searchIndex = SearchIndex.builder(SearchableOption::searchableText)
            .addAll(this.options)
            .foldDiacritics(true)
            .maxResults(RsoConfig.config().getSearchResultLimit())
            .minScore(0.3)
            .rerankWithEditDistance(true)
            .rerankLimit(50)
            .rerankWeight(0.1)
            .build();
    }

    /** Name and tooltip as shown, plus the titles of the sections the option sits in. */
    private static String searchableText(Option<?> option, FontMetricsProvider font) {
        String text = String.format("%s %s%s", font.extractString(option.getName()), font.extractString(option.getTooltip()),
            OptionSections.searchTerms(option, font));
        return FORMATTING_CODE.matcher(text).replaceAll("");
    }

    List<SearchResultEntry> query(String query) {
        return this.searchIndex.newSession(query)
            .results()
            .stream()
            .map(SearchResult::item)
            .map(SearchableOption::toSearchResult)
            .toList();
    }

    List<NavigationTarget> navigationTargets(OptionStateStore optionStateStore, SearchResultOrder order) {
        List<SearchResultEntry> orderedResults = this.orderResults(optionStateStore.searchResults(), order);

        List<NavigationTarget> targets = new ArrayList<>(orderedResults.size());
        for (SearchResultEntry result : orderedResults) {
            NavigationTarget target = this.createNavigationTarget(result, optionStateStore);
            if (target != null) {
                targets.add(target);
            }
        }

        return targets;
    }

    private List<SearchResultEntry> orderResults(List<SearchResultEntry> results, SearchResultOrder order) {
        if (results.isEmpty()) {
            return List.of();
        }

        if (order == SearchResultOrder.RANKED) {
            return results;
        }

        Set<Option<?>> resultOptions = Collections.newSetFromMap(new IdentityHashMap<>());
        results.forEach(result -> resultOptions.add(result.option()));

        List<SearchResultEntry> ordered = new ArrayList<>(results.size());
        for (SearchableOption option : this.options) {
            if (resultOptions.contains(option.option())) {
                ordered.add(option.toSearchResult());
            }
        }

        return ordered;
    }

    private @Nullable NavigationTarget createNavigationTarget(SearchResultEntry result, OptionStateStore optionStateStore) {
        OptionUiState optionUiState = optionStateStore.optionUiState(result.optionId());
        OptionLayoutState optionLayoutState = optionStateStore.optionLayoutState(result.optionId());
        LayoutBounds bounds = optionLayoutState.bounds();
        LayoutBounds parentBounds = optionLayoutState.parentBounds();

        if (!optionUiState.isHighlighted() || parentBounds == null || bounds == null) {
            return null;
        }

        return new NavigationTarget(result.tabKey(), optionUiState, bounds, parentBounds);
    }

    private record SearchableOption(OptionIdentifier<?> id, String tabKey, Option<?> option, String searchableText) {

        SearchResultEntry toSearchResult() {
            return new SearchResultEntry(this.tabKey, this.id, this.option);
        }

    }

    record NavigationTarget(String tabKey, OptionUiState optionUiState, LayoutBounds bounds, LayoutBounds parentBounds) {

        int scrollOffset(int viewportHeight) {
            int contentHeight = this.parentBounds.height();
            if (contentHeight <= 0 || contentHeight <= viewportHeight) {
                return 0;
            }

            int maxOffset = contentHeight - viewportHeight;
            int input = this.bounds.y() - this.parentBounds.y();
            int inputOffset = input + this.bounds.height() == contentHeight ? contentHeight : input;

            return (int) ((long) inputOffset * maxOffset / contentHeight);
        }

    }

}
