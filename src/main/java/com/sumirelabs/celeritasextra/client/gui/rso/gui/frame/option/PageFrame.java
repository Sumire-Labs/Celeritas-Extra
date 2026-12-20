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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/PageFrame.java.
 * Celeritas pages: rows and headings are cached by OptionIdentifier, the mod theme is the shared GuiTheme in ModOptions, and the tooltip is drawn from render(DrawContext, ...).
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import org.apache.commons.lang3.Validate;
import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.AbstractFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultOrder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.LabelWidget;

import net.minecraft.client.gui.GuiScreen;

public class PageFrame extends AbstractFrame {

    protected final OptionPage page;
    private final OptionStateStore optionStateStore;
    private final OptionRowFactory optionRowFactory;
    private final OptionTooltipController tooltipController;
    private final Map<OptionIdentifier<?>, LabelWidget> groupHeaderWidgets = new HashMap<>();
    private final Map<OptionIdentifier<?>, OptionRow> optionRowWidgets = new HashMap<>();
    private @Nullable Consumer<OptionIdentifier<?>> groupToggleRebuildHandler;
    private PageLayout layout;

    public PageFrame(GuiScreen screen, LayoutBounds dim, boolean renderOutline, OptionPage page, ModOptions modOptions, OptionStateStore optionStateStore) {
        this(screen, dim, renderOutline, page, modOptions, optionStateStore, new OptionTooltipController(dim, page, modOptions, optionStateStore));
    }

    PageFrame(GuiScreen screen, LayoutBounds dim, boolean renderOutline, OptionPage page, ModOptions modOptions, OptionStateStore optionStateStore, OptionTooltipController tooltipController) {
        super(dim, screen, renderOutline, modOptions);
        this.page = page;
        this.optionStateStore = optionStateStore;
        this.optionRowFactory = new OptionRowFactory(this.optionRowTheme(), this.optionStateStore);
        this.tooltipController = tooltipController;
        this.setupFrame();
        this.buildFrame();
    }

    public static Builder builder() {
        return new Builder();
    }

    public void setupFrame() {
        RsoConfig.ConfigData config = RsoConfig.config();
        this.layout = PageLayout.create(this.page, config.isHideNonMatchingOptions() && this.optionStateStore.searchActive(),
            this.optionStateStore.searchResults(), SearchResultOrder.DEFAULT,
            config.getDisabledOptionVisibility() == RsoConfig.DisabledOptionVisibility.HIDDEN,
            config.isCollapsibleGroups(), this.optionStateStore.collapsedOptionGroups());
        this.setContentHeight(this.layout.contentHeight());
        this.optionRowFactory.registerParentBounds(this.layout, this.getFrameDim());
    }

    @Override
    public void rebuildFrameContent() {
        this.setupFrame();
        this.buildFrame();
    }

    @Override
    public void buildFrame() {
        this.children.clear();
        this.optionRows.clear();

        for (PageLayout.Row row : this.layout.rows()) {
            if (row instanceof PageLayout.LabelRow labelRow) {
                this.children.add(this.createLabelWidget(labelRow));
            } else if (row instanceof PageLayout.OptionRow optionRow) {
                this.addOptionRow(optionRow);
            }
        }

        super.buildFrame();
    }

    private LabelWidget createLabelWidget(PageLayout.LabelRow labelRow) {
        LayoutBounds dim = this.createRowDimension(labelRow.y());
        int labelColor = this.labelColor();

        if (!labelRow.collapsible()) {
            return new LabelWidget(dim, labelRow.text(), labelColor);
        }

        OptionIdentifier<?> collapseKey = labelRow.collapseKey();
        LabelWidget widget = this.groupHeaderWidgets.computeIfAbsent(collapseKey, key ->
            new LabelWidget(dim, labelRow.text(), labelColor, this.optionRowTheme(), key, () -> this.toggleGroup(key), labelRow.collapsed()));
        widget.setDim(dim);
        widget.setCollapsed(labelRow.collapsed());

        return widget;
    }

    private void toggleGroup(OptionIdentifier<?> collapseKey) {
        Set<OptionIdentifier<?>> collapsed = this.optionStateStore.collapsedOptionGroups();
        if (!collapsed.remove(collapseKey)) {
            collapsed.add(collapseKey);
        }
        if (this.groupToggleRebuildHandler != null) {
            this.groupToggleRebuildHandler.accept(collapseKey);
        } else {
            this.rebuildFrameContent();
            this.focusGroupHeader(collapseKey);
        }
    }

