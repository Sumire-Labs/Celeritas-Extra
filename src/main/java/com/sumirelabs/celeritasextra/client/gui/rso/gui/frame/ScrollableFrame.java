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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/ScrollableFrame.java.
 * 1.12.2 GuiScreen, Celeritas DrawContext and InteractionContext; ModOptions is the Celeritas adapter.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;

import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionRow;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.ScrollBarWidget;

import net.minecraft.client.gui.GuiScreen;

public class ScrollableFrame extends AbstractFrame {

    protected final LayoutBounds frameOrigin;
    protected final AbstractFrame frame;
    private final int contentFrameWidth;
    private final Holder<Integer> verticalScrollBarOffsetHolder;
    private final Holder<Integer> horizontalScrollBarOffsetHolder;
    private ScrollFrameLayout scrollLayout;
    private ScrollBarWidget verticalScrollBar = null;
    private ScrollBarWidget horizontalScrollBar = null;

    public ScrollableFrame(LayoutBounds dim, GuiScreen screen, ModOptions modOptions, AbstractFrame frame, boolean renderOutline, Holder<Integer> verticalScrollBarOffset, Holder<Integer> horizontalScrollBarOffset) {
        super(dim, screen, renderOutline, modOptions);
        this.frame = frame;
        this.frameOrigin = new LayoutBounds(frame.getDimensions().x(), frame.getDimensions().y(), 0, 0);
        this.contentFrameWidth = frame.getDimensions().width();
        this.verticalScrollBarOffsetHolder = verticalScrollBarOffset;
        this.horizontalScrollBarOffsetHolder = horizontalScrollBarOffset;
        this.setupFrame();
        this.buildFrame();
    }

    public static Builder builder() {
        return new Builder();
    }

    public void setupFrame() {
        this.horizontalScrollBar = null;
        this.verticalScrollBar = null;
        this.scrollLayout = ScrollFrameLayout.create(this.getFrameDim(), this.contentFrameDim());
        this.applyContentFrameBounds(0, 0);

        if (this.scrollLayout.canScrollHorizontal()) {
            this.horizontalScrollBar = new ScrollBarWidget(this.scrollLayout.horizontalScrollBarBounds(), ScrollBarWidget.ScrollDirection.HORIZONTAL, this.contentFrameDim().width(), this.scrollLayout.viewport().width(), offset -> {
                this.applyContentFrameBounds(offset, this.verticalOffset());
                this.horizontalScrollBarOffsetHolder.set(offset);
            });
            this.horizontalScrollBar.setOffset(this.horizontalScrollBarOffsetHolder.getOrDefault(0));
        }

        if (this.scrollLayout.canScrollVertical()) {
            this.verticalScrollBar = new ScrollBarWidget(this.scrollLayout.verticalScrollBarBounds(), ScrollBarWidget.ScrollDirection.VERTICAL, this.contentFrameDim().height(), this.scrollLayout.viewport().height(), offset -> {
                this.applyContentFrameBounds(this.horizontalOffset(), offset);
                this.verticalScrollBarOffsetHolder.set(offset);
            }, this.scrollLayout.viewport());
            this.verticalScrollBar.setOffset(this.verticalScrollBarOffsetHolder.getOrDefault(0));
        }
    }

    public void rebuildContentFrame() {
        this.frame.rebuildFrameContent();
        this.setupFrame();
        this.buildFrame();
    }

    @Override
    public void rebuildFrameContent() {
        this.rebuildContentFrame();
    }

    @Override
    public void buildFrame() {
        this.children.clear();
        this.optionRows.clear();
        this.applyStoredScrollOffsets();

        if (this.scrollLayout.canScrollHorizontal()) {
            this.horizontalScrollBar.updateThumbLocation();
        }
        if (this.scrollLayout.canScrollVertical()) {
            this.verticalScrollBar.updateThumbLocation();
        }
        this.applyContentFrameBounds(this.horizontalOffset(), this.verticalOffset());

        if (this.scrollLayout.canScrollHorizontal()) {
            this.children.add(this.horizontalScrollBar);
        }
        if (this.scrollLayout.canScrollVertical()) {
            this.children.add(this.verticalScrollBar);
        }

        this.frame.buildFrame();
        this.children.add(this.frame);
        super.buildFrame();

        this.frame.registerFocusListener(element -> {
            if (element instanceof BaseWidget widget && this.scrollLayout.canScrollVertical()) {
                LayoutBounds dim = widget.getDimensions();
                this.verticalScrollBar.setOffset(this.scrollLayout.verticalScrollOffsetToInclude(dim, this.verticalScrollBar.getOffset()));
            }
        });
    }

