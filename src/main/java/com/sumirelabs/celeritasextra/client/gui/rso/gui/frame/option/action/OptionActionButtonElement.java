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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/action/OptionActionButtonElement.java.
 * Celeritas Option and the GuiEventListener focus layer; click sounds come from the InteractionContext; no narration or Controlify guides.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.action;

import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenRectangle;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;

final class OptionActionButtonElement implements GuiEventListener {

    private final Supplier<LayoutBounds> rowBoundsSupplier;
    private final Supplier<Option<?>> optionSupplier;
    private final IntSupplier buttonsFromRight;
    private final String icon;
    private final Predicate<Option<?>> visiblePredicate;
    private final Predicate<Option<?>> activePredicate;
    private final Consumer<Option<?>> action;
    private final Runnable afterAction;
    private boolean focused;

    OptionActionButtonElement(Supplier<LayoutBounds> rowBoundsSupplier, Supplier<Option<?>> optionSupplier,
                              IntSupplier buttonsFromRight, String icon, Predicate<Option<?>> visiblePredicate, Predicate<Option<?>> activePredicate,
                              Consumer<Option<?>> action, Runnable afterAction) {
        this.rowBoundsSupplier = rowBoundsSupplier;
        this.optionSupplier = optionSupplier;
        this.buttonsFromRight = buttonsFromRight;
        this.icon = icon;
        this.visiblePredicate = visiblePredicate;
        this.activePredicate = activePredicate;
        this.action = action;
        this.afterAction = afterAction;
    }

    @Override
    public boolean isActive() {
        Option<?> option = this.optionSupplier.get();

        return option != null && this.visiblePredicate.test(option) && this.activePredicate.test(option);
    }

    public boolean isVisible() {
        Option<?> option = this.optionSupplier.get();

        return option != null && this.visiblePredicate.test(option);
    }

    public LayoutBounds getDimensions() {
        return this.getButtonDim(this.rowBoundsSupplier.get());
    }

    public void render(DrawContext context, int mouseX, int mouseY, boolean focused) {
        Option<?> option = this.optionSupplier.get();

        if (option == null || !this.visiblePredicate.test(option)) {
            return;
        }

        boolean active = this.activePredicate.test(option);
        OptionActionButtonRenderer.render(context, this.icon, this.getButtonDim(this.rowBoundsSupplier.get()), mouseX, mouseY, focused, active);
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        return this.performAction(context);
    }

    @Override
    public boolean keyPressed(InteractionContext context, KeyInput input) {
        if (!this.focused || !input.isSelection()) {
            return false;
        }

        return this.performAction(context);
    }

    public boolean performAction(InteractionContext context) {
        Option<?> option = this.optionSupplier.get();

        if (option == null || !this.visiblePredicate.test(option) || !this.activePredicate.test(option)) {
            return false;
        }

        this.action.accept(option);
        context.playClickSound();
        this.afterAction.run();

        return true;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent navigation) {
        return this.isActive() && !this.focused ? ComponentPath.leaf(this) : null;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        Option<?> option = this.optionSupplier.get();

        return option != null && this.visiblePredicate.test(option) && this.activePredicate.test(option)
            && this.getButtonDim(this.rowBoundsSupplier.get()).contains(mouseX, mouseY);
    }

    @Override
    public ScreenRectangle getRectangle() {
        if (!this.isActive()) {
            return ScreenRectangle.empty();
        }

        LayoutBounds dim = this.getDimensions();

        return new ScreenRectangle(dim.x(), dim.y(), dim.width(), dim.height());
    }

    @Override
    public void setFocused(boolean focused) {
        this.focused = focused && this.isActive();
    }

    @Override
    public boolean isFocused() {
        return this.focused;
    }

    private LayoutBounds getButtonDim(LayoutBounds rowBounds) {
        return OptionActionButtonRenderer.buttonBounds(rowBounds, this.buttonsFromRight.getAsInt());
    }

}
