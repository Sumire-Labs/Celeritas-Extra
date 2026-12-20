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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/SodiumVideoOptionsScreen.java.
 * Minecraft 1.12.2 GuiScreen with Celeritas options read through an OptionsHost; action tabs follow their group's pages; no donation buttons, prompts or controller hooks.
 * The host keeps and saves the collapsed tab groups, and applying a new tab header collapse mode rebuilds the screen, as
 * upstream's apply hook for that setting does.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.impl.gui.VintageDrawContext;
import org.taumc.celeritas.impl.gui.VintageInteractionContext;

import com.sumirelabs.celeritasextra.client.gui.draw.ScissorStackDrawContext;
import com.sumirelabs.celeritasextra.client.gui.input.ContainerEventHandler;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.ActionTab;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.model.OptionsHost;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenDirection;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.AbstractFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.BasicFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionRow;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.action.OptionUndoAction;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab.Tab;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab.TabFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.search.SearchTextFieldWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionsScreenUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.FlatButtonWidget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.util.ChatAllowedCharacters;

public class RsoVideoOptionsScreen extends GuiScreen {

    private static final OptionsScreenUiState SHARED_UI_STATE = new OptionsScreenUiState();

    private static final double ASPECT_RATIO_16_9 = 16.0 / 9.0;
    private static final int TOOLBAR_BUTTON_WIDTH = 65;
    private static final int TOOLBAR_BUTTON_GAP = 4;
    private static final int TOOLBAR_BUTTON_Y_GAP = 5;
    private static final int TOP_ROW_HEIGHT = 20;
    private static final int TOP_ROW_Y_GAP = 26;

    private final GuiScreen prevScreen;
    private final OptionsHost host;
    private final OptionsScreenUiState uiState;
    private final InteractionContext interaction;
    private final Consumer<GuiScreen> display;
    private FlatButtonWidget applyButton, closeButton, undoButton;
    private boolean hasPendingChanges;
    private SearchTextFieldWidget searchTextField;
    private AbstractFrame rootFrame;
    private TabFrame tabFrame;
    private @Nullable ComponentPath previousArrowFocusPath;
    private @Nullable GuiEventListener currentArrowFocusLeaf;
    private @Nullable ScreenDirection lastArrowDirection;
    // Minecraft 1.12.2 does not remember the last input type, so the screen tracks it for init().
    private boolean lastInputKeyboard;
    // The root frame is the screen's only child; these mirror the screen-level drag state of modern screens.
    private boolean dragging;
    private int lastMouseX;
    private int lastMouseY;

    public RsoVideoOptionsScreen(GuiScreen prev, OptionsHost host) {
        this(prev, host, SHARED_UI_STATE, VintageInteractionContext.INSTANCE, screen -> Minecraft.getMinecraft().displayGuiScreen(screen));
    }

    RsoVideoOptionsScreen(GuiScreen prev, OptionsHost host, OptionsScreenUiState uiState, InteractionContext interaction, Consumer<GuiScreen> display) {
        this.prevScreen = prev;
        this.host = host;
        this.uiState = uiState;
        this.interaction = interaction;
        this.display = display;

        this.host.resetAllOptions();
    }

    public GuiScreen previousScreen() {
        return this.prevScreen;
    }

    public @Nullable FlatButtonWidget getApplyButton() {
        return this.applyButton;
    }

    public @Nullable FlatButtonWidget getCloseButton() {
        return this.closeButton;
    }

    public @Nullable FlatButtonWidget getUndoButton() {
        return this.undoButton;
    }

    public @Nullable SearchTextFieldWidget getSearchTextField() {
        return this.searchTextField;
    }

    public @Nullable TabFrame getTabFrame() {
        return this.tabFrame;
    }

    private void applyAllOptions() {
        RsoConfig.TabHeaderCollapseMode collapseMode = RsoConfig.config().getTabHeaderCollapseMode();
        this.host.applyAllOptions();
        // Applying can also leave this screen (turning the new GUI off), and then there is nothing to rebuild.
        if (RsoConfig.config().getTabHeaderCollapseMode() != collapseMode && (this.mc == null || this.mc.currentScreen == this)) {
            this.rebuildUI();
        }
    }

