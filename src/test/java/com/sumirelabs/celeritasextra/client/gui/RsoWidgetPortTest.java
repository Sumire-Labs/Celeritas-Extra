/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.input.Keyboard;
import org.taumc.celeritas.api.options.OptionIdentifier;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionsScreenUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.FlatButtonWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.LabelWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.ScrollBarWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.TextFieldWidget;

import static org.junit.jupiter.api.Assertions.*;

class RsoWidgetPortTest {

    private static final FocusNavigationEvent TAB = new FocusNavigationEvent.TabNavigation(true);

    /** Six pixels per character, nine-pixel lines: enough to reason about widths without Minecraft's font. */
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
            return component instanceof TextComponent.Literal literal ? literal.text() : component.toString();
        }

        @Override
        public int lineHeight() {
            return 9;
        }

    };

    private final AtomicInteger clicks = new AtomicInteger();
    private final TestInteractionContext input = new TestInteractionContext() {

        @Override
        public void playClickSound() {
            clicks.incrementAndGet();
        }

    };

    @BeforeEach
    void installFont() {
        BaseWidget.setFontMetrics(FONT);
        BaseWidget.setKeyboardFocusVisible(false);
    }

    @AfterEach
    void resetStatics() {
        BaseWidget.setFontMetrics(null);
        BaseWidget.setKeyboardFocusVisible(false);
    }

    private static KeyInput key(int key) {
        return KeyInput.of(key);
    }

    private static KeyInput ctrl(int key) {
        return new KeyInput(key, '\0', false, true, false);
    }

    @Test
    void textFieldOnlyTakesInputWhileFocused() {
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 200, 20), TextComponent.literal("Search"));
        assertFalse(field.charTyped(input, 'a'));
        assertFalse(field.capturesInput());

        assertTrue(field.mouseClicked(input, 10, 10, 0));
        assertTrue(field.capturesInput());
        assertTrue(field.charTyped(input, 'a'));
        assertEquals("a", field.getText());

        assertFalse(field.mouseClicked(input, 300, 10, 0));
        assertFalse(field.isFocused());
        assertFalse(field.charTyped(input, 'b'));
        assertEquals("a", field.getText());
    }

    @Test
    void textFieldFiltersCharactersLikeMinecraftChat() {
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 200, 20), null);
        field.setFocused(true);
        assertFalse(field.charTyped(input, '§'));
        assertFalse(field.charTyped(input, '\u0001'));
        field.write("a§b\u0007c\u007F");
        assertEquals("abc", field.getText());
    }

    @Test
    void textFieldEditsWithUpstreamShortcuts() {
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 200, 20), null);
        field.setFocused(true);
        for (char c : "hello world".toCharArray()) {
            field.charTyped(input, c);
        }

        assertTrue(field.keyPressed(input, ctrl(Keyboard.KEY_BACK)));
        assertEquals("hello ", field.getText());

        assertTrue(field.keyPressed(input, ctrl(Keyboard.KEY_A)));
        assertEquals("hello ", field.getSelectedText());
        assertTrue(field.keyPressed(input, ctrl(Keyboard.KEY_C)));
        assertEquals("hello ", input.getClipboard());

        assertTrue(field.keyPressed(input, ctrl(Keyboard.KEY_X)));
        assertEquals("", field.getText());
        assertTrue(field.keyPressed(input, ctrl(Keyboard.KEY_V)));
        assertTrue(field.keyPressed(input, ctrl(Keyboard.KEY_V)));
        assertEquals("hello hello ", field.getText());

        assertTrue(field.keyPressed(input, key(Keyboard.KEY_HOME)));
        assertEquals(0, field.getCursor());
        assertTrue(field.keyPressed(input, key(Keyboard.KEY_DELETE)));
        assertEquals("ello hello ", field.getText());
        assertTrue(field.keyPressed(input, key(Keyboard.KEY_END)));
        assertEquals(field.getText().length(), field.getCursor());
    }

    @Test
    void textFieldShiftArrowsExtendTheSelection() {
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 200, 20), null);
        field.setFocused(true);
        field.write("abcd");
        field.keyPressed(input, new KeyInput(Keyboard.KEY_LEFT, '\0', true, false, false));
        field.keyPressed(input, new KeyInput(Keyboard.KEY_LEFT, '\0', true, false, false));
        assertEquals("cd", field.getSelectedText());
        field.charTyped(input, 'X');
        assertEquals("abX", field.getText());
    }

    @Test
    void textFieldMovesOverSurrogatePairsAsOneCharacter() {
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 200, 20), null);
        field.setFocused(true);
        field.write("a😀b");
        field.setCursorToStart();
        field.keyPressed(input, key(Keyboard.KEY_RIGHT));
        assertEquals(1, field.getCursor());
        field.keyPressed(input, key(Keyboard.KEY_RIGHT));
        assertEquals(3, field.getCursor());
        field.keyPressed(input, key(Keyboard.KEY_BACK));
        assertEquals("ab", field.getText());
    }

    @Test
    void textFieldScrollsSoTheCursorStaysVisible() {
        // 60 px wide: 48 px inner width, eight characters of the fake font.
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 60, 20), null);
        field.setFocused(true);
        field.write("abcdefghijklmnopqrst");
        // Clicking the left edge of the text places the cursor on the first visible character.
        field.mouseClicked(input, 6, 10, 0);
        assertEquals(12, field.getCursor());
        field.setCursorToStart();
        field.mouseClicked(input, 6, 10, 0);
        assertEquals(0, field.getCursor());
    }

    @Test
    void textFieldCapsTextAtMaxLength() {
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 200, 20), null);
        field.setFocused(true);
        field.write("x".repeat(150));
        assertEquals(100, field.getText().length());
        assertTrue(field.charTyped(input, 'y'));
        assertEquals(100, field.getText().length());
    }

    @Test
    void textFieldReportsSubmitAndChanges() {
        var submitted = new AtomicInteger();
        var changes = new ArrayList<String>();
        var field = new TextFieldWidget(new LayoutBounds(0, 0, 200, 20), null) {

            @Override
            protected void onTextChanged(String text) {
                changes.add(text);
            }

            @Override
            protected boolean onSubmit(org.embeddedt.embeddium.impl.gui.framework.InteractionContext context, KeyInput input) {
                submitted.incrementAndGet();
                return true;
            }

        };
        field.setFocused(true);
        field.charTyped(input, 'a');
        field.clearText();
        assertTrue(field.keyPressed(input, key(Keyboard.KEY_NUMPADENTER)));
        assertEquals(1, submitted.get());
        assertEquals(List.of("a", ""), changes);
    }

    @Test
    void flatButtonPressesOnLeftClickAndSelectionKeysWhenFocused() {
        var pressed = new AtomicInteger();
        var button = new FlatButtonWidget(new LayoutBounds(0, 0, 80, 20), TextComponent.literal("Done"), pressed::incrementAndGet, true, false);

        assertFalse(button.mouseClicked(input, 10, 10, 1));
        assertTrue(button.mouseClicked(input, 10, 10, 0));
        assertEquals(1, pressed.get());
        assertEquals(1, clicks.get());

        assertFalse(button.keyPressed(input, key(Keyboard.KEY_RETURN)));
        button.setFocused(true);
        assertTrue(button.keyPressed(input, key(Keyboard.KEY_SPACE)));
        assertFalse(button.keyPressed(input, key(Keyboard.KEY_A)));
        assertEquals(2, pressed.get());

        button.setEnabled(false);
        assertNull(button.nextFocusPath(TAB));
        assertFalse(button.mouseClicked(input, 10, 10, 0));
        assertFalse(button.keyPressed(input, key(Keyboard.KEY_RETURN)));
        assertEquals(2, pressed.get());
    }

    @Test
    void focusBorderOnlyShowsAfterKeyboardNavigation() {
        var button = new FlatButtonWidget(new LayoutBounds(0, 0, 80, 20), TextComponent.literal("Done"), () -> {}, true, false);
        button.setFocused(true);

        var draw = new RecordingDrawContext();
        button.render(draw, 0, 0, 0);
        assertEquals(0, draw.fillsWithColor(GuiThemes.FLAT_BUTTON_FOCUS_BORDER));

        BaseWidget.setKeyboardFocusVisible(true);
        draw = new RecordingDrawContext();
        button.render(draw, 0, 0, 0);
        assertEquals(4, draw.fillsWithColor(GuiThemes.FLAT_BUTTON_FOCUS_BORDER));
    }

    @Test
    void flatButtonTextUsesTheShadowedUpstreamDefault() {
        var button = new FlatButtonWidget(new LayoutBounds(0, 0, 80, 20), TextComponent.literal("Done"), () -> {}, true, false);
        var draw = new RecordingDrawContext();
        button.render(draw, 0, 0, 0);
        assertEquals(List.of("Done@28,6 shadow"), draw.strings);
    }

    @Test
    void labelsOnlyFocusAndToggleWhenCollapsible() {
        var plain = new LabelWidget(new LayoutBounds(0, 0, 100, 12), TextComponent.literal("Group"), 0xFFFFFFFF);
        plain.setFocused(true);
        assertFalse(plain.isFocused());
        assertNull(plain.nextFocusPath(TAB));
        assertFalse(plain.mouseClicked(input, 5, 5, 0));

        var toggles = new AtomicInteger();
        var id = OptionIdentifier.create("celeritasextra-test", "label_group");
        var collapsible = new LabelWidget(new LayoutBounds(0, 0, 100, 12), TextComponent.literal("Group"), 0xFFFFFFFF, id, toggles::incrementAndGet, false);
        assertSame(id, collapsible.collapseKey());
        assertNotNull(collapsible.nextFocusPath(TAB));
        assertTrue(collapsible.mouseClicked(input, 5, 5, 0));
        collapsible.setFocused(true);
        assertTrue(collapsible.keyPressed(input, key(Keyboard.KEY_RETURN)));
        assertEquals(2, toggles.get());
    }

    @Test
    void scrollBarKeepsFractionalWheelSteps() {
        var offset = new AtomicInteger();
        var bar = new ScrollBarWidget(new LayoutBounds(0, 0, 10, 100), ScrollBarWidget.ScrollDirection.VERTICAL, 300, 100, offset::set);
        assertTrue(bar.isActive());

        assertTrue(bar.mouseScrolled(input, 5, 50, 0, -1));
        assertEquals(6, offset.get());

        for (int i = 0; i < 4; i++) {
            bar.mouseScrolled(input, 5, 50, 0, -0.25);
        }
        assertEquals(12, offset.get());

        assertFalse(bar.mouseScrolled(input, 50, 50, 0, -1));
        assertEquals(12, offset.get());
    }

    @Test
    void scrollBarDragsAndScrollsWithArrowKeysWhenFocused() {
        var offset = new AtomicInteger();
        var bar = new ScrollBarWidget(new LayoutBounds(0, 0, 10, 100), ScrollBarWidget.ScrollDirection.VERTICAL, 300, 100, offset::set);

        assertFalse(bar.keyPressed(input, key(Keyboard.KEY_DOWN)));
        bar.setFocused(true);
        assertTrue(bar.keyPressed(input, key(Keyboard.KEY_DOWN)));
        assertEquals(6, offset.get());
        assertFalse(bar.keyPressed(input, key(Keyboard.KEY_RIGHT)));

        bar.setOffset(0);
        assertTrue(bar.mouseClicked(input, 5, 10, 0));
        assertTrue(bar.mouseDragged(input, 5, 1000, 0, 0, 990));
        assertEquals(200, offset.get());
        bar.mouseReleased(input, 5, 1000, 0);
        assertFalse(bar.mouseDragged(input, 5, 0, 0, 0, -1000));
    }

    @Test
    void screenStateHighlightsSearchResultsAndSkipsUnchangedUpdates() {
        var state = new OptionsScreenUiState();
        var first = OptionIdentifier.create("celeritasextra-test", "first");
        var second = OptionIdentifier.create("celeritasextra-test", "second");
        assertSame(state.optionUiState(first), state.optionUiState(first));

        var results = List.of(new SearchResultEntry("tab", first, null));
        assertTrue(state.updateSearchResults(true, results));
        assertFalse(state.updateSearchResults(true, results));
        state.setHighlightedOptions(results);
        assertTrue(state.optionUiState(first).isHighlighted());
        assertFalse(state.optionUiState(second).isHighlighted());

        state.optionUiState(second).setSelected(true);
        state.clearSelectedOptions();
        assertFalse(state.optionUiState(second).isSelected());
    }

    @Test
    void keyInputMatchesModernSelectionAndShortcutRules() {
        assertTrue(key(Keyboard.KEY_RETURN).isSelection());
        assertTrue(key(Keyboard.KEY_NUMPADENTER).isSelection());
        assertTrue(key(Keyboard.KEY_SPACE).isSelection());
        assertFalse(key(Keyboard.KEY_A).isSelection());

        assertTrue(ctrl(Keyboard.KEY_A).isSelectAll());
        assertFalse(key(Keyboard.KEY_A).isSelectAll());
        assertFalse(new KeyInput(Keyboard.KEY_A, '\0', true, true, false).isSelectAll());
    }

    private static final class RecordingDrawContext implements DrawContext {

        private final List<Integer> fillColors = new ArrayList<>();
        private final List<String> strings = new ArrayList<>();

        int fillsWithColor(int color) {
            return (int) fillColors.stream().filter(c -> c == color).count();
        }

        @Override
        public void fill(int x1, int y1, int x2, int y2, int color) {
            fillColors.add(color);
        }

        @Override
        public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
            strings.add(FONT.extractString(str) + "@" + x + "," + y + (shadow ? " shadow" : ""));
            return x + FONT.getStringWidth(str);
        }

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
