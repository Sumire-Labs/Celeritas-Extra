/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.List;
import java.util.Set;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.gui.framework.TextFormattingStyle;
import org.embeddedt.embeddium.impl.util.Dim2i;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.input.Keyboard;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.ControlElement;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.input.MouseState;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.CyclingSpec;
import com.sumirelabs.celeritasextra.client.gui.model.SliderSpec;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenDirection;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.Context;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.DefaultedOption;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.FakeOption;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.Recorder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.RecordingControl;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.Store;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

import static com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.FONT;
import static org.junit.jupiter.api.Assertions.*;

class RsoOptionRowPortTest {

    private static final FocusNavigationEvent TAB = new FocusNavigationEvent.TabNavigation(true);
    private static final FocusNavigationEvent SHIFT_TAB = new FocusNavigationEvent.TabNavigation(false);
    private static final GuiTheme THEME = new GuiTheme(0xFF00FF00, 0xFF00AA00, 0xFF005500, 0xE0000000, 0x90000000, 0x40000000);
    private static final LayoutBounds ROW = new LayoutBounds(0, 0, 200, 20);
    private static final String RESET_ICON = "celeritasextra:textures/gui/reset_to_default.png";
    private static final String UNDO_ICON = "celeritasextra:textures/gui/undo_to_unmodified.png";

    private final Context input = new Context();
    private final Store store = new Store();
    private boolean leftButtonDown;
    private boolean resetButtons = true;
    private boolean undoButtons = true;

    @BeforeEach
    void installFakes() {
        BaseWidget.setFontMetrics(FONT);
        BaseWidget.setKeyboardFocusVisible(false);
        MouseState.setLeftButtonSource(() -> this.leftButtonDown);
        RsoConfig.setActionButtonOverlays(() -> this.resetButtons, () -> this.undoButtons);
    }

    @AfterEach
    void resetFakes() {
        BaseWidget.setFontMetrics(null);
        BaseWidget.setKeyboardFocusVisible(false);
        MouseState.setLeftButtonSource(null);
        RsoConfig.setActionButtonOverlays(() -> true, () -> true);
    }

    // ---- Boolean rows -----------------------------------------------------------------------

    @Test
    void booleanRowTogglesFromClicksAndTheKeyboard() {
        var option = new FakeOption<>("Fancy", false);
        var row = new BooleanOptionRow(ROW, THEME, store, option);

        assertTrue(row.mouseClicked(input, 10, 10, 0));
        assertEquals(true, option.getValue());
        assertEquals(1, input.clicks);

        assertFalse(row.keyPressed(input, key(Keyboard.KEY_RETURN)), "an unfocused row ignores Enter");
        row.setFocused(true);
        assertTrue(row.keyPressed(input, key(Keyboard.KEY_SPACE)));
        assertEquals(false, option.getValue());
        assertFalse(row.mouseClicked(input, 10, 10, 1), "only the left button toggles");
        assertEquals(2, input.clicks);
    }

    @Test
    void labelAndCheckboxShowTheOptionState() {
        var option = new FakeOption<>("Fancy", true);
        var row = new BooleanOptionRow(ROW, THEME, store, option);

        var draw = render(row, 500, 500);
        assertEquals("§fFancy@6,6 shadow", draw.strings.getFirst());
        assertEquals(5, draw.fillsWithColor(THEME.theme), "checked: inner square plus four border edges");

        option.setValue(false);
        draw = render(row, 500, 500);
        assertEquals("§oFancy@6,6 shadow", draw.strings.getFirst(), "changed options are italic");
        assertEquals(4, draw.fillsWithColor(0xFFFFFFFF), "unchecked: a white outline only");

        option.available = false;
        draw = render(row, 500, 500);
        assertEquals("§7§mFancy@6,6 shadow", draw.strings.getFirst());
        assertEquals(8, draw.fillsWithColor(0xFFAAAAAA), "disabled: corner marks only");
        assertFalse(row.mouseClicked(input, 10, 10, 0));
        assertNull(row.nextFocusPath(TAB), "unavailable rows are skipped");
    }