    public void setGroupToggleRebuildHandler(@Nullable Consumer<OptionIdentifier<?>> groupToggleRebuildHandler) {
        this.groupToggleRebuildHandler = groupToggleRebuildHandler;
    }

    public boolean focusGroupHeader(OptionIdentifier<?> collapseKey) {
        for (GuiEventListener child : this.children) {
            if (child instanceof LabelWidget labelWidget && collapseKey.equals(labelWidget.collapseKey())) {
                this.setFocused(labelWidget);
                return true;
            }
        }

        return false;
    }

    private void addOptionRow(PageLayout.OptionRow row) {
        LayoutBounds rowDim = this.createRowDimension(row.y());
        this.children.add(this.getOptionRow(row.option(), rowDim));
    }

    private OptionRow getOptionRow(Option<?> option, LayoutBounds dim) {
        OptionIdentifier<?> optionId = CeleritasOptions.id(option);
        if (optionId == null) {
            return this.optionRowFactory.create(option, dim);
        }

        OptionRow optionRow = this.optionRowWidgets.get(optionId);
        if (optionRow == null || optionRow.getOption() != option) {
            optionRow = this.optionRowFactory.create(option, dim);
            this.optionRowWidgets.put(optionId, optionRow);
            return optionRow;
        }

        if (optionRow instanceof BaseWidget widget) {
            widget.setDim(dim);
        }
        this.optionRowFactory.registerOptionBounds(optionRow, dim);

        return optionRow;
    }

    private LayoutBounds createRowDimension(int y) {
        return LayoutBounds.relativeTo(this.getFrameDim(), 0, y, this.getWidth(), PageLayout.ROW_HEIGHT);
    }

    private void setContentHeight(int height) {
        this.setDim(this.getDimensions().withHeight(height));
    }

    @Override
    public void updateFrameDim(LayoutBounds dim) {
        this.setDim(dim);
        this.relayoutRows();
    }

    private void relayoutRows() {
        this.optionRowFactory.registerParentBounds(this.layout, this.getFrameDim());

        int childIndex = 0;
        for (PageLayout.Row row : this.layout.rows()) {
            if (childIndex >= this.children.size()) {
                return;
            }

            GuiEventListener child = this.children.get(childIndex++);
            if (child instanceof BaseWidget widget) {
                LayoutBounds rowDim = this.createRowDimension(row.y());
                widget.setDim(rowDim);
                if (child instanceof OptionRow optionRow) {
                    this.optionRowFactory.registerOptionBounds(optionRow, rowDim);
                }
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        this.tooltipController.render(context, this.optionRows, mouseX, mouseY);
    }

    private GuiTheme optionRowTheme() {
        return RsoConfig.config().isColorThemes() ? this.modOptions.theme() : GuiThemes.DEFAULT_BUTTON;
    }

    private int labelColor() {
        return RsoConfig.config().isColorThemes() && RsoConfig.config().isThemedHeadersAndLabels()
            ? this.modOptions.theme().themeLighter
            : 0xFFFFFFFF;
    }

    public static class Builder {

        private LayoutBounds dim;
        private boolean renderOutline;
        private OptionPage page;
        private GuiScreen screen;
        private ModOptions modOptions;
        private OptionStateStore optionStateStore;

        public Builder withDimension(LayoutBounds dim) {
            this.dim = dim;
            return this;
        }

        public Builder withRenderOutline(boolean renderOutline) {
            this.renderOutline = renderOutline;
            return this;
        }

        public Builder withPage(OptionPage page) {
            this.page = page;
            return this;
        }

        public Builder withScreen(GuiScreen screen) {
            this.screen = screen;
            return this;
        }

        public Builder withModOptions(ModOptions modConfig) {
            this.modOptions = modConfig;
            return this;
        }

        public Builder withOptionStateStore(OptionStateStore optionStateStore) {
            this.optionStateStore = optionStateStore;
            return this;
        }

        public PageFrame build() {
            Validate.notNull(this.dim, "Dimension must be specified");
            Validate.notNull(this.page, "Option Page must be specified");
            Validate.notNull(this.screen, "Screen must be specified");
            Validate.notNull(this.modOptions, "Mod Options must be specified");
            Validate.notNull(this.optionStateStore, "Option state store must be specified");

            return new PageFrame(this.screen, this.dim, this.renderOutline, this.page, this.modOptions, this.optionStateStore);
        }

    }

}
