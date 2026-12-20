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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/tab/Tab.java.
 * Celeritas tabs: keyed by page id; Sodium external pages become Celeritas action tabs (an onSelect hook and no frame).
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab;

import java.util.function.BooleanSupplier;
import java.util.function.Function;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.AbstractFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.ScrollableFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.PageFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;

import net.minecraft.client.gui.GuiScreen;

/**
 * A page in the tab rail. Most tabs show an option page; Celeritas action tabs (the shader pack tab, for one)
 * have no frame and only run their {@code onSelect} hook, which returns {@code false} to keep the current tab.
 */
public class Tab<T extends AbstractFrame> {

    private final OptionIdentifier<?> id;
    private final ModOptions modOptions;
    private final TextComponent title;
    private final @Nullable OptionPage page;
    private final @Nullable BooleanSupplier onSelect;
    private final @Nullable Function<LayoutBounds, T> frameFunction;

    public Tab(OptionIdentifier<?> id, ModOptions modOptions, TextComponent title, @Nullable OptionPage page, @Nullable BooleanSupplier onSelect, @Nullable Function<LayoutBounds, T> frameFunction) {
        this.id = id;
        this.modOptions = modOptions;
        this.title = title;
        this.page = page;
        this.onSelect = onSelect;
        this.frameFunction = frameFunction;
    }

    public static Tab.Builder<?> builder() {
        return new Tab.Builder<>();
    }

    /** The key that persists the selected tab and ties search results to their tab. */
    public static String key(OptionIdentifier<?> id) {
        return id.getModId() + ":" + id.getPath();
    }

    public OptionIdentifier<?> getId() {
        return this.id;
    }

    public ModOptions getModOptions() {
        return modOptions;
    }

    public TextComponent getTitle() {
        return title;
    }

    public String key() {
        return key(this.id);
    }

    public @Nullable OptionPage getPage() {
        return page;
    }

    public @Nullable Function<LayoutBounds, T> getFrameFunction() {
        return this.frameFunction;
    }

    /** Whether choosing this tab shows a page, rather than only running its select hook. */
    public boolean hasFrame() {
        return this.frameFunction != null;
    }

    /** Runs the select hook; {@code false} means the tab handled the choice itself and must not become selected. */
    boolean confirmSelection() {
        return this.onSelect == null || this.onSelect.getAsBoolean();
    }

    public static class Builder<T extends AbstractFrame> {

        private OptionIdentifier<?> id;
        private ModOptions modOptions;
        private TextComponent title;
        private OptionPage page;
        private BooleanSupplier onSelect;
        private Function<LayoutBounds, T> frameFunction;

        public Builder<T> withId(OptionIdentifier<?> id) {
            this.id = id;
            return this;
        }

        public Builder<T> withTitle(TextComponent title) {
            this.title = title;
            return this;
        }

        public Builder<T> withFrameFunction(Function<LayoutBounds, T> frameFunction) {
            this.frameFunction = frameFunction;
            return this;
        }

        public Builder<T> withOnSelect(BooleanSupplier onSelect) {
            this.onSelect = onSelect;
            return this;
        }

        public Builder<T> withPage(OptionPage page) {
            this.page = page;
            return this;
        }

        public Builder<T> withModOptions(ModOptions modOptions) {
            this.modOptions = modOptions;
            return this;
        }

        public Tab<T> build() {
            return new Tab<T>(this.id, this.modOptions, this.title, this.page, this.onSelect, this.frameFunction);
        }

        public Tab<ScrollableFrame> from(GuiScreen screen, ModOptions modOptions, OptionPage page, Holder<Integer> verticalScrollBarOffset, OptionStateStore optionStateStore) {
            return new Tab<>(page.getId(), modOptions, page.getName(), page, null, bounds -> {
                PageFrame pageFrame = PageFrame
                    .builder()
                    .withDimension(bounds)
                    .withModOptions(modOptions)
                    .withPage(page)
                    .withScreen(screen)
                    .withOptionStateStore(optionStateStore)
                    .build();
                ScrollableFrame scrollableFrame = ScrollableFrame
                    .builder()
                    .withDimension(bounds)
                    .withModOptions(modOptions)
                    .withScreen(screen)
                    .withFrame(pageFrame)
                    .withVerticalScrollBarOffset(verticalScrollBarOffset)
                    .build();
                pageFrame.setGroupToggleRebuildHandler(collapseKey -> {
                    scrollableFrame.rebuildContentFrame();
                    if (pageFrame.focusGroupHeader(collapseKey)) {
                        scrollableFrame.setFocused(pageFrame);
                    }
                });
                return scrollableFrame;
            });
        }

    }

}
