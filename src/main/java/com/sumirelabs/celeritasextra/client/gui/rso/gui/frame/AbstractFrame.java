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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/AbstractFrame.java.
 * 1.12.2 GuiScreen, Celeritas DrawContext and the ContainerEventHandler focus layer; ModOptions is the Celeritas adapter.
 * Moving focus to another child also clears the focus left inside the old child, so a row there no longer looks focused.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.Renderable;

import com.sumirelabs.celeritasextra.client.gui.input.ContainerEventHandler;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionRow;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

import net.minecraft.client.gui.GuiScreen;

public abstract class AbstractFrame extends BaseWidget implements ContainerEventHandler {

    protected final GuiScreen screen;
    protected final List<GuiEventListener> children = new ArrayList<>();
    protected final List<OptionRow> optionRows = new ArrayList<>();
    protected final ModOptions modOptions;
    protected boolean renderOutline;
    private GuiEventListener focusedChild;
    private boolean dragging;
    private Consumer<GuiEventListener> focusListener;

    public AbstractFrame(LayoutBounds dim, GuiScreen screen, boolean renderOutline, ModOptions modOptions) {
        super(dim);
        this.screen = screen;
        this.renderOutline = renderOutline;
        this.modOptions = modOptions;
    }

    @Override
    public boolean mouseScrolled(InteractionContext context, double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        // Option rows get first chance (e.g. shift-scroll slider adjustments); nested frames are
        // reached by recursion, so their rows and scroll handling run via the frame branch.
        for (GuiEventListener element : this.children) {
            if (element instanceof OptionRow optionRow) {
                if (optionRow.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount)) {
                    return true;
                }
            } else if (element instanceof AbstractFrame frame && frame.mouseScrolled(context, mouseX, mouseY, horizontalAmount, verticalAmount)) {
                return true;
            }
        }
        return false;
    }

    public void buildFrame() {
        this.clearFocusIfFocusedChildRemoved();
        this.collectOptionRows();
    }

    public void rebuildFrameContent() {
        this.buildFrame();
    }

    public void updateFrameDim(LayoutBounds dim) {
        this.setDim(dim);
    }

    protected void collectOptionRows() {
        this.optionRows.clear();
        for (GuiEventListener element : this.children) {
            if (element instanceof AbstractFrame abstractFrame) {
                this.optionRows.addAll(abstractFrame.optionRows);
            }
            if (element instanceof OptionRow optionRow) {
                this.optionRows.add(optionRow);
            }
        }
    }

    protected void clearFocusIfFocusedChildRemoved() {
        GuiEventListener focused = this.getFocused();
        if (focused != null && !this.children.contains(focused)) {
            this.setFocused(null);
        }
    }

    public @Nullable OptionRow findFirstOptionRow(Predicate<OptionRow> predicate) {
        return this.optionRows.stream()
            .filter(predicate)
            .findFirst()
            .orElse(null);
    }

    public @Nullable OptionRow findLastOptionRow(Predicate<OptionRow> predicate) {
        for (int i = this.optionRows.size() - 1; i >= 0; i--) {
            OptionRow optionRow = this.optionRows.get(i);
            if (predicate.test(optionRow)) {
                return optionRow;
            }
        }
        return null;
    }

    public boolean focusOptionRow(OptionRow optionRow) {
        for (GuiEventListener child : this.children) {
            if (child == optionRow) {
                this.setFocused(optionRow);
                return true;
            }
            if (child instanceof AbstractFrame frame && frame.focusOptionRow(optionRow)) {
                this.setFocused(frame);
                return true;
            }
        }
        return false;
    }

    public void releaseActionButtonLayoutHolds() {
        for (OptionRow optionRow : this.optionRows) {
            optionRow.releaseActionButtonLayoutHold();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (this.renderOutline) {
            this.drawBorder(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), 0xFFAAAAAA);
        }
        for (GuiEventListener child : this.children) {
            if (child instanceof Renderable renderable) {
                renderable.render(context, mouseX, mouseY, delta);
            }
        }
    }

    public void applyScissor(DrawContext context, int x, int y, int width, int height, Runnable action) {
        context.enableScissor(x, y, x + width, y + height);
        action.run();
        context.disableScissor();
    }

    protected LayoutBounds getFrameDim() {
        return this.getDimensions();
    }

    public void registerFocusListener(Consumer<GuiEventListener> focusListener) {
        this.focusListener = focusListener;
    }

    @Override
    public boolean isDragging() {
        return this.dragging;
    }

    @Override
    public void setDragging(boolean dragging) {
        this.dragging = dragging;
    }

    @Override
    public @Nullable GuiEventListener getFocused() {
        return this.focusedChild;
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        if (this.focusedChild == focused) {
            return;
        }
        if (this.focusedChild != null) {
            // Leave nothing focused inside the old branch, as vanilla's changeFocus clears the old focus path.
            if (this.focusedChild instanceof ContainerEventHandler container) {
                container.setFocused(null);
            }
            this.focusedChild.setFocused(false);
        }
        this.focusedChild = focused;
        if (focused != null) {
            focused.setFocused(true);
        }
        if (this.focusListener != null) {
            this.focusListener.accept(focused);
        }
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return this.children;
    }

    @Override
    public boolean keyPressed(InteractionContext context, KeyInput input) {
        GuiEventListener focused = this.getFocused();
        return focused != null && focused.keyPressed(context, input);
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent navigation) {
        return ContainerEventHandler.super.nextFocusPath(navigation);
    }

}
