/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.input.Keyboard;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;

import com.sumirelabs.celeritasextra.client.gui.draw.TintedBlit;
import com.sumirelabs.celeritasextra.client.gui.input.ContainerEventHandler;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.input.MouseState;
import com.sumirelabs.celeritasextra.client.gui.model.ActionTab;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptionsAssembler;
import com.sumirelabs.celeritasextra.client.gui.model.OptionsHost;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionRow;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab.Tab;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab.TabFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionsScreenUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.TabHeaderWidget;

import net.minecraft.client.gui.GuiScreen;

import static org.junit.jupiter.api.Assertions.*;

class RsoScreenPortTest {

    private static final KeyInput ENTER = KeyInput.of(Keyboard.KEY_RETURN);
    private static final KeyInput ESCAPE = KeyInput.of(Keyboard.KEY_ESCAPE);
    private static final KeyInput CTRL_F = new KeyInput(Keyboard.KEY_F, '\0', false, true, false);
    private static final KeyInput CTRL_Z = new KeyInput(Keyboard.KEY_Z, '\0', false, true, false);

    /** Six pixels per character, nine-pixel lines; translations show their key. */
    private static final FontMetricsProvider FONT = new FontMetricsProvider() {

        @Override
        public int getStringWidth(TextComponent component) {
            return extractString(component).length() * 6;
        }

        @Override
        public String substrByWidth(String str, int maxWidth, boolean reverse) {
            int count = Math.clamp(maxWidth / 6, 0, str.length());
            return reverse ? str.substring(str.length() - count) : str.substring(0, count);
        }

        @Override
        public List<TextComponent> split(TextComponent component, int maxWidth) {
            return List.of(component);
        }

        @Override
        public String extractString(TextComponent component) {
            if (component instanceof TextComponent.Literal literal) {
                return literal.text();
            }
            if (component instanceof TextComponent.Styled styled) {
                return extractString(styled.inner());
            }
            if (component instanceof TextComponent.Translatable translatable) {
                return translatable.keys().get(0);
            }
            return component.toString();
        }

        @Override
        public int lineHeight() {
            return 9;
        }

    };

    private final Toggle alphaOne = new Toggle("alpha_one", "Alpha One");
    private final Toggle alphaTwo = new Toggle("alpha_two", "Alpha Two");
    private final Toggle alphaThree = new Toggle("alpha_three", "Alpha Three");
    private final Toggle bravo = new Toggle("bravo", "Bravo Toggle");
    private final Host host = new Host();
    private final OptionsScreenUiState uiState = new OptionsScreenUiState();
    private final Context input = new Context();
    private final GuiScreen previous = new GuiScreen() {};
    private final List<GuiScreen> displayed = new ArrayList<>();
    private RsoConfig.TabHeaderCollapseMode collapseMode = RsoConfig.TabHeaderCollapseMode.ALL_EXPANDED;

    @BeforeEach
    void installFakes() {
        BaseWidget.setFontMetrics(FONT);
        BaseWidget.setKeyboardFocusVisible(false);
        MouseState.setLeftButtonSource(() -> false);
        RsoConfig.setTabHeaderCollapseMode(() -> this.collapseMode);
    }

    @AfterEach
    void resetFakes() {
        BaseWidget.setFontMetrics(null);
        BaseWidget.setKeyboardFocusVisible(false);
        MouseState.setLeftButtonSource(null);
        RsoConfig.setTabHeaderCollapseMode(() -> RsoConfig.TabHeaderCollapseMode.ALL_EXPANDED);
    }

    // ---- Layout -----------------------------------------------------------------------------

    @Test
    void theToolbarSitsUnderTheTabsRightToLeft() {
        RsoVideoOptionsScreen screen = open(480, 270);

        assertBounds(403, 239, 65, 20, screen.getCloseButton());
        assertBounds(334, 239, 65, 20, screen.getApplyButton());
        assertBounds(265, 239, 65, 20, screen.getUndoButton());
        assertBounds(12, 7, 456, 20, screen.getSearchTextField());
        assertBounds(12, 33, 456, 201, screen.getTabFrame());
    }

