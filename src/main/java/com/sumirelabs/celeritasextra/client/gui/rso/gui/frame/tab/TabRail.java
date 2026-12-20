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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/tab/TabRail.java.
 * Celeritas: widths are measured with the frame's FontMetricsProvider, header clicks go through TabFrame's selector (which runs action-tab hooks), and action tabs are never shown as selected.
 * A header cached across rebuilds acts on its group as last shown, so during a search it selects a tab that is in the results.
 * A header that opens and collapses its group by hand shows a chevron for its state; during a search it selects instead.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;

import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.ScrollFrameLayout;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.ScrollBarWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.TabHeaderWidget;

final class TabRail {

    private final List<Tab<?>> tabs;
    private final TabGroupModel groupModel;
    private final Holder<Integer> scrollBarOffset;
    private final OptionStateStore optionStateStore;
    private final FontMetricsProvider font;
    private final List<BaseWidget> tabWidgets = new ArrayList<>();
    private final Map<String, TabHeaderWidget> tabHeaderWidgets = new HashMap<>();
    private final Map<Tab<?>, TabButtonWidget> tabButtonWidgets = new HashMap<>();
    // The groups as last shown; a cached header acts on these, not on the group it was created with.
    private final Map<String, TabGroup> shownGroups = new HashMap<>();
    private LayoutBounds dim;
    private boolean canScroll;
    private ScrollBarWidget scrollBar;
    private @Nullable BaseWidget selectedTabWidget;

    TabRail(LayoutBounds frameDim, List<Tab<?>> tabs, TabGroupModel groupModel, Holder<Integer> scrollBarOffset, OptionStateStore optionStateStore, FontMetricsProvider font) {
        this.tabs = tabs;
        this.groupModel = groupModel;
        this.scrollBarOffset = scrollBarOffset;
        this.optionStateStore = optionStateStore;
        this.font = font;
        this.canScroll = this.groupModel.visibleHeight(this.visibleGroups()) > frameDim.height();
        this.dim = new LayoutBounds(frameDim.x(), frameDim.y(), this.calculateWidth(frameDim), frameDim.height());
    }

    LayoutBounds createFrameSection(LayoutBounds frameDim) {
        return new LayoutBounds(this.dim.getLimitX(), frameDim.y(), frameDim.width() - this.dim.width(), frameDim.height());
    }

    void selectGroupFor(Optional<Tab<?>> selectedTab) {
        this.groupModel.selectGroupFor(selectedTab);
    }

    void showRestoredSelectedTab(Tab<?> tab) {
        this.groupModel.showRestoredSelectedTab(tab);
    }

    void updateScrollState(LayoutBounds frameDim) {
        int contentHeight = this.groupModel.visibleHeight(this.visibleGroups());
        this.canScroll = contentHeight > frameDim.height();
        if (!this.canScroll) {
            this.setContentY(frameDim.y());
            this.scrollBarOffset.set(0);
            this.scrollBar = null;
            return;
        }

        this.scrollBar = new ScrollBarWidget(new LayoutBounds(this.dim.getLimitX() - 11, frameDim.y(), 10, frameDim.height()), ScrollBarWidget.ScrollDirection.VERTICAL, contentHeight, frameDim.height(), offset -> {
            this.scrollBarOffset.set(offset);
            this.setContentY(frameDim.y() - this.scrollBar.getOffset());
        }, frameDim);
        this.scrollBar.setOffset(this.scrollBarOffset.getOrDefault(0));
    }

