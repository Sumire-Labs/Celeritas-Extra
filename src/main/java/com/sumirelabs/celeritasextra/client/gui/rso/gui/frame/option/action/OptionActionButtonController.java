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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/action/OptionActionButtonController.java.
 * Celeritas Option and the GuiEventListener focus layer; click sounds come from the InteractionContext; no narration or Controlify guides.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.action;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.input.ContainerEventHandler;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenDirection;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;

public final class OptionActionButtonController {

    private final Supplier<LayoutBounds> rowBoundsSupplier;
    private final Supplier<Option<?>> optionSupplier;
    private final List<ActionButton> buttons;
    private final ActionButton undoButton;
    private @Nullable GuiEventListener focusedChild;
    private int heldActionButtonWidth = -1;
    private boolean hideNewActionButtons;

    public OptionActionButtonController(Supplier<LayoutBounds> rowBoundsSupplier, Supplier<Option<?>> optionSupplier) {
        this.rowBoundsSupplier = rowBoundsSupplier;
        this.optionSupplier = optionSupplier;
        // Ordered left-to-right: reset sits to the left of undo.
        this.buttons = new ArrayList<>(2);
        this.buttons.add(new ActionButton(0, OptionResetAction.ICON, OptionResetAction::isVisible, OptionResetAction::isActive, OptionResetAction::resetToDefault));
        this.undoButton = new ActionButton(1, OptionUndoAction.ICON, OptionUndoAction::isVisible, OptionUndoAction::isActive, OptionUndoAction::undoChanges);
        this.buttons.add(this.undoButton);
    }

    public int actionButtonWidth() {
        if (this.isLayoutHeld()) {
            return this.heldActionButtonWidth;
        }

        return this.naturalReservedWidth();
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        if (this.optionSupplier.get() == null) {
            return false;
        }

        for (ActionButton button : this.buttons) {
            if (button.visible() && button.element.isMouseOver(mouseX, mouseY)) {
                return true;
            }
        }

        return false;
    }