    @Test
    void wideWindowsUseTheirWholeWidth() {
        RsoVideoOptionsScreen screen = open(1000, 270);

        assertBounds(25, 33, 950, 201, screen.getTabFrame());
        assertBounds(25, 7, 950, 20, screen.getSearchTextField());
        assertEquals(910, screen.getCloseButton().getX());
    }

    // ---- Tabs -------------------------------------------------------------------------------

    @Test
    void actionTabsFollowTheirGroupsPagesAndNeverBecomeSelected() {
        RsoVideoOptionsScreen screen = open(480, 270);

        List<Tab<?>> tabs = screen.getTabFrame().getTabs();
        assertEquals(List.of("alpha:video", "alpha:shaders", "beta:extra"), tabs.stream().map(Tab::key).toList());
        assertEquals("alpha:video", screen.getSelectedTabKey());

        assertFalse(screen.getTabFrame().selectTab(tabs.get(1)));
        assertEquals(1, this.host.actionRuns);
        assertEquals("alpha:video", screen.getSelectedTabKey());
    }

    @Test
    void collapsedTabGroupsAreKeptAndSavedByTheHost() {
        this.collapseMode = RsoConfig.TabHeaderCollapseMode.MANUAL;
        RsoVideoOptionsScreen screen = open(480, 270);
        assertEquals(2, tabButtons(screen));
        TabHeaderWidget alpha = headers(screen).get(0);

        assertTrue(screen.mouseClicked(alpha.getX() + 5.0, alpha.getY() + 5.0, 0));
        screen.mouseReleased(alpha.getX() + 5.0, alpha.getY() + 5.0, 0);

        assertEquals(Set.of("alpha"), this.host.collapsed);
        assertEquals(1, this.host.saves);
        assertEquals(0, tabButtons(screen));
        assertEquals(0, tabButtons(open(480, 270)), "a new screen reads the collapsed groups back from the host");
    }

    @Test
    void applyingANewCollapseModeRebuildsTheRail() {
        RsoVideoOptionsScreen screen = open(480, 270);
        this.alphaOne.value = true;
        screen.render(new Recorder(), -1, -1, 0);
        TabFrame before = screen.getTabFrame();

        screen.mouseClicked(340.0, 245.0, 0);
        screen.mouseReleased(340.0, 245.0, 0);
        assertSame(before, screen.getTabFrame(), "an Apply that keeps the mode keeps the rail");

        this.alphaTwo.value = true;
        screen.render(new Recorder(), -1, -1, 0);
        this.host.onApply = () -> this.collapseMode = RsoConfig.TabHeaderCollapseMode.MANUAL;
        screen.mouseClicked(340.0, 245.0, 0);
        screen.mouseReleased(340.0, 245.0, 0);

        assertEquals(2, this.host.applies);
        assertNotSame(before, screen.getTabFrame());
    }

    // ---- Pending changes --------------------------------------------------------------------

    @Test
    void openingDiscardsChangesLeftInTheOptions() {
        this.alphaOne.value = true;

        open(480, 270);

        assertEquals(1, this.host.resets);
        assertFalse(this.alphaOne.value);
    }

    @Test
    void theToolbarFollowsPendingChanges() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.render(new Recorder(), -1, -1, 0);

        assertFalse(screen.getApplyButton().isEnabled());
        assertFalse(screen.getUndoButton().isVisible());
        assertTrue(screen.getCloseButton().isEnabled());
        assertTrue(screen.shouldCloseOnEsc());

        this.alphaOne.value = true;
        screen.render(new Recorder(), -1, -1, 0);