    void rebuildTabs(List<GuiEventListener> children, Optional<Tab<?>> selectedTab, Consumer<Tab<?>> tabSelector, Runnable rebuildFrame) {
        this.tabWidgets.clear();
        this.selectedTabWidget = null;
        this.shownGroups.clear();
        int offsetY = 0;
        boolean firstGroup = true;
        for (TabGroup group : this.visibleGroups()) {
            int width = this.tabContentWidth();
            if (!this.groupModel.shouldShowHeaders()) {
                for (Tab<?> tab : group.tabs()) {
                    LayoutBounds tabDim = LayoutBounds.relativeTo(this.dim, 0, offsetY, width, TabFrame.TAB_HEIGHT);
                    this.addTabButton(children, tab, tabDim, selectedTab, tabSelector);
                    offsetY += TabFrame.TAB_HEIGHT;
                }
                continue;
            }

            this.shownGroups.put(group.id(), group);
            int headerHeight = this.groupModel.headerHeight();
            int headerY = offsetY + (firstGroup ? 0 : TabFrame.TAB_HEADER_PADDING);
            boolean showTabs = this.groupModel.shouldShowTabs(group);

            LayoutBounds tabHeaderDim = LayoutBounds.relativeTo(this.dim, 0, headerY, width, headerHeight);
            this.addTabHeader(children, group, tabHeaderDim, selectedTab, tabSelector, rebuildFrame);

            offsetY += headerHeight + (firstGroup ? 0 : TabFrame.TAB_HEADER_PADDING);
            firstGroup = false;

            if (showTabs) {
                for (Tab<?> tab : group.tabs()) {
                    LayoutBounds tabDim = LayoutBounds.relativeTo(this.dim, 0, offsetY, width, TabFrame.TAB_HEIGHT);
                    this.addTabButton(children, tab, tabDim, selectedTab, tabSelector);
                    offsetY += TabFrame.TAB_HEIGHT;
                }
            }
        }
    }

    private List<TabGroup> visibleGroups() {
        if (!this.shouldFilterTabs()) {
            return this.groupModel.groups();
        }

        Set<String> resultTabKeys = new HashSet<>();
        for (SearchResultEntry result : this.optionStateStore.searchResults()) {
            resultTabKeys.add(result.tabKey());
        }

        List<TabGroup> groups = new ArrayList<>();
        for (TabGroup group : this.groupModel.groups()) {
            List<Tab<?>> tabs = group.tabs()
                .stream()
                .filter(tab -> resultTabKeys.contains(tab.key()))
                .toList();

            if (!tabs.isEmpty()) {
                groups.add(new TabGroup(group.id(), group.modOptions(), tabs));
            }
        }

        return groups;
    }

    private boolean shouldFilterTabs() {
        return RsoConfig.config().isHideNonMatchingTabs() && this.optionStateStore.searchActive();
    }

    void addScrollBar(List<GuiEventListener> children) {
        if (this.canScroll) {
            this.scrollBar.updateThumbLocation();
            children.add(this.scrollBar);
        }
    }

    void scrollSelectedTabIntoView(LayoutBounds frameDim) {
        if (this.selectedTabWidget != null) {
            this.scrollFocusedWidgetIntoView(this.selectedTabWidget, frameDim);
        }
    }

    void scrollFocusedWidgetIntoView(GuiEventListener element, LayoutBounds frameDim) {
        if (!(element instanceof BaseWidget widget) || !this.canScroll) {
            return;
        }

        LayoutBounds widgetDim = widget.getDimensions();
        if (!this.contains(widgetDim)) {
            return;
        }

        this.scrollBar.setOffset(ScrollFrameLayout.scrollIntoViewOffset(frameDim, widgetDim, this.scrollBar.getOffset()));
    }

    void renderScrollBar(DrawContext context, int mouseX, int mouseY, float delta) {
        if (this.canScroll) {
            this.scrollBar.render(context, mouseX, mouseY, delta);
        }
    }

    @Nullable
    BaseWidget scrollBar() {
        return this.canScroll ? this.scrollBar : null;
    }

    boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        return this.canScroll && this.scrollBar.mouseClicked(context, mouseX, mouseY, button);
    }

    boolean mouseDragged(InteractionContext context, double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return this.canScroll && this.scrollBar.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY);
    }

    boolean mouseReleased(InteractionContext context, double mouseX, double mouseY, int button) {
        return this.canScroll && this.scrollBar.mouseReleased(context, mouseX, mouseY, button);
    }

    boolean mouseScrolled(InteractionContext context, double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return this.canScroll && this.scrollBar.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void activateHeader(TabGroup group, Consumer<Tab<?>> tabSelector, Runnable rebuildFrame) {
        switch (this.groupModel.collapseMode()) {
            case SELECTED_GROUP -> {
                this.groupModel.selectGroup(group);
                tabSelector.accept(group.tabs().getFirst());
            }
            case ALL_EXPANDED -> tabSelector.accept(group.tabs().getFirst());
            case MANUAL -> {
                if (this.groupModel.isManuallyCollapsible(group)) {
                    this.groupModel.toggleManualGroup(group);
                    rebuildFrame.run();
                } else {
                    tabSelector.accept(group.tabs().getFirst());
                }
            }
        }
    }

    private void addTabButton(List<GuiEventListener> children, Tab<?> tab, LayoutBounds tabDim, Optional<Tab<?>> selectedTab, Consumer<Tab<?>> tabSelector) {
        boolean selected = this.isSelectedTab(tab, selectedTab);
        TabButtonWidget button = this.tabButtonWidgets.computeIfAbsent(tab, key ->
            new TabButtonWidget(tabDim, key, selected, () -> tabSelector.accept(key)));
        button.setDim(tabDim);
        button.setSelected(selected);
        this.addTabChild(children, button);
        if (selected) {
            this.selectedTabWidget = button;
        }
    }

    private void addTabHeader(List<GuiEventListener> children, TabGroup group, LayoutBounds tabHeaderDim, Optional<Tab<?>> selectedTab, Consumer<Tab<?>> tabSelector, Runnable rebuildFrame) {
        boolean selected = this.groupModel.isHeaderSelected(group, selectedTab);
        TabHeaderWidget header = this.tabHeaderWidgets.computeIfAbsent(group.id(), unused ->
            new TabHeaderWidget(tabHeaderDim, group.modOptions(),
                () -> this.activateHeader(this.shownGroups.getOrDefault(group.id(), group), tabSelector, rebuildFrame), selected));
        header.setDim(tabHeaderDim);
        header.setSelected(selected);
        header.setCollapsible(this.groupModel.isManuallyCollapsible(group), !this.groupModel.shouldShowTabs(group));
        this.addTabChild(children, header);
        if (selected) {
            this.selectedTabWidget = header;
        }
    }

    private boolean isSelectedTab(Tab<?> tab, Optional<Tab<?>> selectedTab) {
        return selectedTab.filter(value -> value == tab).isPresent() && tab.hasFrame();
    }

    private void addTabChild(List<GuiEventListener> children, BaseWidget widget) {
        children.add(widget);
        this.tabWidgets.add(widget);
    }

    private void setContentY(int y) {
        int delta = y - this.dim.y();
        if (delta == 0) {
            return;
        }

        this.dim = this.dim.withY(y);
        for (BaseWidget widget : this.tabWidgets) {
            LayoutBounds widgetDim = widget.getDimensions();
            widget.setDim(widgetDim.translate(0, delta));
        }
    }

    private boolean contains(LayoutBounds widgetDim) {
        return widgetDim.x() >= this.dim.x()
            && widgetDim.getLimitX() <= this.dim.getLimitX()
            && widgetDim.height() <= this.dim.height();
    }

    private int tabContentWidth() {
        return this.dim.width() - (this.canScroll ? 12 : 4);
    }

    private int calculateWidth(LayoutBounds frameDim) {
        int textWidth = this.tabs.stream()
            .mapToInt(this::getTextWidth)
            .max()
            .orElse(0);
        int preferredWidth = textWidth + (this.canScroll ? TabFrame.TAB_RAIL_SCROLL_PADDING : TabFrame.TAB_RAIL_PADDING);
        int maximumWidth = Math.clamp((int) (frameDim.width() * TabFrame.TAB_RAIL_MAX_WIDTH_RATIO), TabFrame.TAB_RAIL_MIN_WIDTH, TabFrame.TAB_RAIL_MAX_WIDTH);

        return Math.clamp(preferredWidth, TabFrame.TAB_RAIL_MIN_WIDTH, maximumWidth);
    }

    private int getTextWidth(Tab<?> tab) {
        int tabTitleWidth = this.font.getStringWidth(tab.getTitle());
        if (!this.groupModel.shouldShowHeaders()) {
            return tabTitleWidth;
        }

        int headerTextWidth = this.font.getStringWidth(tab.getModOptions().name());
        if (RsoConfig.config().isTabHeaderVersionLabels()) {
            headerTextWidth = Math.max(headerTextWidth, this.font.getStringWidth(tab.getModOptions().version()));
        }
        if (RsoConfig.config().isTabHeaderIcons() && tab.getModOptions().icon() != null) {
            headerTextWidth += this.groupModel.headerHeight();
        }
        if (this.groupModel.collapseMode() == RsoConfig.TabHeaderCollapseMode.MANUAL) {
            headerTextWidth += TabHeaderWidget.collapseChevronWidth(this.font);
        }

        return Math.max(tabTitleWidth, headerTextWidth);
    }

}
