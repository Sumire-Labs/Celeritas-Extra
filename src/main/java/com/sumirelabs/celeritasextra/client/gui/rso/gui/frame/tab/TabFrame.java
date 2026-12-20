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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/tab/TabFrame.java.
 * Celeritas tabs: choosing a tab runs its select hook first, as Celeritas's TabFrame does, and action tabs never become selected; option rows are looked up by OptionIdentifier.
 * Opening or collapsing a tab group by hand runs onTabGroupsChanged, so the screen can save the collapsed groups.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import org.apache.commons.lang3.Validate;
import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.Renderable;
import org.taumc.celeritas.api.options.OptionIdentifier;

import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.AbstractFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionRow;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

import net.minecraft.client.gui.GuiScreen;

public class TabFrame extends AbstractFrame {

    public static final int TAB_HEIGHT = 18;
    public static final int TAB_HEADER_HEIGHT = 18;
    public static final int TAB_HEADER_VERSION_HEIGHT = 22;
    public static final int TAB_HEADER_PADDING = 4;
    public static final int TAB_RAIL_MIN_WIDTH = 120;
    public static final int TAB_RAIL_MAX_WIDTH = 220;
    public static final int TAB_RAIL_PADDING = 24;
    public static final int TAB_RAIL_SCROLL_PADDING = 32;
    public static final double TAB_RAIL_MAX_WIDTH_RATIO = 0.35D;

    private final TabRail tabRail;
    private final TabSelectionState tabSelection;
    private final LayoutBounds frameSection;
    private final List<Tab<?>> tabs = new ArrayList<>();
    private final Runnable onSetTab;
    private final Holder<Boolean> scrollSelectedTabIntoView;
    // Page frames share this holder, so inactive-frame rebuilds must not leave their clamped offset in it.
    private final Holder<Integer> optionPageScrollBarOffset;

    public TabFrame(LayoutBounds dim, GuiScreen screen, ModOptions modOptions, boolean renderOutline, List<Tab<?>> tabs, Runnable onSetTab, Holder<String> tabRailSelectedTab, Holder<String> tabRailSelectedGroup, Holder<Integer> tabRailScrollBarOffset, Holder<Boolean> scrollSelectedTabIntoView, Holder<Integer> optionPageScrollBarOffset, Set<String> manuallyCollapsedTabGroups, Runnable onTabGroupsChanged, OptionStateStore optionStateStore) {
        super(dim, screen, renderOutline, modOptions);
        this.tabs.addAll(tabs);
        this.scrollSelectedTabIntoView = scrollSelectedTabIntoView;
        this.optionPageScrollBarOffset = optionPageScrollBarOffset;
        TabGroupModel tabGroupModel = new TabGroupModel(this.tabs, tabRailSelectedGroup, manuallyCollapsedTabGroups, optionStateStore::searchActive, onTabGroupsChanged);
        LayoutBounds frameDim = this.getFrameDim();

        this.tabRail = new TabRail(frameDim, this.tabs, tabGroupModel, tabRailScrollBarOffset, optionStateStore, this.font);
        this.tabSelection = new TabSelectionState(this.tabs, tabRailSelectedTab);
        this.frameSection = this.tabRail.createFrameSection(frameDim);

        this.onSetTab = onSetTab;
        this.tabSelection.restorePersistedTab(this.tabRail::showRestoredSelectedTab);

        this.buildFrame();

        // Let's build each frame, future note for anyone: do not move this line.
        int selectedPageScrollOffset = this.optionPageScrollBarOffset.getOrDefault(0);
        this.tabSelection.warmInactiveFrames(this.frameSection);
        this.optionPageScrollBarOffset.set(selectedPageScrollOffset);
    }

    public static Builder createBuilder() {
        return new Builder();
    }

    /**
     * Chooses {@code tab} as a click on it would: its select hook runs first and may keep the current tab, and an
     * action tab with no page never becomes selected.
     *
     * @return whether {@code tab} is now the selected tab
     */
    public boolean selectTab(Tab<?> tab) {
        if (!tab.confirmSelection() || !tab.hasFrame()) {
            return false;
        }

        this.setTab(Optional.of(tab));
        return true;
    }