    @Test
    void searchHighlightsMarkTheRow() {
        var option = new FakeOption<>("Fancy", true);
        option.id = OptionIdentifier.create("celeritasextra-test", "fancy");
        var row = new BooleanOptionRow(ROW, THEME, store, option);

        store.optionUiState(option.id).setHighlighted(true);
        var draw = render(row, 500, 500);
        assertEquals(1, draw.fillsWithColor(0x66FFFFFF), "a highlighted match gets the side marker");
        assertEquals(0, draw.fillsWithColor(GuiThemes.OPTION_FOCUS_BORDER));

        store.optionUiState(option.id).setSelected(true);
        draw = render(row, 500, 500);
        assertEquals(0, draw.fillsWithColor(0x66FFFFFF));
        assertEquals(1, draw.fillsWithColor(0xE0000000), "the selected match uses the hover background");
        assertEquals(4, draw.fillsWithColor(GuiThemes.OPTION_FOCUS_BORDER));
    }

    @Test
    void keyboardFocusBorderFollowsTheRow() {
        var row = new BooleanOptionRow(ROW, THEME, store, new FakeOption<>("Fancy", true));
        row.setFocused(true);
        assertEquals(0, render(row, 500, 500).fillsWithColor(GuiThemes.OPTION_FOCUS_BORDER));

        BaseWidget.setKeyboardFocusVisible(true);
        assertEquals(4, render(row, 500, 500).fillsWithColor(GuiThemes.OPTION_FOCUS_BORDER));
    }

    // ---- Reset and undo buttons ---------------------------------------------------------------

    @Test
    void resetAndUndoButtonsAppearOnlyWhenTheyCanAct() {
        var option = new DefaultedOption<>("Fancy", false, true);
        var row = new BooleanOptionRow(ROW, THEME, store, option);

        assertEquals(List.of(RESET_ICON + "@185,5 #FFFFFFFF"), render(row, 500, 500).blits, "away from the default: reset only");

        assertTrue(row.mouseClicked(input, 190, 10, 0));
        assertEquals(true, option.getValue());
        assertEquals(1, input.clicks);
        assertNull(row.getFocused(), "acting clears the button focus");
        assertEquals(List.of(UNDO_ICON + "@185,5 #FFFFFFFF"), render(row, 500, 500).blits, "changed but at the default: undo only");

        assertTrue(row.mouseClicked(input, 190, 10, 0));
        assertEquals(false, option.getValue(), "undo restores the stored value");
        assertEquals(List.of(RESET_ICON + "@185,5 #FFFFFFFF"), render(row, 500, 500).blits);
    }

    @Test
    void bothButtonsSitRightOfTheControlWithResetFirst() {
        var option = new DefaultedOption<>("Quality", "low", "mid");
        option.setValue("high");
        var row = cyclingRow(option);

        var draw = render(row, 500, 500);
        assertEquals(List.of(RESET_ICON + "@165,5 #FFFFFFFF", UNDO_ICON + "@185,5 #FFFFFFFF"), draw.blits);
        assertTrue(draw.strings.contains("High@130,6 shadow"), "the value moves left of both buttons: " + draw.strings);

        assertTrue(row.mouseClicked(input, 170, 10, 0));
        assertEquals("mid", option.getValue());
    }

    @Test
    void hiddenButtonsLeaveTheirSpaceToTheControl() {
        var option = new DefaultedOption<>("Quality", "low", "mid");
        option.setValue("high");
        var row = cyclingRow(option);

        this.resetButtons = false;
        var draw = render(row, 500, 500);
        assertEquals(List.of(UNDO_ICON + "@185,5 #FFFFFFFF"), draw.blits, "the same row follows the setting: undo only");
        assertTrue(draw.strings.contains("High@150,6 shadow"), draw.strings.toString());

        this.resetButtons = true;
        this.undoButtons = false;
        assertEquals(List.of(RESET_ICON + "@185,5 #FFFFFFFF"), render(row, 500, 500).blits, "reset only");

        this.resetButtons = false;
        draw = render(row, 500, 500);
        assertEquals(List.of(), draw.blits);
        assertTrue(draw.strings.contains("High@170,6 shadow"), draw.strings.toString());
        assertTrue(row.children().isEmpty(), "hidden buttons take no focus");

        assertTrue(row.mouseClicked(input, 190, 10, 0));
        assertEquals("low", option.getValue(), "a click where the buttons were cycles the value");
    }