    // Hackalicious! Rebuild UI
    public void rebuildUI() {
        boolean wasSearchBarFocused = this.searchTextField.isFocused();
        this.clearArrowNavigationMemory();
        this.initGui();
        if (wasSearchBarFocused) this.focusSearchTextField();
    }

    private void refreshSearchResults() {
        this.clearArrowNavigationMemory();
        if (this.tabFrame != null) {
            this.tabFrame.refreshFromState();
        }
    }

    @Override
    public void initGui() {
        BaseWidget.setKeyboardFocusVisible(this.lastInputKeyboard);
        if (this.mc != null) {
            Keyboard.enableRepeatEvents(true);
        }

        this.rootFrame = this.parentFrameBuilder().build();
        this.dragging = false;

        if (this.searchTextField.isFocused()) {
            this.focusSearchTextField();
        } else if (this.restoreFocusedOptionForSelectedTab()) {
            this.rememberCurrentOptionFocus();
        } else {
            this.rootFrame.setFocused(true);
        }
    }

    private void focusSearchTextField() {
        this.searchTextField.setFocused(true);
        this.rootFrame.setFocused(this.searchTextField);
        this.rootFrame.setFocused(true);
    }

    private BasicFrame.Builder parentFrameBuilder() {
        // Calculates if resolution exceeds 16:9 ratio, force 16:9
        int newWidth = this.width;
        if ((float) this.width / (float) this.height > ASPECT_RATIO_16_9) {
            newWidth = (int) (this.height * ASPECT_RATIO_16_9);
        }

        LayoutBounds basicFrameDim = new LayoutBounds((this.width - newWidth) / 2, 0, newWidth, this.height);
        LayoutBounds tabFrameDim = new LayoutBounds(basicFrameDim.x() + basicFrameDim.width() / 20 / 2, basicFrameDim.y() + basicFrameDim.height() / 4 / 2, basicFrameDim.width() - (basicFrameDim.width() / 20), basicFrameDim.height() / 4 * 3);

        int toolbarY = tabFrameDim.getLimitY() + TOOLBAR_BUTTON_Y_GAP;
        LayoutBounds closeButtonDim = new LayoutBounds(toolbarButtonX(tabFrameDim, 0), toolbarY, TOOLBAR_BUTTON_WIDTH, TOP_ROW_HEIGHT);
        LayoutBounds applyButtonDim = new LayoutBounds(toolbarButtonX(tabFrameDim, 1), toolbarY, TOOLBAR_BUTTON_WIDTH, TOP_ROW_HEIGHT);
        LayoutBounds undoButtonDim = new LayoutBounds(toolbarButtonX(tabFrameDim, 2), toolbarY, TOOLBAR_BUTTON_WIDTH, TOP_ROW_HEIGHT);

        int topRowY = tabFrameDim.y() - TOP_ROW_Y_GAP;

        this.undoButton = new FlatButtonWidget(undoButtonDim, TextComponent.translatable("sodium.options.buttons.undo"), this.host::resetAllOptions, true, false);
        this.applyButton = new FlatButtonWidget(applyButtonDim, TextComponent.translatable("sodium.options.buttons.apply"), this::applyAllOptions, true, false);
        this.closeButton = new FlatButtonWidget(closeButtonDim, TextComponent.translatable("gui.done"), this::onClose, true, false);

        BasicFrame.Builder basicFrameBuilder = this.parentBasicFrameBuilder(basicFrameDim, tabFrameDim);

        LayoutBounds searchTextFieldDim = new LayoutBounds(tabFrameDim.x(), topRowY, tabFrameDim.width(), TOP_ROW_HEIGHT);
        this.searchTextField = new SearchTextFieldWidget(searchTextFieldDim, this.host.modOptions(), this.uiState,
                tabFrameDim.height(), this::refreshSearchResults);

        basicFrameBuilder.addChild(() -> this.searchTextField);

        return basicFrameBuilder;
    }

    // Toolbar buttons are laid out right-to-left: slot 0 is the rightmost (close).
    private static int toolbarButtonX(LayoutBounds tabFrameDim, int slotFromRight) {
        return tabFrameDim.getLimitX() - (slotFromRight + 1) * TOOLBAR_BUTTON_WIDTH - slotFromRight * TOOLBAR_BUTTON_GAP;
    }