    public void setTab(Optional<Tab<?>> tab) {
        this.tabSelection.setSelectedTab(tab);
        this.tabRail.selectGroupFor(tab);
        if (this.onSetTab != null) {
            this.onSetTab.run();
        }
        this.tabSelection.activateSelectedTab();
        this.buildFrame();
    }

    public void refreshFromState() {
        int selectedPageScrollOffset = this.optionPageScrollBarOffset.getOrDefault(0);
        this.tabSelection.restorePersistedTab(this.tabRail::showRestoredSelectedTab);
        this.tabRail.selectGroupFor(this.tabSelection.selectedTab());
        this.tabSelection.activateSelectedTab();
        this.tabSelection.refreshFrames(this.frameSection);
        this.optionPageScrollBarOffset.set(selectedPageScrollOffset);
        this.buildFrame();
    }

    @Override
    public void buildFrame() {
        this.children.clear();
        this.optionRows.clear();

        this.tabSelection.ensureSelectedTab(this.tabRail::showRestoredSelectedTab);

        LayoutBounds frameDim = this.getFrameDim();
        this.tabRail.updateScrollState(frameDim);
        this.tabRail.rebuildTabs(this.children, this.tabSelection.selectedTab(), this::selectTab, this::buildFrame);
        this.tabSelection.rebuildSelectedFrame(this.frameSection, this.children);
        this.tabRail.addScrollBar(this.children);

        if (this.scrollSelectedTabIntoView.getOrDefault(false)) {
            this.scrollSelectedTabIntoView.set(false);
            this.tabRail.scrollSelectedTabIntoView(frameDim);
        }

        super.buildFrame();
        this.registerFocusListener(element -> this.tabRail.scrollFocusedWidgetIntoView(element, frameDim));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        LayoutBounds frameDim = this.getFrameDim();
        AbstractFrame selectedFrame = this.tabSelection.selectedFrame();
        BaseWidget scrollBar = this.tabRail.scrollBar();
        this.applyScissor(context, frameDim.x(), frameDim.y(), frameDim.width(), frameDim.height(), () -> {
            for (GuiEventListener child : this.children) {
                if (child != selectedFrame && child != scrollBar && child instanceof Renderable renderable) {
                    renderable.render(context, mouseX, mouseY, delta);
                }
            }
        });
        if (selectedFrame != null) {
            selectedFrame.render(context, mouseX, mouseY, delta);
        }
        this.tabRail.renderScrollBar(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        return (this.getFrameDim().contains(mouseX, mouseY) && super.mouseClicked(context, mouseX, mouseY, button)) || this.tabRail.mouseClicked(context, mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(InteractionContext context, double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return super.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY) || this.tabRail.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(InteractionContext context, double mouseX, double mouseY, int button) {
        return super.mouseReleased(context, mouseX, mouseY, button) || this.tabRail.mouseReleased(context, mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(InteractionContext context, double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return super.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount) || this.tabRail.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    public List<Tab<?>> getTabs() {
        return tabs;
    }

    public @Nullable AbstractFrame getSelectedFrame() {
        return this.tabSelection.selectedFrame();
    }

    public Optional<Tab<?>> getSelectedTab() {
        return this.tabSelection.selectedTab();
    }

    public Optional<String> getSelectedTabKey() {
        return this.tabSelection.selectedTabKey();
    }

    public @Nullable OptionRow findSelectedOptionRow(OptionIdentifier<?> optionId) {
        return this.tabSelection.findSelectedOptionRow(optionId);
    }

    public @Nullable OptionRow findFirstSelectedOptionRow() {
        return this.tabSelection.findFirstSelectedOptionRow();
    }

    public @Nullable OptionRow findLastSelectedOptionRow() {
        return this.tabSelection.findLastSelectedOptionRow();
    }

    public @Nullable OptionRow findFirstVisibleSelectedOptionRow() {
        return this.tabSelection.findFirstVisibleSelectedOptionRow();
    }

    public @Nullable OptionRow findLastVisibleSelectedOptionRow() {
        return this.tabSelection.findLastVisibleSelectedOptionRow();
    }

    public boolean scrollSelectedPageToStart() {
        return this.tabSelection.scrollSelectedPageToStart();
    }

    public boolean scrollSelectedPageToEnd() {
        return this.tabSelection.scrollSelectedPageToEnd();
    }

    public boolean scrollSelectedPage(int direction) {
        return this.tabSelection.scrollSelectedPage(direction);
    }

    public static class Builder {

        private final List<Tab<?>> functions = new ArrayList<>();
        private LayoutBounds dim;
        private boolean renderOutline;
        private Runnable onSetTab;
        private Holder<String> tabRailSelectedTab = new Holder<>(null);
        private Holder<String> tabRailSelectedGroup = new Holder<>(null);
        private Holder<Integer> tabRailScrollBarOffset = new Holder<>(0);
        private Holder<Boolean> scrollSelectedTabIntoView = new Holder<>(false);
        private Holder<Integer> optionPageScrollBarOffset = new Holder<>(0);
        private Set<String> manuallyCollapsedTabGroups = new HashSet<>();
        private Runnable onTabGroupsChanged = () -> {
        };
        private OptionStateStore optionStateStore;
        private GuiScreen screen;
        private ModOptions modOptions;

        public Builder setDimension(LayoutBounds dim) {
            this.dim = dim;
            return this;
        }

        public Builder shouldRenderOutline(boolean renderOutline) {
            this.renderOutline = renderOutline;
            return this;
        }

        public Builder addTabs(Consumer<List<Tab<?>>> tabs) {
            tabs.accept(this.functions);
            return this;
        }

        public Builder onSetTab(Runnable onSetTab) {
            this.onSetTab = onSetTab;
            return this;
        }

        public Builder setTabRailSelectedTab(Holder<String> tabRailSelectedTab) {
            this.tabRailSelectedTab = tabRailSelectedTab;
            return this;
        }

        public Builder setTabRailSelectedGroup(Holder<String> tabRailSelectedGroup) {
            this.tabRailSelectedGroup = tabRailSelectedGroup;
            return this;
        }

        public Builder setTabRailScrollBarOffset(Holder<Integer> tabRailScrollBarOffset) {
            this.tabRailScrollBarOffset = tabRailScrollBarOffset;
            return this;
        }

        public Builder setScrollSelectedTabIntoView(Holder<Boolean> scrollSelectedTabIntoView) {
            this.scrollSelectedTabIntoView = scrollSelectedTabIntoView;
            return this;
        }

        public Builder setOptionPageScrollBarOffset(Holder<Integer> optionPageScrollBarOffset) {
            this.optionPageScrollBarOffset = optionPageScrollBarOffset;
            return this;
        }

        public Builder setManuallyCollapsedTabGroups(Set<String> manuallyCollapsedTabGroups) {
            this.manuallyCollapsedTabGroups = manuallyCollapsedTabGroups;
            return this;
        }

        public Builder setOnTabGroupsChanged(Runnable onTabGroupsChanged) {
            this.onTabGroupsChanged = onTabGroupsChanged;
            return this;
        }

        public Builder setOptionStateStore(OptionStateStore optionStateStore) {
            this.optionStateStore = optionStateStore;
            return this;
        }

        public Builder withScreen(GuiScreen screen) {
            this.screen = screen;
            return this;
        }

        public Builder withModOptions(ModOptions modOptions) {
            this.modOptions = modOptions;
            return this;
        }

        public TabFrame build() {
            Validate.notNull(this.dim, "Dimension must be specified");
            Validate.notNull(this.optionStateStore, "Option state store must be specified");

            return new TabFrame(this.dim, this.screen, this.modOptions, this.renderOutline, this.functions, this.onSetTab, this.tabRailSelectedTab, this.tabRailSelectedGroup, this.tabRailScrollBarOffset, this.scrollSelectedTabIntoView, this.optionPageScrollBarOffset, this.manuallyCollapsedTabGroups, this.onTabGroupsChanged, this.optionStateStore);
        }

    }

}