    @Test
    void focusWalksFromTheRowIntoItsButtonsAndBack() {
        var option = new DefaultedOption<>("Quality", "low", "mid");
        option.setValue("high");
        var row = cyclingRow(option);

        assertSame(row, focusNext(row, TAB));
        GuiElementNames names = new GuiElementNames(row);
        assertEquals("reset", names.of(focusNext(row, TAB)));
        assertEquals("undo", names.of(focusNext(row, TAB)));
        assertNull(row.nextFocusPath(TAB), "Tab past the last button leaves the row");
        assertEquals("reset", names.of(focusNext(row, SHIFT_TAB)));
        assertSame(row, focusNext(row, SHIFT_TAB));

        assertEquals("reset", names.of(focusNext(row, arrow(ScreenDirection.RIGHT))));
        assertSame(row, focusNext(row, arrow(ScreenDirection.LEFT)));
        assertNull(row.nextFocusPath(arrow(ScreenDirection.DOWN)), "vertical arrows belong to the page");
    }

    @Test
    void focusedButtonsActOnEnterAndUndoShortcut() {
        var option = new DefaultedOption<>("Quality", "low", "mid");
        option.setValue("high");
        var row = cyclingRow(option);
        focusNext(row, TAB);
        focusNext(row, TAB);
        var names = new GuiElementNames(row);
        assertEquals("undo", names.of(focusNext(row, TAB)));

        assertTrue(row.undoFocusedActionButton(input));
        assertEquals("low", option.getValue());
        assertFalse(row.undoFocusedActionButton(input), "nothing left to undo");

        option.setValue("high");
        focusNext(row, TAB);
        assertEquals("reset", names.of(focusNext(row, TAB)));
        assertTrue(row.keyPressed(input, key(Keyboard.KEY_RETURN)));
        assertEquals("mid", option.getValue());
        assertFalse(row.isFocused(), "the used button gives focus back to the page");
    }

    // ---- Cycling rows ------------------------------------------------------------------------

    @Test
    void cyclingRowStepsForwardAndBackward() {
        var option = new FakeOption<>("Quality", "low");
        var row = cyclingRow(option);

        assertTrue(row.mouseClicked(input, 10, 10, 0));
        assertEquals("mid", option.getValue());
        input.shift = true;
        assertTrue(row.mouseClicked(input, 10, 10, 0));
        assertEquals("low", option.getValue(), "Shift-click goes backwards");
        input.shift = false;
        assertTrue(row.mouseClicked(input, 10, 10, 1));
        assertEquals("high", option.getValue(), "right click goes backwards and wraps");

        row.setFocused(true);
        assertTrue(row.keyPressed(input, new KeyInput(Keyboard.KEY_RETURN, '\0', true, false, false)));
        assertEquals("mid", option.getValue());
        assertEquals(4, input.clicks);
    }

    @Test
    void cyclingRowShowsTheValueNameAndGreysItWhenUnavailable() {
        var option = new FakeOption<>("Quality", "mid");
        var row = cyclingRow(option);

        var draw = render(row, 500, 500);
        assertTrue(draw.strings.contains("Mid@176,6 shadow"), draw.strings.toString());

        option.available = false;
        draw = render(row, 500, 500);
        var value = draw.components.get(1);
        assertInstanceOf(TextComponent.Styled.class, value);
        assertEquals(Set.of(TextFormattingStyle.GRAY, TextFormattingStyle.ITALIC), ((TextComponent.Styled) value).styles());
        assertFalse(row.mouseClicked(input, 10, 10, 0));
        assertEquals("mid", option.getValue());
    }