    private BasicFrame.Builder parentBasicFrameBuilder(LayoutBounds parentBasicFrameDim, LayoutBounds tabFrameDim) {
        return BasicFrame.builder()
                .withDimension(parentBasicFrameDim)
                .withRenderOutline(false)
                .withScreen(this)
                .addChild(() -> {
                    this.tabFrame = TabFrame.createBuilder()
                            .setDimension(tabFrameDim)
                            .withScreen(this)
                            .shouldRenderOutline(false)
                            .setTabRailScrollBarOffset(this.uiState.tabFrameScrollBarOffset())
                            .setScrollSelectedTabIntoView(this.uiState.scrollSelectedTabIntoView())
                            .setTabRailSelectedTab(this.uiState.tabFrameSelectedTab())
                            .setTabRailSelectedGroup(this.uiState.tabFrameSelectedGroup())
                            .setManuallyCollapsedTabGroups(this.host.collapsedTabGroups())
                            .setOnTabGroupsChanged(this.host::saveCollapsedTabGroups)
                            .setOptionPageScrollBarOffset(this.uiState.optionPageScrollBarOffset())
                            .setOptionStateStore(this.uiState)
                            .addTabs(this::addTabs)
                            .onSetTab(() -> {
                                this.uiState.optionPageScrollBarOffset().set(0);
                            })
                            .build();
                    return this.tabFrame;
                })
                .addChild(() -> this.undoButton)
                .addChild(() -> this.applyButton)
                .addChild(() -> this.closeButton);
    }

