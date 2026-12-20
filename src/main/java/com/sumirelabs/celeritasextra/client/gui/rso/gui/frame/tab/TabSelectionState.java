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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/tab/TabSelectionState.java.
 * Celeritas action tabs replace external pages: they never become selected (TabFrame runs their hook instead), so no screen is needed here and the first tab with a page is the default.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import org.taumc.celeritas.api.options.OptionIdentifier;

import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.AbstractFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.ScrollableFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionRow;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;

final class TabSelectionState {

    private final List<Tab<?>> tabs;
    private final Holder<String> persistedTabKey;
    private final Map<Tab<?>, AbstractFrame> framesByTab = new HashMap<>();
    private Optional<Tab<?>> selectedTab = Optional.empty();
    private @Nullable AbstractFrame selectedFrame;

    TabSelectionState(List<Tab<?>> tabs, Holder<String> persistedTabKey) {
        this.tabs = tabs;
        this.persistedTabKey = persistedTabKey;
    }

    void restorePersistedTab(Consumer<Tab<?>> restoredTabConsumer) {
        if (this.persistedTabKey.get() == null) {
            return;
        }

        this.selectedTab = this.tabs.stream()
            .filter(Tab::hasFrame)
            .filter(tab -> getTabKey(tab).equals(this.persistedTabKey.get()))
            .findAny();
        this.selectedTab.ifPresent(restoredTabConsumer);
    }

    void ensureSelectedTab(Consumer<Tab<?>> selectedTabConsumer) {
        if (this.selectedTab.isPresent() || this.tabs.isEmpty()) {
            return;
        }

        this.selectedTab = this.tabs.stream()
            .filter(Tab::hasFrame)
            .findFirst();
        this.selectedTab.ifPresent(selectedTabConsumer);
    }

    void setSelectedTab(Optional<Tab<?>> tab) {
        this.selectedTab = tab;
    }

    void activateSelectedTab() {
        this.selectedTab.ifPresent(value -> {
            if (value.hasFrame()) {
                this.persistedTabKey.set(getTabKey(value));
            }
        });
    }

    void warmInactiveFrames(LayoutBounds frameSection) {
        this.tabs.stream()
            .filter(tab -> this.selectedTab.filter(value -> value != tab).isPresent())
            .forEach(tab -> this.frameFor(tab, frameSection));
    }

    void refreshFrames(LayoutBounds frameSection) {
        for (Tab<?> tab : this.tabs) {
            AbstractFrame frame = this.frameFor(tab, frameSection);
            if (frame != null) {
                frame.rebuildFrameContent();
            }
        }
    }

    void rebuildSelectedFrame(LayoutBounds frameSection, List<GuiEventListener> children) {
        if (this.selectedTab.isEmpty()) {
            this.selectedFrame = null;
            return;
        }

        AbstractFrame frame = this.frameFor(this.selectedTab.get(), frameSection);
        if (frame != null) {
            this.selectedFrame = frame;
            frame.buildFrame();
            children.add(frame);
        }
    }

    Optional<Tab<?>> selectedTab() {
        return this.selectedTab;
    }

    @Nullable
    AbstractFrame selectedFrame() {
        return this.selectedFrame;
    }

    Optional<String> selectedTabKey() {
        return this.selectedTab.map(TabSelectionState::getTabKey);
    }

    @Nullable
    OptionRow findSelectedOptionRow(OptionIdentifier<?> optionId) {
        if (this.selectedFrame == null) {
            return null;
        }

        return this.selectedFrame.findFirstOptionRow(control -> optionId.equals(CeleritasOptions.id(control.getOption())));
    }

    @Nullable
    OptionRow findFirstSelectedOptionRow() {
        if (this.selectedFrame instanceof ScrollableFrame scrollableFrame) {
            return scrollableFrame.findFirstOptionRow();
        }

        return this.selectedFrame == null ? null : this.selectedFrame.findFirstOptionRow(control -> true);
    }

    @Nullable
    OptionRow findLastSelectedOptionRow() {
        if (this.selectedFrame instanceof ScrollableFrame scrollableFrame) {
            return scrollableFrame.findLastOptionRow();
        }

        return this.selectedFrame == null ? null : this.selectedFrame.findLastOptionRow(control -> true);
    }

    @Nullable
    OptionRow findFirstVisibleSelectedOptionRow() {
        if (this.selectedFrame instanceof ScrollableFrame scrollableFrame) {
            return scrollableFrame.findFirstVisibleOptionRow();
        }

        return this.findFirstSelectedOptionRow();
    }

    @Nullable
    OptionRow findLastVisibleSelectedOptionRow() {
        if (this.selectedFrame instanceof ScrollableFrame scrollableFrame) {
            return scrollableFrame.findLastVisibleOptionRow();
        }

        return this.findLastSelectedOptionRow();
    }

    boolean scrollSelectedPageToStart() {
        return this.selectedFrame instanceof ScrollableFrame scrollableFrame && scrollableFrame.scrollToStart();
    }

    boolean scrollSelectedPageToEnd() {
        return this.selectedFrame instanceof ScrollableFrame scrollableFrame && scrollableFrame.scrollToEnd();
    }

    boolean scrollSelectedPage(int direction) {
        return this.selectedFrame instanceof ScrollableFrame scrollableFrame && scrollableFrame.scrollPage(direction);
    }

    private static String getTabKey(Tab<?> tab) {
        return tab.key();
    }

    private @Nullable AbstractFrame frameFor(Tab<?> tab, LayoutBounds frameSection) {
        AbstractFrame frame = this.framesByTab.get(tab);
        if (frame == null && tab.getFrameFunction() != null) {
            frame = tab.getFrameFunction().apply(frameSection);
            if (frame != null) {
                this.framesByTab.put(tab, frame);
            }
        }

        return frame;
    }

}