    @Test
    void singleValueCyclingRowDoesNotChange() {
        var option = new FakeOption<>("Mode", "only");
        var row = new EnumOptionRow<>(ROW, THEME, store, option, new CyclingSpec<>(List.of("only"), List.of(TextComponent.literal("Only"))));

        assertTrue(row.mouseClicked(input, 10, 10, 0));
        assertEquals("only", option.getValue());
        assertEquals(0, input.clicks, "no sound without a change");
    }

    // ---- Slider rows -------------------------------------------------------------------------

    @Test
    void sliderFollowsTheMouseWithoutLayoutJumps() {
        var option = new FakeOption<>("Distance", 20);
        var row = sliderRow(option);

        assertTrue(row.mouseClicked(input, 149, 10, 0), "middle of a 90px slider starting at x=104");
        assertEquals(50, option.getValue());
        assertEquals(0, input.clicks);

        assertTrue(row.mouseDragged(input, 174, 10, 0, 0, 0), "the undo button reserved space when the drag began");
        assertEquals(100, option.getValue());
        assertTrue(row.mouseDragged(input, 102, 10, 0, 0, 0));
        assertEquals(20, option.getValue(), "back at the stored value");
        assertTrue(row.mouseDragged(input, 174, 10, 0, 0, 0), "the held layout keeps the slider in place");
        assertEquals(100, option.getValue());

        assertTrue(row.mouseReleased(input, 174, 10, 0));
        assertEquals(1, input.clicks, "the release plays the click");
        assertFalse(row.mouseDragged(input, 120, 10, 0, 0, 0));
        assertFalse(row.mouseReleased(input, 120, 10, 0));
    }

    @Test
    void sliderSnapsToItsStepAndClampsToTheRange() {
        var option = new FakeOption<>("Distance", 20);
        var row = sliderRow(option);

        assertTrue(row.mouseClicked(input, 104 + 13, 10, 0), "13px is 14.4, nearest step 15");
        assertEquals(15, option.getValue());
        assertTrue(row.mouseDragged(input, 0, 10, 0, 0, 0));
        assertEquals(0, option.getValue());
        assertTrue(row.mouseDragged(input, 999, 10, 0, 0, 0));
        assertEquals(100, option.getValue());
    }

    @Test
    void renderingWithTheButtonUpEndsAStrayDrag() {
        var option = new FakeOption<>("Distance", 20);
        var row = sliderRow(option);

        assertTrue(row.mouseClicked(input, 149, 10, 0));
        this.leftButtonDown = false;
        render(row, 149, 10);
        assertFalse(row.mouseDragged(input, 174, 10, 0, 0, 0));
    }

    @Test
    void sliderKeyboardNeedsEditMode() {
        var option = new FakeOption<>("Distance", 20);
        var row = sliderRow(option);
        row.setFocused(true);

        assertFalse(row.keyPressed(input, key(Keyboard.KEY_LEFT)));
        assertTrue(row.keyPressed(input, key(Keyboard.KEY_RETURN)));
        assertTrue(row.keyPressed(input, key(Keyboard.KEY_LEFT)));
        assertEquals(15, option.getValue());
        assertTrue(row.keyPressed(input, key(Keyboard.KEY_RIGHT)));
        assertTrue(row.keyPressed(input, key(Keyboard.KEY_RIGHT)));
        assertEquals(25, option.getValue());

        assertTrue(row.handleBackNavigation(), "Escape leaves edit mode first");
        assertFalse(row.handleBackNavigation());
        assertFalse(row.keyPressed(input, key(Keyboard.KEY_RIGHT)));

        assertTrue(row.keyPressed(input, key(Keyboard.KEY_RETURN)));
        row.setFocused(false);
        row.setFocused(true);
        assertFalse(row.keyPressed(input, key(Keyboard.KEY_RIGHT)), "losing focus leaves edit mode");

        option.setValue(100);
        assertTrue(row.keyPressed(input, key(Keyboard.KEY_RETURN)));
        assertFalse(row.keyPressed(input, key(Keyboard.KEY_RIGHT)), "already at the maximum");
    }