        assertTrue(screen.getApplyButton().isEnabled());
        assertTrue(screen.getUndoButton().isVisible());
        assertFalse(screen.getCloseButton().isEnabled());
        assertFalse(screen.shouldCloseOnEsc());
    }

    @Test
    void theApplyAndUndoButtonsReachTheHost() {
        RsoVideoOptionsScreen screen = open(480, 270);
        this.alphaOne.value = true;
        screen.render(new Recorder(), -1, -1, 0);

        assertTrue(screen.mouseClicked(300.0, 245.0, 0));
        screen.mouseReleased(300.0, 245.0, 0);
        assertEquals(2, this.host.resets, "undo");
        assertFalse(this.alphaOne.value);

        this.alphaOne.value = true;
        screen.render(new Recorder(), -1, -1, 0);
        screen.mouseClicked(340.0, 245.0, 0);
        screen.mouseReleased(340.0, 245.0, 0);
        assertEquals(1, this.host.applies);
        assertEquals(2, this.input.clicks, "both buttons click");
    }

    @Test
    void doneIsDisabledWhileChangesArePending() {
        RsoVideoOptionsScreen screen = open(480, 270);
        this.alphaOne.value = true;
        screen.render(new Recorder(), -1, -1, 0);

        screen.mouseClicked(410.0, 245.0, 0);

        assertEquals(List.of(), this.displayed);
    }

    @Test
    void enterAppliesWhenNothingFocusedTakesIt() {
        RsoVideoOptionsScreen screen = open(480, 270);

        assertFalse(screen.keyPressed(ENTER), "nothing to apply");

        this.alphaOne.value = true;
        assertTrue(screen.keyPressed(ENTER));
        assertEquals(1, this.host.applies);
    }

    @Test
    void escapeDoesNotCloseWithPendingChanges() {
        RsoVideoOptionsScreen screen = open(480, 270);
        this.alphaOne.value = true;
        screen.render(new Recorder(), -1, -1, 0);

        screen.keyPressed(ESCAPE);

        assertEquals(List.of(), this.displayed);
    }

    // ---- Keyboard ---------------------------------------------------------------------------

    @Test
    void ctrlFFocusesTheSearchAndEscapeClearsItBeforeClosing() {
        RsoVideoOptionsScreen screen = open(480, 270);

        assertTrue(screen.keyPressed(CTRL_F));
        assertTrue(screen.getSearchTextField().isFocused());
        type(screen, "zz");
        assertEquals("zz", screen.getSearchTextField().getText());
        assertTrue(this.uiState.searchActive());

        assertTrue(screen.keyPressed(ESCAPE));
        assertEquals("", screen.getSearchTextField().getText());
        assertTrue(screen.getSearchTextField().isFocused());
        assertEquals(List.of(), this.displayed);

        assertTrue(screen.keyPressed(ESCAPE));
        assertEquals(List.of(this.previous), this.displayed);
    }

    @Test
    void focusingTheSearchLeavesNoOptionRowLookingFocused() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.keyPressed(KeyInput.of(Keyboard.KEY_HOME));
        assertSame(this.alphaOne, focusedOption(screen));

        assertTrue(screen.keyPressed(CTRL_F));

        assertSame(screen.getSearchTextField(), screen.getFocusedLeaf());
        assertEquals(List.of(), focusedRows(screen.getTabFrame()));
    }

    @Test
    void enterInTheSearchJumpsToTheMatchingTab() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.keyPressed(CTRL_F);
        type(screen, "bravo");

        assertTrue(screen.keyPressed(ENTER));

        assertEquals("beta:extra", screen.getSelectedTabKey());
        assertTrue(this.uiState.optionUiState(this.bravo.id).isSelected());
        assertEquals(0, this.host.applies, "Enter in the search never applies");
    }

    @Test
    void homeAndEndFocusTheFirstAndLastOption() {
        RsoVideoOptionsScreen screen = open(480, 270);

        assertTrue(screen.keyPressed(KeyInput.of(Keyboard.KEY_HOME)));
        assertSame(this.alphaOne, focusedOption(screen));

        assertTrue(screen.keyPressed(KeyInput.of(Keyboard.KEY_END)));
        assertSame(this.alphaThree, focusedOption(screen));
    }

    @Test
    void arrowKeysMoveBetweenRowsAndRetraceTheirSteps() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.keyPressed(KeyInput.of(Keyboard.KEY_HOME));

        assertTrue(screen.keyPressed(KeyInput.of(Keyboard.KEY_DOWN)));
        assertSame(this.alphaTwo, focusedOption(screen));

        assertTrue(screen.keyPressed(KeyInput.of(Keyboard.KEY_UP)));
        assertSame(this.alphaOne, focusedOption(screen));
        assertTrue(BaseWidget.isKeyboardFocusVisible());
    }

    @Test
    void ctrlZUndoesOnlyTheFocusedOption() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.keyPressed(KeyInput.of(Keyboard.KEY_HOME));
        this.alphaOne.value = true;
        this.alphaTwo.value = true;

        assertTrue(screen.keyPressed(CTRL_Z));

        assertFalse(this.alphaOne.value);
        assertTrue(this.alphaTwo.value);
        assertFalse(screen.keyPressed(CTRL_Z), "nothing left to undo on this row");
    }

    @Test
    void theFocusedOptionIsRestoredWhenTheScreenIsRebuilt() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.keyPressed(KeyInput.of(Keyboard.KEY_END));

        screen.rebuildUI();

        assertSame(this.alphaThree, focusedOption(screen));
        assertEquals(this.alphaThree.id, this.uiState.focusedOptionIdsByTab().get("alpha:video"));
    }

    @Test
    void tabWalksFocusAndWrapsAround() {
        RsoVideoOptionsScreen screen = open(480, 270);
        assertNull(screen.getFocusedLeaf());

        screen.keyPressed(KeyInput.of(Keyboard.KEY_TAB));
        GuiEventListener first = screen.getFocusedLeaf();
        assertNotNull(first);

        List<GuiEventListener> seen = new ArrayList<>(List.of(first));
        for (int i = 0; i < 40; i++) {
            screen.keyPressed(KeyInput.of(Keyboard.KEY_TAB));
            assertNotNull(screen.getFocusedLeaf());
            seen.add(screen.getFocusedLeaf());
        }
        assertTrue(seen.lastIndexOf(first) > 0, "focus comes back around");
    }

    @Test
    void clickingWithTheMouseHidesKeyboardFocusOnTheNextBuild() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.keyPressed(KeyInput.of(Keyboard.KEY_HOME));
        screen.rebuildUI();
        assertTrue(BaseWidget.isKeyboardFocusVisible());

        screen.mouseClicked(1.0, 260.0, 0);
        screen.rebuildUI();

        assertFalse(BaseWidget.isKeyboardFocusVisible());
    }

    // ---- Closing ----------------------------------------------------------------------------

    @Test
    void closingForgetsTheSearchAndFocusAndReturnsToThePreviousScreen() {
        RsoVideoOptionsScreen screen = open(480, 270);
        screen.keyPressed(KeyInput.of(Keyboard.KEY_HOME));
        screen.keyPressed(CTRL_F);
        type(screen, "alpha");

        screen.onClose();

        assertEquals("", this.uiState.lastSearch().get());
        assertEquals(0, this.uiState.lastSearchIndex().get());
        assertFalse(this.uiState.searchActive());
        assertTrue(this.uiState.focusedOptionIdsByTab().isEmpty());
        assertEquals(List.of(this.previous), this.displayed);
    }

    @Test
    void theScreenDrawsItsToolbarAndTabs() {
        RsoVideoOptionsScreen screen = open(480, 270);
        var draw = new Recorder();

        screen.render(draw, -1, -1, 0);

        assertTrue(draw.strings.stream().anyMatch(s -> s.startsWith("sodium.options.buttons.apply")), draw.strings::toString);
        assertTrue(draw.strings.stream().anyMatch(s -> s.startsWith("Video")), draw.strings::toString);
        assertTrue(draw.strings.stream().anyMatch(s -> s.contains("Alpha One")), draw.strings::toString);
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private RsoVideoOptionsScreen open(int width, int height) {
        var screen = new RsoVideoOptionsScreen(this.previous, this.host, this.uiState, this.input, this.displayed::add);
        screen.width = width;
        screen.height = height;
        screen.initGui();
        return screen;
    }

    private static List<TabHeaderWidget> headers(RsoVideoOptionsScreen screen) {
        List<TabHeaderWidget> headers = new ArrayList<>();
        for (GuiEventListener child : screen.getTabFrame().children()) {
            if (child instanceof TabHeaderWidget header) {
                headers.add(header);
            }
        }
        return headers;
    }

    private static long tabButtons(RsoVideoOptionsScreen screen) {
        return screen.getTabFrame().children().stream().filter(child -> child.getClass().getSimpleName().equals("TabButtonWidget")).count();
    }

    private static void type(RsoVideoOptionsScreen screen, String text) {
        for (char character : text.toCharArray()) {
            KeyInput key = new KeyInput(0, character, false, false, false);
            if (!screen.keyPressed(key)) {
                screen.charTyped(character);
            }
        }
    }

    private static List<OptionRow> focusedRows(GuiEventListener listener) {
        List<OptionRow> rows = new ArrayList<>();
        if (listener instanceof OptionRow row && row.isFocused()) {
            rows.add(row);
        }
        if (listener instanceof ContainerEventHandler container) {
            container.children().forEach(child -> rows.addAll(focusedRows(child)));
        }
        return rows;
    }

    private static Option<?> focusedOption(RsoVideoOptionsScreen screen) {
        GuiEventListener leaf = screen.getFocusedLeaf();
        assertInstanceOf(OptionRow.class, leaf, () -> "focused: " + leaf);
        return ((OptionRow) leaf).getOption();
    }

    private static void assertBounds(int x, int y, int width, int height, BaseWidget widget) {
        assertEquals(List.of(x, y, width, height), List.of(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
    }

    private static String hex(int color) {
        return String.format("%08X", color);
    }

    private final class Host implements OptionsHost {

        int applies;
        int resets;
        int actionRuns;
        int saves;
        Runnable onApply = () -> {
        };
        final Set<String> collapsed = new HashSet<>();

        private final List<ModOptions> mods;
        private final List<ActionTab> actionTabs;

        Host() {
            OptionPage video = page("alpha", "video", RsoScreenPortTest.this.alphaOne, RsoScreenPortTest.this.alphaTwo, RsoScreenPortTest.this.alphaThree);
            OptionPage extra = page("beta", "extra", RsoScreenPortTest.this.bravo);
            this.mods = List.of(mod("alpha", video), mod("beta", extra));
            this.actionTabs = List.of(new ActionTab("alpha", OptionIdentifier.create("alpha", "shaders"), TextComponent.literal("Shaders"), () -> {
                this.actionRuns++;
                return false;
            }));
        }

        private List<Toggle> toggles() {
            return List.of(RsoScreenPortTest.this.alphaOne, RsoScreenPortTest.this.alphaTwo, RsoScreenPortTest.this.alphaThree, RsoScreenPortTest.this.bravo);
        }

        @Override
        public List<ModOptions> modOptions() {
            return this.mods;
        }

        @Override
        public List<ActionTab> actionTabs() {
            return this.actionTabs;
        }

        @Override
        public boolean anyOptionChanged() {
            return this.toggles().stream().anyMatch(Toggle::hasChanged);
        }

        @Override
        public void applyAllOptions() {
            this.applies++;
            this.toggles().forEach(Toggle::applyChanges);
            this.onApply.run();
        }

        @Override
        public void resetAllOptions() {
            this.resets++;
            this.toggles().forEach(Toggle::reset);
        }

        @Override
        public Set<String> collapsedTabGroups() {
            return this.collapsed;
        }

        @Override
        public void saveCollapsedTabGroups() {
            this.saves++;
        }

        private static OptionPage page(String mod, String path, Option<?>... options) {
            var builder = new OptionGroup.Builder();
            for (Option<?> option : options) {
                builder.add(option);
            }
            return new OptionPage(OptionIdentifier.create(mod, path), TextComponent.literal(path.substring(0, 1).toUpperCase() + path.substring(1)), List.of(builder.build()));
        }

        private static ModOptions mod(String id, OptionPage page) {
            return new ModOptions(id, TextComponent.literal(id.toUpperCase()), "1.0", ModOptionsAssembler.DEFAULT_THEME, null, false, List.of(page));
        }

    }

    private static final class Toggle implements Option<Boolean> {

        final OptionIdentifier<Boolean> id;
        private final TextComponent name;
        private final Control<Boolean> control;
        boolean value;
        boolean stored;

        Toggle(String id, String name) {
            this.id = OptionIdentifier.create("test", "screen/" + id, Boolean.class);
            this.name = TextComponent.literal(name);
            this.control = new TickBoxControl(this);
        }

        @Override
        public OptionIdentifier<Boolean> getId() {
            return this.id;
        }

        @Override
        public TextComponent getName() {
            return this.name;
        }

        @Override
        public TextComponent getTooltip() {
            return TextComponent.literal("");
        }

        @Override
        public OptionImpact getImpact() {
            return null;
        }

        @Override
        public Control<Boolean> getControl() {
            return this.control;
        }

        @Override
        public Boolean getValue() {
            return this.value;
        }

        @Override
        public void setValue(Boolean value) {
            this.value = value;
        }

        @Override
        public void reset() {
            this.value = this.stored;
        }

        @Override
        public OptionStorage<?> getStorage() {
            return null;
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public boolean hasChanged() {
            return this.value != this.stored;
        }

        @Override
        public void applyChanges() {
            this.stored = this.value;
        }

        @Override
        public Collection<OptionFlag> getFlags() {
            return List.of();
        }

    }

    private static final class Context implements InteractionContext {

        int clicks;

        @Override
        public void playClickSound() {
            this.clicks++;
        }

        @Override
        public boolean isSpecialKeyDown(SpecialKey key) {
            return false;
        }

        @Override
        public String getClipboard() {
            return "";
        }

        @Override
        public void setClipboard(String text) {}

    }

    private static final class Recorder implements DrawContext, TintedBlit.Target {

        final List<String> strings = new ArrayList<>();

        @Override
        public void fill(int x1, int y1, int x2, int y2, int color) {}

        @Override
        public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
            this.strings.add(FONT.extractString(str) + "@" + x + "," + y + " #" + hex(color));
            return x + FONT.getStringWidth(str);
        }

        @Override
        public void blitTinted(String icon, int x, int y, int width, int height, int argb) {}

        @Override
        public void blitWholeImage(String icon, int x, int y, int width, int height) {}

        @Override
        public void pushMatrix() {}

        @Override
        public void translate(double x, double y, double z) {}

        @Override
        public void popMatrix() {}

        @Override
        public void enableScissor(int x1, int y1, int x2, int y2) {}

        @Override
        public void disableScissor() {}

        @Override
        public int getStringWidth(TextComponent component) {
            return FONT.getStringWidth(component);
        }

        @Override
        public String substrByWidth(String str, int maxWidth, boolean reverse) {
            return FONT.substrByWidth(str, maxWidth, reverse);
        }

        @Override
        public List<TextComponent> split(TextComponent component, int maxWidth) {
            return FONT.split(component, maxWidth);
        }

        @Override
        public String extractString(TextComponent component) {
            return FONT.extractString(component);
        }

        @Override
        public int lineHeight() {
            return FONT.lineHeight();
        }

    }

}
