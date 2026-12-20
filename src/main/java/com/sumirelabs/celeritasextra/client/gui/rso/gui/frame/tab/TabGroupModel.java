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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/tab/TabGroupModel.java.
 * Reads RsoConfig. Celeritas Extra: while a search is active every group shows its tabs, since the rail then lists only
 * matches, and a header toggles its group only outside a search. Changing the hand-collapsed groups runs a hook so they
 * can be saved, and a remembered tab no longer reopens the hand-collapsed group it is in.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;

final class TabGroupModel {

    private final List<TabGroup> groups;
    private final Holder<String> selectedGroup;
    private final Set<String> manuallyCollapsedGroups;
    private final BooleanSupplier searchActive;
    private final Runnable onManualGroupsChanged;

    TabGroupModel(List<Tab<?>> tabs, Holder<String> selectedGroup, Set<String> manuallyCollapsedGroups, BooleanSupplier searchActive, Runnable onManualGroupsChanged) {
        this.groups = buildGroups(tabs);
        this.selectedGroup = selectedGroup;
        this.manuallyCollapsedGroups = manuallyCollapsedGroups;
        this.searchActive = searchActive;
        this.onManualGroupsChanged = onManualGroupsChanged;
    }

    List<TabGroup> groups() {
        return this.groups;
    }

    private static List<TabGroup> buildGroups(List<Tab<?>> tabs) {
        Map<String, TabGroup> tabGroups = new LinkedHashMap<>();
        for (Tab<?> tab : tabs) {
            String id = tab.getModOptions().configId();
            tabGroups.computeIfAbsent(id, ignored -> new TabGroup(id, tab.getModOptions(), new ArrayList<>())).tabs().add(tab);
        }

        return List.copyOf(tabGroups.values());
    }

    int visibleHeight(List<TabGroup> groups) {
        if (groups.isEmpty()) {
            return 0;
        }

        return groups.stream()
            .mapToInt(this::visibleGroupHeight)
            .sum() + this.headerPadding(groups);
    }

    RsoConfig.TabHeaderCollapseMode collapseMode() {
        return RsoConfig.config().getTabHeaderCollapseMode();
    }

    boolean shouldShowHeaders() {
        return this.collapseMode() != RsoConfig.TabHeaderCollapseMode.ALL_EXPANDED || RsoConfig.config().isTabHeaders();
    }

    boolean shouldCollapseSinglePageGroups() {
        return RsoConfig.config().isCollapseSinglePageGroups();
    }

    int headerHeight() {
        return RsoConfig.config().isTabHeaderVersionLabels() ? TabFrame.TAB_HEADER_VERSION_HEIGHT : TabFrame.TAB_HEADER_HEIGHT;
    }

    boolean isSinglePageGroupCollapsed(TabGroup group) {
        return group.tabs().size() == 1 && this.shouldCollapseSinglePageGroups();
    }

    boolean isGroupExpanded(TabGroup group) {
        if (this.searchActive.getAsBoolean()) {
            return true;
        }

        return switch (this.collapseMode()) {
            case SELECTED_GROUP -> group.id().equals(this.selectedGroup.get());
            case ALL_EXPANDED -> true;
            case MANUAL -> !this.manuallyCollapsedGroups.contains(group.id());
        };
    }

    /** Whether clicking the group's header opens or collapses it, rather than selecting its first tab. */
    boolean isManuallyCollapsible(TabGroup group) {
        return this.collapseMode() == RsoConfig.TabHeaderCollapseMode.MANUAL
            && !this.searchActive.getAsBoolean()
            && !this.isSinglePageGroupCollapsed(group);
    }

    boolean shouldShowTabs(TabGroup group) {
        return this.isGroupExpanded(group) && !this.isSinglePageGroupCollapsed(group);
    }

    boolean isHeaderSelected(TabGroup group, Optional<Tab<?>> selectedTab) {
        return !this.shouldShowTabs(group) && selectedTab.filter(group.tabs()::contains).isPresent();
    }

    void selectGroup(TabGroup group) {
        this.selectedGroup.set(group.id());
    }

    void selectGroupFor(Optional<Tab<?>> selectedTab) {
        if (this.collapseMode() == RsoConfig.TabHeaderCollapseMode.SELECTED_GROUP) {
            selectedTab.ifPresent(tab -> this.selectedGroup.set(tab.getModOptions().configId()));
        }
    }

    void toggleManualGroup(TabGroup group) {
        if (!this.manuallyCollapsedGroups.remove(group.id())) {
            this.manuallyCollapsedGroups.add(group.id());
        }
        this.onManualGroupsChanged.run();
    }

    void showRestoredSelectedTab(Tab<?> tab) {
        for (TabGroup group : this.groups()) {
            if (group.id().equals(tab.getModOptions().configId())) {
                switch (this.collapseMode()) {
                    case SELECTED_GROUP -> this.selectedGroup.set(group.id());
                    // A group the player collapsed stays collapsed; its marked header shows where the open page is.
                    case MANUAL, ALL_EXPANDED -> {
                    }
                }
            }
        }
    }

    private int visibleGroupHeight(TabGroup group) {
        if (!this.shouldShowHeaders()) {
            return group.tabs().size() * TabFrame.TAB_HEIGHT;
        }

        return this.headerHeight() + (this.shouldShowTabs(group) ? group.tabs().size() * TabFrame.TAB_HEIGHT : 0);
    }

    private int headerPadding(List<TabGroup> groups) {
        return this.shouldShowHeaders() ? (groups.size() - 1) * TabFrame.TAB_HEADER_PADDING : 0;
    }

}