    @Test
    void shiftScrollAdjustsTheSliderUnderTheCursor() {
        var option = new FakeOption<>("Distance", 20);
        var row = sliderRow(option);

        assertFalse(row.mouseScrolled(input, 150, 10, 0, 1), "plain scrolling belongs to the page");
        input.shift = true;
        assertTrue(row.mouseScrolled(input, 150, 10, 0, 1));
        assertEquals(25, option.getValue());
        assertTrue(row.mouseScrolled(input, 150, 10, 0, -1));
        assertEquals(20, option.getValue());
        assertFalse(row.mouseScrolled(input, 20, 10, 0, 1), "not over the slider");
    }

    @Test
    void sliderShowsTheTrackOnlyWhenHoveredOrFocused() {
        var row = sliderRow(new FakeOption<>("Distance", 20));

        var draw = render(row, 500, 500);
        assertTrue(draw.strings.contains("20%@176,6 shadow"), draw.strings.toString());
        assertEquals(0, draw.fillsWithColor(THEME.themeLighter));

        draw = render(row, 150, 10);
        assertTrue(draw.strings.contains("20%@80,6 shadow"), "the value moves left of the track: " + draw.strings);
        assertEquals(1, draw.fillsWithColor(THEME.themeLighter));
    }

    // ---- Factory and fallback ----------------------------------------------------------------

    @Test
    void factoryPicksRowsByControl() {
        var factory = new OptionRowFactory(THEME, store);

        var tickBox = new FakeOption<>("Fancy", true);
        tickBox.control = new TickBoxControl(tickBox);
        assertInstanceOf(BooleanOptionRow.class, factory.create(tickBox, ROW));

        var custom = new FakeOption<>("Custom", 3);
        custom.control = new RecordingControl(custom);
        assertInstanceOf(CeleritasControlElementOptionRow.class, factory.create(custom, ROW));

        var broken = new FakeOption<>("Broken", 3);
        broken.control = new RecordingControl(broken) {
            @Override
            public ControlElement<Integer> createElement(Dim2i dim) {
                throw new IllegalStateException("broken control");
            }
        };
        assertInstanceOf(UnsupportedOptionRow.class, factory.create(broken, ROW));
        assertInstanceOf(UnsupportedOptionRow.class, factory.create(new FakeOption<>("No control", 3), ROW));
    }

    @Test
    void stockSliderAndCyclingControlsFallBackWithoutTheirAccessors() {
        var slider = new FakeOption<>("Distance", 20);
        assertNull(CeleritasOptions.slider(new SliderControl(slider, 0, 100, 5, value -> TextComponent.literal(value + "%"))));

        var cycling = new FakeOption<>("Quality", "low");
        assertNull(CeleritasOptions.cycling(new CyclingControl<>(cycling, new String[] {"low", "mid"},
            new TextComponent[] {TextComponent.literal("Low"), TextComponent.literal("Mid")})));
        assertNull(CeleritasOptions.slider(null));
    }

    @Test
    void factoryRecordsRowBoundsForOptionsWithIds() {
        var factory = new OptionRowFactory(THEME, store);
        var option = new FakeOption<>("Fancy", true);
        option.control = new TickBoxControl(option);
        option.id = OptionIdentifier.create("celeritasextra-test", "bounds");

        factory.create(option, ROW);
        assertEquals(ROW, store.optionLayoutState(option.id).bounds());

        var anonymous = new FakeOption<>("Anonymous", true);
        anonymous.control = new TickBoxControl(anonymous);
        factory.create(anonymous, ROW);
        assertEquals(1, store.layoutStates.size(), "options without an id are not tracked");
    }