    private void addTabs(List<Tab<?>> tabs) {
        for (ModOptions config : this.host.modOptions()) {
            for (OptionPage page : config.pages()) {
                tabs.add(Tab.builder().from(this, config, page, this.uiState.optionPageScrollBarOffset(), this.uiState));
            }
            for (ActionTab actionTab : this.host.actionTabs()) {
                if (actionTab.configId().equals(config.configId())) {
                    tabs.add(Tab.builder()
                            .withId(actionTab.id())
                            .withTitle(actionTab.title())
                            .withModOptions(config)
                            .withOnSelect(actionTab.onSelect())
                            .build());
                }
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.render(new ScissorStackDrawContext(new VintageDrawContext()), mouseX, mouseY, partialTicks);
    }

    void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.updateControls();
        this.rootFrame.render(context, mouseX, mouseY, delta);
    }

    private void updateControls() {
        boolean hasChanges = this.host.anyOptionChanged();

        this.applyButton.setEnabled(hasChanges);
        this.undoButton.setVisible(hasChanges);
        this.closeButton.setEnabled(!hasChanges);

        this.hasPendingChanges = hasChanges;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.mouseClicked((double) mouseX, mouseY, mouseButton);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.lastInputKeyboard = false;
        this.clearArrowNavigationMemory();
        String previousTabKey = this.getSelectedTabKey();
        this.lastMouseX = (int) mouseX;
        this.lastMouseY = (int) mouseY;

        boolean handled = false;
        if (this.rootFrame.isMouseOver(mouseX, mouseY)) {
            handled = true;
            if (this.rootFrame.mouseClicked(this.interaction, mouseX, mouseY, button)) {
                this.rootFrame.setFocused(true);
                if (button == 0) {
                    this.dragging = true;
                }
            }
        }
        this.afterInput(previousTabKey);

        return handled;
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        this.mouseReleased((double) mouseX, mouseY, state);
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = false;
        if (button == 0 && this.dragging) {
            this.dragging = false;
            handled = this.rootFrame.mouseReleased(this.interaction, mouseX, mouseY, button);
        }

        if (button == 0 && this.rootFrame != null) {
            this.rootFrame.releaseActionButtonLayoutHolds();
        }

        return handled;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        this.mouseDragged(mouseX, mouseY, clickedMouseButton, mouseX - this.lastMouseX, mouseY - this.lastMouseY);
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return this.dragging && button == 0 && this.rootFrame.mouseDragged(this.interaction, mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();

        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int mouseX = Mouse.getEventX() * this.width / this.mc.displayWidth;
            int mouseY = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
            this.mouseScrolled(mouseX, mouseY, wheel > 0 ? 1.0 : -1.0);
        }
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        return this.rootFrame.isMouseOver(mouseX, mouseY) && this.rootFrame.mouseScrolled(this.interaction, mouseX, mouseY, 0.0, amount);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        KeyInput input = new KeyInput(keyCode, typedChar, isShiftKeyDown(), isCtrlKeyDown(), isAltKeyDown());
        if (!this.keyPressed(input) && ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
            this.charTyped(typedChar);
        }
    }

    public boolean charTyped(char character) {
        return this.rootFrame.charTyped(this.interaction, character);
    }

    public boolean keyPressed(KeyInput input) {
        BaseWidget.setKeyboardFocusVisible(true);
        this.lastInputKeyboard = true;

        String previousTabKey = this.getSelectedTabKey();

        if (this.isSearchShortcut(input)) {
            this.focusSearchTextField();
            this.searchTextField.selectAllText();
            this.clearArrowNavigationMemory();

            return true;
        }

        if (input.isEscape() && this.handleFocusedOptionBackNavigation()) {
            this.clearArrowNavigationMemory();
            this.afterInput(previousTabKey);

            return true;
        }

        if (input.isEscape() && this.clearSearchText()) {
            this.clearArrowNavigationMemory();

            return true;
        }

        if (input.key() == Keyboard.KEY_P && input.hasShiftDown() && !this.isSearchTextFieldFocused()) {
            this.display.accept(new GuiVideoSettings(this.prevScreen, this.mc.gameSettings));

            return true;
        }

        if (!this.isSearchTextFieldFocused()) {
            if (this.isUndoShortcut(input) && this.undoFocusedOption()) {
                this.clearArrowNavigationMemory();
                this.afterInput(previousTabKey);

                return true;
            }

            if (this.keyPressedOptionListNavigation(input)) {
                this.clearArrowNavigationMemory();
                this.afterInput(previousTabKey);

                return true;
            }

            if (this.isApplyShortcut(input)) {
                if (this.rootFrame.keyPressed(this.interaction, input)) {
                    this.clearArrowNavigationMemory();
                    this.afterInput(previousTabKey);

                    return true;
                }

                if (this.host.anyOptionChanged()) {
                    this.applyAllOptions();
                    this.updateControls();
                    this.clearArrowNavigationMemory();
                    this.afterInput(previousTabKey);

                    return true;
                }
            }
        }

        ScreenDirection arrowDirection = getArrowDirection(input);
        if (arrowDirection != null) {
            return this.keyPressedArrow(input, arrowDirection);
        }

        this.clearArrowNavigationMemory();

        boolean handled = this.screenKeyPressed(input);
        if (handled) {
            this.afterInput(previousTabKey);
        }

        return handled;
    }

    /** What a modern screen does with a key nothing above claimed: close on Escape, pass it on, then move focus on Tab. */
    private boolean screenKeyPressed(KeyInput input) {
        if (input.isEscape() && this.shouldCloseOnEsc()) {
            this.onClose();
            return true;
        }

        if (this.rootFrame.keyPressed(this.interaction, input)) {
            return true;
        }

        if (input.key() == Keyboard.KEY_TAB) {
            FocusNavigationEvent navigation = new FocusNavigationEvent.TabNavigation(!input.hasShiftDown());
            ComponentPath path = this.rootFrame.nextFocusPath(navigation);
            if (path == null) {
                this.clearFocus();
                path = this.rootFrame.nextFocusPath(navigation);
            }

            if (path != null) {
                this.changeFocus(path);
            }
        }

        return false;
    }

    private boolean isSearchShortcut(KeyInput input) {
        return input.key() == Keyboard.KEY_F && input.hasControlDown();
    }

    private boolean isUndoShortcut(KeyInput input) {
        return input.key() == Keyboard.KEY_Z && input.hasControlDown();
    }

    private boolean isApplyShortcut(KeyInput input) {
        return input.isConfirmation();
    }

    private boolean isSearchTextFieldFocused() {
        return this.searchTextField != null && this.searchTextField.isFocused();
    }

    private boolean clearSearchText() {
        if (this.searchTextField == null || !this.searchTextField.hasText()) {
            return false;
        }

        this.searchTextField.clearText();
        this.focusSearchTextField();

        return true;
    }

    private boolean keyPressedOptionListNavigation(KeyInput input) {
        if (this.tabFrame == null || this.rootFrame == null) {
            return false;
        }

        OptionRow target;
        boolean handled = true;

        switch (input.key()) {
            case Keyboard.KEY_HOME -> {
                this.tabFrame.scrollSelectedPageToStart();
                target = this.tabFrame.findFirstSelectedOptionRow();
            }
            case Keyboard.KEY_END -> {
                this.tabFrame.scrollSelectedPageToEnd();
                target = this.tabFrame.findLastSelectedOptionRow();
            }
            case Keyboard.KEY_PRIOR -> {
                handled = this.tabFrame.scrollSelectedPage(-1);
                target = this.tabFrame.findFirstVisibleSelectedOptionRow();
            }
            case Keyboard.KEY_NEXT -> {
                handled = this.tabFrame.scrollSelectedPage(1);
                target = this.tabFrame.findLastVisibleSelectedOptionRow();
            }
            default -> {
                return false;
            }
        }

        return this.focusOptionRow(target) || handled;
    }

    private boolean undoFocusedOption() {
        OptionRow focusedOptionRow = this.getFocusedOptionRow();
        if (focusedOptionRow == null) {
            return false;
        }

        if (focusedOptionRow.undoFocusedActionButton(this.interaction)) {
            this.updateControls();
            return true;
        }

        if (!OptionUndoAction.canUndo(focusedOptionRow.getOption())) {
            return false;
        }

        OptionUndoAction.undoChanges(focusedOptionRow.getOption());
        focusedOptionRow.clearActionButtonFocus();
        this.updateControls();

        return true;
    }

    private boolean restoreFocusedOptionForSelectedTab() {
        if (this.tabFrame == null) {
            return false;
        }

        String tabKey = this.getSelectedTabKey();
        if (tabKey == null) {
            return false;
        }

        OptionIdentifier<?> optionId = this.uiState.focusedOptionIdsByTab().get(tabKey);

        return optionId != null && this.focusOptionRow(this.tabFrame.findSelectedOptionRow(optionId));
    }

    private boolean focusOptionRow(@Nullable OptionRow optionRow) {
        if (optionRow == null || this.rootFrame == null || !this.rootFrame.focusOptionRow(optionRow)) {
            return false;
        }

        this.rootFrame.setFocused(true);

        return true;
    }

    private void afterInput(@Nullable String previousTabKey) {
        if (this.isSearchTextFieldFocused()) {
            return;
        }

        if (!Objects.equals(previousTabKey, this.getSelectedTabKey()) && this.restoreFocusedOptionForSelectedTab()) {
            return;
        }

        this.rememberCurrentOptionFocus();
    }

    private void rememberCurrentOptionFocus() {
        OptionRow focusedOptionRow = this.getFocusedOptionRow();
        String tabKey = this.getSelectedTabKey();
        OptionIdentifier<?> optionId = focusedOptionRow == null ? null : CeleritasOptions.id(focusedOptionRow.getOption());

        if (tabKey != null && optionId != null) {
            this.uiState.focusedOptionIdsByTab().put(tabKey, optionId);
        }
    }

    private @Nullable OptionRow getFocusedOptionRow() {
        return this.rootFrame == null ? null : findFocusedOptionRow(this.rootFrame);
    }

    private boolean handleFocusedOptionBackNavigation() {
        OptionRow focusedOptionRow = this.getFocusedOptionRow();

        return focusedOptionRow != null && focusedOptionRow.handleBackNavigation();
    }

    private static @Nullable OptionRow findFocusedOptionRow(GuiEventListener listener) {
        if (listener instanceof OptionRow optionRow && optionRow.isFocused()) {
            return optionRow;
        }

        if (listener instanceof ContainerEventHandler container) {
            GuiEventListener focused = container.getFocused();
            if (focused != null) {
                return findFocusedOptionRow(focused);
            }
        }

        return null;
    }

    public @Nullable String getSelectedTabKey() {
        return this.tabFrame == null ? null : this.tabFrame.getSelectedTabKey().orElse(null);
    }

    public @Nullable GuiEventListener getFocusedLeaf() {
        ComponentPath path = this.rootFrame == null ? null : this.rootFrame.getCurrentFocusPath();
        return path == null ? null : path.leafComponent();
    }

    private boolean keyPressedArrow(KeyInput input, ScreenDirection direction) {
        if (this.rootFrame.keyPressed(this.interaction, input)) {
            this.clearArrowNavigationMemory();
            this.rememberCurrentOptionFocus();
            return true;
        }

        ComponentPath currentFocusPath = this.rootFrame.getCurrentFocusPath();
        if (this.restorePreviousArrowFocus(direction, currentFocusPath)) {
            this.rememberCurrentOptionFocus();
            return true;
        }

        ComponentPath nextFocusPath = this.rootFrame.nextFocusPath(new FocusNavigationEvent.ArrowNavigation(direction));
        if (nextFocusPath == null) {
            this.clearArrowNavigationMemory();
            return false;
        }

        this.changeFocus(nextFocusPath);
        this.rememberArrowNavigation(direction, currentFocusPath, nextFocusPath);
        this.rememberCurrentOptionFocus();

        return true;
    }

    private boolean restorePreviousArrowFocus(ScreenDirection direction, @Nullable ComponentPath currentFocusPath) {
        if (this.previousArrowFocusPath == null
                || this.lastArrowDirection == null
                || currentFocusPath == null
                || direction != this.lastArrowDirection.getOpposite()
                || currentFocusPath.leafComponent() != this.currentArrowFocusLeaf
                || !containsFocusLeaf(this.rootFrame, this.previousArrowFocusPath.leafComponent())) {
            return false;
        }

        ComponentPath previousPath = this.previousArrowFocusPath;
        this.changeFocus(previousPath);
        this.previousArrowFocusPath = currentFocusPath;
        this.currentArrowFocusLeaf = previousPath.leafComponent();
        this.lastArrowDirection = direction;

        return true;
    }

    private void rememberArrowNavigation(ScreenDirection direction, @Nullable ComponentPath previousPath, ComponentPath currentPath) {
        if (previousPath == null || previousPath.leafComponent() == currentPath.leafComponent()) {
            this.clearArrowNavigationMemory();
            return;
        }

        this.previousArrowFocusPath = previousPath;
        this.currentArrowFocusLeaf = currentPath.leafComponent();
        this.lastArrowDirection = direction;
    }

    private void clearArrowNavigationMemory() {
        this.previousArrowFocusPath = null;
        this.currentArrowFocusLeaf = null;
        this.lastArrowDirection = null;
    }

    private void clearFocus() {
        ComponentPath currentFocusPath = this.rootFrame.getCurrentFocusPath();
        if (currentFocusPath != null) {
            currentFocusPath.applyFocus(false);
        }
    }

    private void changeFocus(ComponentPath path) {
        this.clearFocus();
        path.applyFocus(true);
        this.rootFrame.setFocused(true);
    }

    private static boolean containsFocusLeaf(GuiEventListener component, GuiEventListener leaf) {
        if (component == leaf) {
            return true;
        }

        if (component instanceof ContainerEventHandler container) {
            for (GuiEventListener child : container.children()) {
                if (containsFocusLeaf(child, leaf)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static @Nullable ScreenDirection getArrowDirection(KeyInput input) {
        return switch (input.key()) {
            case Keyboard.KEY_LEFT -> ScreenDirection.LEFT;
            case Keyboard.KEY_RIGHT -> ScreenDirection.RIGHT;
            case Keyboard.KEY_UP -> ScreenDirection.UP;
            case Keyboard.KEY_DOWN -> ScreenDirection.DOWN;
            default -> null;
        };
    }

    public boolean shouldCloseOnEsc() {
        return !this.hasPendingChanges;
    }

    public void onClose() {
        this.uiState.lastSearch().set("");
        this.uiState.lastSearchIndex().set(0);
        this.uiState.updateSearchResults(false, List.of());
        this.uiState.clearOptionUiStates();
        this.uiState.focusedOptionIdsByTab().clear();
        this.display.accept(this.prevScreen);
    }

    @Override
    public void onGuiClosed() {
        if (this.mc != null) {
            Keyboard.enableRepeatEvents(false);
        }
    }

}