    private void applyStoredScrollOffsets() {
        if (this.scrollLayout.canScrollHorizontal()) {
            this.horizontalScrollBar.setOffset(this.horizontalScrollBarOffsetHolder.getOrDefault(0));
        }
        if (this.scrollLayout.canScrollVertical()) {
            this.verticalScrollBar.setOffset(this.verticalScrollBarOffsetHolder.getOrDefault(0));
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (this.scrollLayout.hasScrollBars()) {
            if (this.renderOutline) {
                this.drawBorder(context, this.getFrameDim().x(), this.getFrameDim().y(), this.getFrameDim().getLimitX(), this.getFrameDim().getLimitY(), 0xFFAAAAAA);
            }
            LayoutBounds viewport = this.scrollLayout.viewport();
            this.applyScissor(context, viewport.x(), viewport.y(), viewport.width(), viewport.height(), () -> super.render(context, mouseX, mouseY, delta));
        } else {
            super.render(context, mouseX, mouseY, delta);
        }

        if (this.scrollLayout.canScrollHorizontal()) {
            this.horizontalScrollBar.render(context, mouseX, mouseY, delta);
        }
        if (this.scrollLayout.canScrollVertical()) {
            this.verticalScrollBar.render(context, mouseX, mouseY, delta);
        }
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        return super.mouseClicked(context, mouseX, mouseY, button)
            || (this.scrollLayout.canScrollHorizontal() && this.horizontalScrollBar.mouseClicked(context, mouseX, mouseY, button))
            || (this.scrollLayout.canScrollVertical() && this.verticalScrollBar.mouseClicked(context, mouseX, mouseY, button));
    }

    @Override
    public boolean mouseDragged(InteractionContext context, double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return super.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY)
            || (this.scrollLayout.canScrollHorizontal() && this.horizontalScrollBar.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY))
            || (this.scrollLayout.canScrollVertical() && this.verticalScrollBar.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY));
    }

    @Override
    public boolean mouseReleased(InteractionContext context, double mouseX, double mouseY, int button) {
        return super.mouseReleased(context, mouseX, mouseY, button)
            || (this.scrollLayout.canScrollHorizontal() && this.horizontalScrollBar.mouseReleased(context, mouseX, mouseY, button))
            || (this.scrollLayout.canScrollVertical() && this.verticalScrollBar.mouseReleased(context, mouseX, mouseY, button));
    }

    @Override
    public boolean mouseScrolled(InteractionContext context, double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return super.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount)
            || (this.scrollLayout.canScrollHorizontal() && this.horizontalScrollBar.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount))
            || (this.scrollLayout.canScrollVertical() && this.verticalScrollBar.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount));
    }

    public boolean scrollToStart() {
        if (!this.scrollLayout.canScrollVertical()) {
            return false;
        }
        return this.setVerticalOffset(0);
    }

    public boolean scrollToEnd() {
        if (!this.scrollLayout.canScrollVertical()) {
            return false;
        }
        return this.setVerticalOffset(Integer.MAX_VALUE);
    }

    public boolean scrollPage(int direction) {
        if (!this.scrollLayout.canScrollVertical() || direction == 0) {
            return false;
        }
        int pageSize = Math.max(ScrollBarWidget.SCROLL_STEP, this.scrollLayout.viewport().height() - 18);
        return this.setVerticalOffset(this.verticalScrollBar.getOffset() + direction * pageSize);
    }

    public @Nullable OptionRow findFirstOptionRow() {
        return this.findFirstOptionRow(control -> true);
    }

    public @Nullable OptionRow findLastOptionRow() {
        return this.findLastOptionRow(control -> true);
    }

    public @Nullable OptionRow findFirstVisibleOptionRow() {
        return this.findFirstOptionRow(this::isOptionRowVisible);
    }

    public @Nullable OptionRow findLastVisibleOptionRow() {
        return this.findLastOptionRow(this::isOptionRowVisible);
    }

    private boolean setVerticalOffset(int offset) {
        int previousOffset = this.verticalScrollBar.getOffset();
        this.verticalScrollBar.setOffset(offset);
        return this.verticalScrollBar.getOffset() != previousOffset;
    }

    private boolean isOptionRowVisible(OptionRow optionRow) {
        if (!this.scrollLayout.canScrollVertical()) {
            return true;
        }
        LayoutBounds dim = optionRow.getDimensions();
        return this.scrollLayout.overlapsViewport(dim);
    }

    private LayoutBounds contentFrameDim() {
        return new LayoutBounds(this.frameOrigin.x(), this.frameOrigin.y(), this.contentFrameWidth, this.frame.getDimensions().height());
    }

    private int horizontalOffset() {
        return this.horizontalScrollBar == null ? 0 : this.horizontalScrollBar.getOffset();
    }

    private int verticalOffset() {
        return this.verticalScrollBar == null ? 0 : this.verticalScrollBar.getOffset();
    }

    private void applyContentFrameBounds(int horizontalOffset, int verticalOffset) {
        this.frame.updateFrameDim(new LayoutBounds(
            this.frameOrigin.x() - horizontalOffset,
            this.frameOrigin.y() - verticalOffset,
            this.scrollLayout.contentWidth(),
            this.scrollLayout.contentHeight()
        ));
        this.collectOptionRows();
    }

    public static class Builder {

        private boolean renderOutline = false;
        private LayoutBounds dim = null;
        private AbstractFrame frame = null;
        private Holder<Integer> verticalScrollBarOffset = new Holder<>(0);
        private Holder<Integer> horizontalScrollBarOffset = new Holder<>(0);
        private GuiScreen screen;
        private ModOptions modOptions;

        public Builder withDimension(LayoutBounds dim) {
            this.dim = dim;
            return this;
        }

        public Builder withRenderOutline(boolean state) {
            this.renderOutline = state;
            return this;
        }

        public Builder withVerticalScrollBarOffset(Holder<Integer> verticalScrollBarOffset) {
            this.verticalScrollBarOffset = verticalScrollBarOffset;
            return this;
        }

        public Builder withHorizontalScrollBarOffset(Holder<Integer> horizontalScrollBarOffset) {
            this.horizontalScrollBarOffset = horizontalScrollBarOffset;
            return this;
        }

        public Builder withFrame(AbstractFrame frame) {
            this.frame = frame;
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

        public ScrollableFrame build() {
            return new ScrollableFrame(this.dim, this.screen, this.modOptions, this.frame, this.renderOutline, this.verticalScrollBarOffset, this.horizontalScrollBarOffset);
        }

    }

}