    @Test
    void fallbackRowDelegatesToTheCeleritasElement() {
        var option = new FakeOption<>("Custom", 3);
        var control = new RecordingControl(option);
        option.control = control;
        var row = new CeleritasControlElementOptionRow(ROW, option);

        assertTrue(row.mouseClicked(input, 10, 10, 0));
        assertEquals(1, control.last.clicks);
        assertFalse(row.mouseClicked(input, 300, 10, 0));

        row.setDim(new LayoutBounds(5, 40, 150, 20));
        assertEquals(5, control.last.getDimensions().x(), "relayout rebuilds the element at the new bounds");
        assertEquals(40, control.last.getDimensions().y());

        BaseWidget.setKeyboardFocusVisible(true);
        row.setFocused(true);
        var draw = render(row, 500, 500);
        assertEquals(1, control.last.renders);
        assertEquals(4, draw.fillsWithColor(GuiThemes.OPTION_FOCUS_BORDER));

        assertNull(row.nextFocusPath(TAB), "already focused");
        row.setFocused(false);
        assertNotNull(row.nextFocusPath(TAB));
        option.available = false;
        assertNull(row.nextFocusPath(TAB));
    }

    // ---- Celeritas adapters ------------------------------------------------------------------

    @Test
    void optionIdsSkipMissingAndEmptyIds() {
        var option = new FakeOption<>("Fancy", true);
        assertNull(CeleritasOptions.id(option));
        option.id = OptionIdentifier.EMPTY;
        assertNull(CeleritasOptions.id(option));
        option.id = OptionIdentifier.create("celeritasextra-test", "id");
        assertSame(option.id, CeleritasOptions.id(option));
    }

    @Test
    void specsValidateTheirInput() {
        var spec = new CyclingSpec<>(List.of("a", "b"), List.of(TextComponent.literal("A"), TextComponent.literal("B")));
        assertEquals(1, spec.indexOf("b"));
        assertEquals(-1, spec.indexOf("z"));
        assertEquals("z", FONT.extractString(spec.nameOf("z")));
        assertThrows(IllegalArgumentException.class, () -> new CyclingSpec<>(List.of("a"), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new SliderSpec(0, 10, 0, value -> TextComponent.literal("")));
        assertThrows(IllegalArgumentException.class, () -> new SliderSpec(10, 0, 1, value -> TextComponent.literal("")));
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private EnumOptionRow<String> cyclingRow(Option<String> option) {
        var spec = new CyclingSpec<>(List.of("low", "mid", "high"),
            List.of(TextComponent.literal("Low"), TextComponent.literal("Mid"), TextComponent.literal("High")));
        return new EnumOptionRow<>(ROW, THEME, store, option, spec);
    }

    private IntegerSliderOptionRow sliderRow(Option<Integer> option) {
        this.leftButtonDown = true;
        return new IntegerSliderOptionRow(ROW, THEME, store, option, new SliderSpec(0, 100, 5, value -> TextComponent.literal(value + "%")));
    }

    private static Recorder render(OptionRow row, int mouseX, int mouseY) {
        var draw = new Recorder();
        row.render(draw, mouseX, mouseY, 0);
        return draw;
    }

    private static KeyInput key(int key) {
        return KeyInput.of(key);
    }

    private static FocusNavigationEvent arrow(ScreenDirection direction) {
        return new FocusNavigationEvent.ArrowNavigation(direction);
    }

    /** Moves focus as the screen will: unfocus the old path, focus the new one. */
    private static Object focusNext(OptionRow row, FocusNavigationEvent event) {
        ComponentPath next = row.nextFocusPath(event);
        assertNotNull(next, "expected somewhere for focus to go");
        ComponentPath current = row.getCurrentFocusPath();
        if (current != null) {
            current.applyFocus(false);
        }
        next.applyFocus(true);
        return next.leafComponent();
    }

    /** Names a row's action buttons by position, since the button class is package-private to the action package. */
    private record GuiElementNames(AbstractOptionRow row) {

        String of(Object element) {
            if (element == this.row) {
                return "row";
            }
            var buttons = this.row.children();
            if (buttons.size() == 2) {
                return element == buttons.get(0) ? "reset" : element == buttons.get(1) ? "undo" : "?";
            }
            return "?";
        }

    }

}
