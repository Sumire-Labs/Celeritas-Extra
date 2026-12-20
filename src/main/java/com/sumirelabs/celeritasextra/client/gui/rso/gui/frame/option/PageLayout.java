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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/PageLayout.java.
 * Celeritas pages: headings come from Celeritas Extra sections (GroupHeader), which may nest and start collapsed, so the collapsed set holds groups toggled away from their default state.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.GroupHeader;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultOrder;

final class PageLayout {

    static final int ROW_HEIGHT = 18;

    private static final int GROUP_PADDING = 4;

    private final List<Row> rows;
    private final int contentHeight;

    private PageLayout(List<Row> rows, int contentHeight) {
        this.rows = List.copyOf(rows);
        this.contentHeight = contentHeight;
    }

    /**
     * @param toggledGroups headings the user toggled; a heading is collapsed when its default state and its
     *                      presence here differ
     */
    static PageLayout create(OptionPage page, boolean searchActive, List<SearchResultEntry> results, SearchResultOrder resultOrder, boolean hideDisabledOptions, boolean collapsible, Set<OptionIdentifier<?>> toggledGroups) {
        if (searchActive) {
            return createSearchLayout(buildSearchEntries(page, results, resultOrder, hideDisabledOptions));
        }

        return createPageLayout(page, hideDisabledOptions, collapsible, toggledGroups);
    }

    List<Row> rows() {
        return this.rows;
    }

    int contentHeight() {
        return this.contentHeight;
    }

    private static PageLayout createSearchLayout(List<SearchEntry> searchEntries) {
        List<Row> rows = new ArrayList<>();
        int y = 0;
        OptionGroup lastGroup = null;
        List<GroupHeader> lastHeaders = List.of();

        for (SearchEntry entry : searchEntries) {
            OptionGroup group = entry.group();

            if (group != lastGroup) {
                if (lastGroup != null) {
                    y += GROUP_PADDING;
                }

                // Headings shared with the previous group stay where they are; only the differing tail is shown.
                List<GroupHeader> headers = headerChain(group);
                boolean labelled = false;
                for (int i = commonPrefix(lastHeaders, headers); i < headers.size(); i++) {
                    if (!labelled) {
                        y += GROUP_PADDING;
                        labelled = true;
                    }
                    rows.add(new LabelRow(group, headers.get(i).title(), y, null, false));
                    y += ROW_HEIGHT;
                }

                lastGroup = group;
                lastHeaders = headers;
            }

            rows.add(new OptionRow(group, entry.option(), y));
            y += ROW_HEIGHT;
        }

        return new PageLayout(rows, y);
    }

    private static PageLayout createPageLayout(OptionPage page, boolean hideDisabledOptions, boolean collapsible, Set<OptionIdentifier<?>> toggledGroups) {
        List<Row> rows = new ArrayList<>();
        Set<OptionIdentifier<?>> shownHeaders = new HashSet<>();
        int y = 0;

        for (VisibleGroup visibleGroup : visibleGroups(page.getGroups(), hideDisabledOptions)) {
            OptionGroup group = visibleGroup.group();
            List<Row> groupRows = new ArrayList<>();
            int cursor = rows.isEmpty() ? y : y + GROUP_PADDING;
            boolean labelled = false;
            boolean collapsed = false;

            for (GroupHeader header : headerChain(group)) {
                OptionIdentifier<?> collapseKey = collapsible && header.collapsible() ? header.key() : null;
                boolean headerCollapsed = collapseKey != null && header.initiallyCollapsed() != toggledGroups.contains(collapseKey);

                if (shownHeaders.add(header.key())) {
                    if (!labelled) {
                        cursor += rows.isEmpty() ? 0 : GROUP_PADDING;
                        labelled = true;
                    }
                    groupRows.add(new LabelRow(group, header.title(), cursor, collapseKey, headerCollapsed));
                    cursor += ROW_HEIGHT;
                }

                if (headerCollapsed) {
                    collapsed = true;
                    break;
                }
            }

            if (!collapsed) {
                for (Option<?> option : visibleGroup.options()) {
                    groupRows.add(new OptionRow(group, option, cursor));
                    cursor += ROW_HEIGHT;
                }
            }

            // A group hidden under an already shown, collapsed heading takes no space.
            if (!groupRows.isEmpty()) {
                rows.addAll(groupRows);
                y = cursor;
            }
        }

        return new PageLayout(rows, y);
    }