    public void render(DrawContext context, int mouseX, int mouseY) {
        this.pruneInvisibleFocus();

        if (this.optionSupplier.get() == null) {
            return;
        }

        for (ActionButton button : this.buttons) {
            if (button.visible()) {
                button.element.render(context, mouseX, mouseY, this.getFocused() == button.element);
            }
        }
    }

    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int mouseButton) {
        if (mouseButton != 0 || this.optionSupplier.get() == null) {
            return false;
        }

        for (ActionButton button : this.buttons) {
            if (button.visible() && button.element.isMouseOver(mouseX, mouseY)) {
                this.setFocused(button.element);
                button.element.mouseClicked(context, mouseX, mouseY, mouseButton);
                return true;
            }
        }

        return false;
    }

    public boolean keyPressedFocusedChild(InteractionContext context, KeyInput input) {
        GuiEventListener focusedChild = this.getFocused();

        return focusedChild != null && focusedChild.keyPressed(context, input);
    }

    public FocusPathResult nextFocusPath(ContainerEventHandler parent, GuiEventListener owner, boolean ownerFocused, FocusNavigationEvent navigation) {
        GuiEventListener focusedChild = this.getFocused();

        if (focusedChild != null) {
            return this.nextFocusPathFromChild(parent, owner, focusedChild, navigation);
        }

        GuiEventListener firstActionButton = this.firstVisibleActionButton();

        if (ownerFocused && firstActionButton != null && this.shouldEnterActionButton(navigation)) {
            return FocusPathResult.handled(this.childFocusPath(parent, firstActionButton));
        }

        return FocusPathResult.unhandled();
    }

    private FocusPathResult nextFocusPathFromChild(ContainerEventHandler parent, GuiEventListener owner, GuiEventListener focusedChild, FocusNavigationEvent navigation) {
        ComponentPath childPath = focusedChild.nextFocusPath(navigation);

        if (childPath != null) {
            return FocusPathResult.handled(ComponentPath.path(parent, childPath));
        }

        List<GuiEventListener> active = this.activeButtonElements();
        int index = active.indexOf(focusedChild);

        if (this.shouldEnterActionButton(navigation)) {
            if (index >= 0 && index + 1 < active.size()) {
                return FocusPathResult.handled(this.childFocusPath(parent, active.get(index + 1)));
            }

            return FocusPathResult.handled(null);
        }

        if (this.shouldReturnToControl(navigation)) {
            if (index > 0) {
                return FocusPathResult.handled(this.childFocusPath(parent, active.get(index - 1)));
            }

            return FocusPathResult.handled(ComponentPath.leaf(owner));
        }

        return FocusPathResult.handled(null);
    }

    public @Nullable ComponentPath currentFocusPath(ContainerEventHandler parent, GuiEventListener owner, boolean ownerFocused) {
        GuiEventListener focusedChild = this.getFocused();

        if (focusedChild != null) {
            return ComponentPath.path(parent, focusedChild.getCurrentFocusPath());
        }

        return ownerFocused ? ComponentPath.leaf(owner) : null;
    }

    public List<GuiEventListener> children() {
        return this.activeButtonElements();
    }

    public @Nullable GuiEventListener getFocused() {
        return this.focusedChild;
    }

    private void pruneInvisibleFocus() {
        if (this.focusedChild != null && !this.isFocusedChildVisible()) {
            this.clearFocus();
        }
    }

    public void setFocused(@Nullable GuiEventListener focused) {
        if (this.focusedChild == focused) {
            return;
        }

        if (this.focusedChild != null) {
            this.focusedChild.setFocused(false);
        }

        this.focusedChild = focused;

        if (focused != null) {
            focused.setFocused(true);
        }
    }

    public void holdLayout(boolean hideButton) {
        if (!this.isLayoutHeld()) {
            for (ActionButton button : this.buttons) {
                button.heldVisible = button.naturallyVisible();
            }
            this.heldActionButtonWidth = this.naturalReservedWidth();
        }

        this.hideNewActionButtons = hideButton;

        if (this.focusedChild != null && !this.isFocusedChildVisible()) {
            this.clearFocus();
        }
    }

    public void releaseLayoutHold() {
        this.heldActionButtonWidth = -1;
        this.hideNewActionButtons = false;
        for (ActionButton button : this.buttons) {
            button.heldVisible = false;
        }
    }

    public void clearFocus() {
        if (this.focusedChild != null) {
            this.focusedChild.setFocused(false);
        }

        this.focusedChild = null;
    }

    public boolean undoFocusedButton(InteractionContext context) {
        return this.getFocused() == this.undoButton.element
            && this.undoButton.element.performAction(context);
    }

    private int naturalReservedWidth() {
        if (this.optionSupplier.get() == null) {
            return 0;
        }

        int height = this.rowBounds().height();
        int reserved = 0;

        for (ActionButton button : this.buttons) {
            if (button.naturallyVisible()) {
                reserved += height;
            }
        }

        return reserved;
    }

    private boolean isLayoutHeld() {
        return this.heldActionButtonWidth >= 0;
    }

    private boolean isFocusedChildVisible() {
        for (ActionButton button : this.buttons) {
            if (button.element == this.focusedChild) {
                return button.visible() && button.element.isActive();
            }
        }

        return true;
    }

    private List<GuiEventListener> activeButtonElements() {
        List<GuiEventListener> active = new ArrayList<>(this.buttons.size());

        for (ActionButton button : this.buttons) {
            if (button.visible() && button.element.isActive()) {
                active.add(button.element);
            }
        }

        return active;
    }

    private @Nullable GuiEventListener firstVisibleActionButton() {
        for (ActionButton button : this.buttons) {
            if (button.visible() && button.element.isActive()) {
                return button.element;
            }
        }

        return null;
    }

    private LayoutBounds rowBounds() {
        return this.rowBoundsSupplier.get();
    }

    private ComponentPath childFocusPath(ContainerEventHandler parent, GuiEventListener child) {
        return ComponentPath.path(parent, ComponentPath.leaf(child));
    }

    private boolean shouldEnterActionButton(FocusNavigationEvent navigation) {
        if (navigation instanceof FocusNavigationEvent.ArrowNavigation arrowNavigation) {
            return arrowNavigation.direction() == ScreenDirection.RIGHT;
        }

        return navigation instanceof FocusNavigationEvent.TabNavigation(boolean forward) && forward;
    }

    private boolean shouldReturnToControl(FocusNavigationEvent navigation) {
        if (navigation instanceof FocusNavigationEvent.ArrowNavigation arrowNavigation) {
            return arrowNavigation.direction() == ScreenDirection.LEFT;
        }

        return navigation instanceof FocusNavigationEvent.TabNavigation(boolean forward) && !forward;
    }

    private final class ActionButton {

        private final int index;
        private final OptionActionButtonElement element;
        private boolean heldVisible;

        private ActionButton(int index, String icon, Predicate<Option<?>> visiblePredicate, Predicate<Option<?>> activePredicate, Consumer<Option<?>> action) {
            this.index = index;
            this.element = new OptionActionButtonElement(
                OptionActionButtonController.this.rowBoundsSupplier,
                OptionActionButtonController.this.optionSupplier,
                this::buttonsFromRight,
                icon,
                visiblePredicate,
                activePredicate,
                action,
                OptionActionButtonController.this::clearFocus
            );
        }

        private boolean naturallyVisible() {
            return this.element.isVisible();
        }

        private boolean visible() {
            return this.naturallyVisible()
                && (!isLayoutHeld() || !hideNewActionButtons || this.heldVisible);
        }

        private int buttonsFromRight() {
            int slot = 1;

            for (int i = this.index + 1; i < buttons.size(); i++) {
                if (buttons.get(i).visible()) {
                    slot++;
                }
            }

            return slot;
        }

    }

    public record FocusPathResult(boolean handled, @Nullable ComponentPath path) {

        private static FocusPathResult handled(@Nullable ComponentPath path) {
            return new FocusPathResult(true, path);
        }

        private static FocusPathResult unhandled() {
            return new FocusPathResult(false, null);
        }

    }

}