    private static List<VisibleGroup> visibleGroups(List<OptionGroup> groups, boolean hideDisabledOptions) {
        if (!hideDisabledOptions) {
            return groups.stream()
                .map(group -> new VisibleGroup(group, List.copyOf(group.getOptions())))
                .toList();
        }

        List<VisibleGroup> visibleGroups = new ArrayList<>();
        for (OptionGroup group : groups) {
            List<Option<?>> options = group.getOptions()
                .stream()
                .filter(Option::isAvailable)
                .toList();

            if (!options.isEmpty()) {
                visibleGroups.add(new VisibleGroup(group, options));
            }
        }

        return visibleGroups;
    }

    private static List<GroupHeader> headerChain(OptionGroup group) {
        GroupHeader header = CeleritasOptions.header(group);
        return header == null ? List.of() : header.chain();
    }

    private static int commonPrefix(List<GroupHeader> previous, List<GroupHeader> current) {
        int length = 0;
        while (length < previous.size() && length < current.size()
            && previous.get(length).key().equals(current.get(length).key())) {
            length++;
        }
        return length;
    }

    private static List<SearchEntry> buildSearchEntries(OptionPage page, List<SearchResultEntry> results, SearchResultOrder resultOrder, boolean hideDisabledOptions) {
        if (results.isEmpty()) {
            return List.of();
        }

        return switch (resultOrder) {
            case PAGE_DISPLAY -> buildSearchEntriesInPageOrder(page, results, hideDisabledOptions);
            case RANKED -> buildSearchEntriesInResultOrder(page, results, hideDisabledOptions);
        };
    }

    private static List<SearchEntry> buildSearchEntriesInPageOrder(OptionPage page, List<SearchResultEntry> results, boolean hideDisabledOptions) {
        Set<Option<?>> resultOptions = Collections.newSetFromMap(new IdentityHashMap<>());
        results.forEach(result -> resultOptions.add(result.option()));

        List<SearchEntry> entries = new ArrayList<>();
        for (OptionGroup group : page.getGroups()) {
            for (Option<?> option : group.getOptions()) {
                if (resultOptions.contains(option) && shouldShowOption(option, hideDisabledOptions)) {
                    entries.add(new SearchEntry(group, option));
                }
            }
        }

        return entries;
    }

    private static List<SearchEntry> buildSearchEntriesInResultOrder(OptionPage page, List<SearchResultEntry> results, boolean hideDisabledOptions) {
        Map<Option<?>, SearchEntry> entriesByOption = new IdentityHashMap<>();
        for (OptionGroup group : page.getGroups()) {
            for (Option<?> option : group.getOptions()) {
                if (shouldShowOption(option, hideDisabledOptions)) {
                    entriesByOption.put(option, new SearchEntry(group, option));
                }
            }
        }

        List<SearchEntry> ordered = new ArrayList<>(results.size());
        for (SearchResultEntry result : results) {
            SearchEntry entry = entriesByOption.get(result.option());
            if (entry != null) {
                ordered.add(entry);
            }
        }

        return ordered;
    }

    private static boolean shouldShowOption(Option<?> option, boolean hideDisabledOptions) {
        return !hideDisabledOptions || option.isAvailable();
    }

    interface Row {

        int y();

    }

    record LabelRow(OptionGroup group, TextComponent text, int y, @Nullable OptionIdentifier<?> collapseKey, boolean collapsed) implements Row {

        boolean collapsible() {
            return this.collapseKey != null;
        }

    }

    record OptionRow(OptionGroup group, Option<?> option, int y) implements Row {
    }

    private record SearchEntry(OptionGroup group, Option<?> option) {
    }

    private record VisibleGroup(OptionGroup group, List<Option<?>> options) {
    }

}
