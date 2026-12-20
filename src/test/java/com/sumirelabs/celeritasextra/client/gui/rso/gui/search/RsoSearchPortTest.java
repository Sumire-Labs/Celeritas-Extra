/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.annotation.Nullable;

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
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;

import com.sumirelabs.celeritasextra.client.gui.OptionSections;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionsScreenUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultOrder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

import static org.junit.jupiter.api.Assertions.*;

class RsoSearchPortTest {

    private static final GuiTheme THEME = new GuiTheme(0xFF00FF00, 0xFF00AA00, 0xFF005500, 0xE0000000, 0x90000000, 0x40000000);
    private static final KeyInput ENTER = KeyInput.of(Keyboard.KEY_RETURN);
    private static final KeyInput SHIFT_ENTER = new KeyInput(Keyboard.KEY_RETURN, '\0', true, false, false);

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

    private final SearchOption render = new SearchOption("render", "Render Distance", "How far away chunks are drawn");
    private final SearchOption clouds = new SearchOption("clouds", "Clouds", "Draws the cloud layer");
    private final SearchOption fps = new SearchOption("fps", "Max Framerate", "Caps frames per second");
    private final SearchOption secret = new SearchOption(null, "Cloud Secret", "Has no id");
    private final SearchOption rain = new SearchOption("rain", "Rain", "Toggles falling water");
    private final OptionsScreenUiState uiState = new OptionsScreenUiState();
    private final Context input = new Context();
    private int refreshes;

    @BeforeEach
    void installFakes() {
        BaseWidget.setFontMetrics(FONT);
    }

    @AfterEach
    void resetFakes() {
        BaseWidget.setFontMetrics(null);
    }

    // ---- Index ------------------------------------------------------------------------------

    @Test
    void queriesMatchNamesAndTooltipsAndNameTheirTab() {
        OptionSearch search = new OptionSearch(List.of(mods()), FONT);

        List<SearchResultEntry> clouds = search.query("clouds");
        assertSame(this.clouds, clouds.get(0).option());
        assertEquals("test:video", clouds.get(0).tabKey());
        assertEquals(this.clouds.id, clouds.get(0).optionId());

        assertSame(this.render, search.query("chunks").get(0).option(), "tooltips are searched");
        assertEquals(List.of(), search.query("zzzzqqq"));
    }

    @Test
    void optionsWithoutAnIdAreLeftOut() {
        OptionSearch search = new OptionSearch(List.of(mods()), FONT);

        assertTrue(search.query("secret").stream().noneMatch(result -> result.option() == this.secret));
    }

    @Test
    void sectionTitlesAreSearchable() {
        OptionSearch search = new OptionSearch(List.of(mods()), FONT);

        assertSame(this.rain, search.query("weather").get(0).option());
    }

    @Test
    void enterTargetsNeedAHighlightAndKnownBoundsAndFollowPageOrder() {
        OptionSearch search = new OptionSearch(List.of(mods()), FONT);
        List<SearchResultEntry> results = search.query("draw");
        assertEquals(2, results.size(), results::toString);
        this.uiState.setHighlightedOptions(results);
        this.uiState.updateSearchResults(true, results);

        assertEquals(List.of(), search.navigationTargets(this.uiState, SearchResultOrder.PAGE_DISPLAY), "no bounds yet");

        placeRows();

        assertEquals(List.of(this.render.id, this.clouds.id), targetIds(search, SearchResultOrder.PAGE_DISPLAY));
        assertEquals(results.stream().map(SearchResultEntry::optionId).toList(), targetIds(search, SearchResultOrder.RANKED));

        this.uiState.optionUiState(this.render.id).clearHighlight();
        assertEquals(List.of(this.clouds.id), targetIds(search, SearchResultOrder.PAGE_DISPLAY));
    }

    @Test
    void targetsScrollTheirRowIntoTheViewport() {
        LayoutBounds page = new LayoutBounds(0, 50, 200, 400);

        assertEquals(135, target(new LayoutBounds(0, 230, 200, 18), page).scrollOffset(100), "180 / 400 of the 300 scrollable pixels");
        assertEquals(300, target(new LayoutBounds(0, 432, 200, 18), page).scrollOffset(100), "the last row scrolls to the end");
        assertEquals(0, target(new LayoutBounds(0, 230, 200, 18), page).scrollOffset(400), "a page that fits never scrolls");
    }

    // ---- Search field -----------------------------------------------------------------------

    @Test
    void typingSearchesHighlightsAndRefreshesOnlyWhenResultsChange() {
        SearchTextFieldWidget field = field();

        field.write("clouds");

        assertEquals("clouds", this.uiState.lastSearch().get());
        assertTrue(this.uiState.searchActive());
        assertSame(this.clouds, this.uiState.searchResults().get(0).option());
        assertTrue(this.uiState.optionUiState(this.clouds.id).isHighlighted());
        assertEquals(1, this.refreshes);

        field.write(" ");
        assertEquals(1, this.refreshes, "same trimmed query, same results");

        field.clearText();
        assertFalse(this.uiState.searchActive());
        assertEquals(List.of(), this.uiState.searchResults());
        assertFalse(this.uiState.optionUiState(this.clouds.id).isHighlighted());
        assertEquals("", this.uiState.lastSearch().get());
        assertEquals(2, this.refreshes);
    }

    @Test
    void theLastSearchIsRestored() {
        this.uiState.lastSearch().set("chunks");

        SearchTextFieldWidget field = field();

        assertEquals("chunks", field.getText());
        assertTrue(this.uiState.searchActive());
        assertSame(this.render, this.uiState.searchResults().get(0).option());
    }

    @Test
    void enterWalksThroughResultsAndShiftEnterWalksBack() {
        SearchTextFieldWidget field = field();
        field.write("draw");
        placeRows();
        field.setFocused(true);
        int before = this.refreshes;

        assertTrue(field.keyPressed(this.input, ENTER));

        assertTrue(this.uiState.optionUiState(this.render.id).isSelected());
        assertEquals(0, this.uiState.lastSearchIndex().get());
        assertEquals("test:video", this.uiState.tabFrameSelectedTab().get());
        assertTrue(this.uiState.scrollSelectedTabIntoView().get());
        assertEquals(0, this.uiState.optionPageScrollBarOffset().get(), "the first row needs no scrolling");
        assertEquals(before + 1, this.refreshes);

        field.keyPressed(this.input, ENTER);
        assertFalse(this.uiState.optionUiState(this.render.id).isSelected(), "pressing a key clears the old selection");
        assertTrue(this.uiState.optionUiState(this.clouds.id).isSelected());
        assertEquals(1, this.uiState.lastSearchIndex().get());

        field.keyPressed(this.input, ENTER);
        assertEquals(0, this.uiState.lastSearchIndex().get(), "wraps around");

        field.keyPressed(this.input, SHIFT_ENTER);
        assertEquals(1, this.uiState.lastSearchIndex().get());
        assertTrue(this.uiState.optionUiState(this.clouds.id).isSelected());
    }

    @Test
    void shiftEnterStartsFromTheLastResult() {
        SearchTextFieldWidget field = field();
        field.write("draw");
        placeRows();
        field.setFocused(true);

        field.keyPressed(this.input, SHIFT_ENTER);

        assertEquals(1, this.uiState.lastSearchIndex().get());
        assertTrue(this.uiState.optionUiState(this.clouds.id).isSelected());
    }

    @Test
    void enterWithNothingToReachDoesNothing() {
        SearchTextFieldWidget field = field();
        field.write("draw");
        field.setFocused(true);
        int before = this.refreshes;

        assertTrue(field.keyPressed(this.input, ENTER));

        assertNull(this.uiState.lastSearchIndex().get());
        assertNull(this.uiState.tabFrameSelectedTab().get());
        assertEquals(before, this.refreshes);
    }

    @Test
    void theClearButtonAppearsWithTextAndEmptiesTheField() {
        SearchTextFieldWidget field = field();
        assertEquals(188, field.getInnerWidth());
        assertTrue(field.mouseClicked(this.input, 190, 10, 0), "without text the click places the cursor");
        assertEquals("", field.getText());

        field.write("clouds");
        assertEquals(172, field.getInnerWidth(), "the button takes room from the text");
        field.setFocused(false);

        assertTrue(field.mouseClicked(this.input, 190, 10, 0));

        assertEquals("", field.getText());
        assertTrue(field.isFocused());
        assertFalse(this.uiState.searchActive());
    }

    @Test
    void theClearButtonHighlightsWhenHovered() {
        SearchTextFieldWidget field = field();
        field.write("clouds");
        var draw = new Recorder();

        field.render(draw, 190, 10, 0);

        assertTrue(draw.fills.contains("184,4,196,16#" + hex(GuiThemes.DEFAULT_BUTTON.bgHighlight)), draw.fills::toString);
        assertTrue(draw.strings.contains("x@187,6 #" + hex(GuiThemes.DEFAULT_BUTTON.themeLighter)), draw.strings::toString);
    }

    @Test
    void anEmptyUnfocusedFieldShowsThePlaceholder() {
        var draw = new Recorder();

        field().render(draw, -1, -1, 0);

        assertTrue(draw.strings.contains("rso.search_bar_empty@6,6 #" + hex(GuiThemes.DEFAULT_BUTTON.themeDarker)), draw.strings::toString);
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private ModOptions mods() {
        OptionGroup general = group(null, this.render, this.clouds, this.fps, this.secret);
        OptionGroup weather = group(new OptionSections.Section("test/search/weather", TextComponent.literal("Weather effects"), false, false, null), this.rain);
        OptionPage video = new OptionPage(OptionIdentifier.create("test", "video"), TextComponent.literal("Video"), List.of(general, weather));
        return new ModOptions("test", TextComponent.literal("Test"), "1.0", THEME, null, false, List.of(video));
    }

    private SearchTextFieldWidget field() {
        return new SearchTextFieldWidget(new LayoutBounds(0, 0, 200, 20), List.of(mods()), this.uiState, 100, () -> this.refreshes++);
    }

    /** Registers page positions as the page frame would: render on the first row, clouds on the second. */
    private void placeRows() {
        LayoutBounds page = new LayoutBounds(0, 0, 200, 90);
        this.uiState.optionLayoutState(this.render.id).setBounds(new LayoutBounds(0, 0, 200, 18));
        this.uiState.optionLayoutState(this.render.id).setParentBounds(page);
        this.uiState.optionLayoutState(this.clouds.id).setBounds(new LayoutBounds(0, 18, 200, 18));
        this.uiState.optionLayoutState(this.clouds.id).setParentBounds(page);
    }

    private List<OptionIdentifier<?>> targetIds(OptionSearch search, SearchResultOrder order) {
        List<OptionIdentifier<?>> ids = new ArrayList<>();
        for (OptionSearch.NavigationTarget target : search.navigationTargets(this.uiState, order)) {
            for (SearchOption option : List.of(this.render, this.clouds, this.fps, this.rain)) {
                if (this.uiState.optionUiState(option.id) == target.optionUiState()) {
                    ids.add(option.id);
                }
            }
        }
        return ids;
    }

    private OptionSearch.NavigationTarget target(LayoutBounds row, LayoutBounds page) {
        return new OptionSearch.NavigationTarget("test:video", this.uiState.optionUiState(this.render.id), row, page);
    }

    private static OptionGroup group(@Nullable OptionSections.Section section, Option<?>... options) {
        var builder = new OptionGroup.Builder();
        for (Option<?> option : options) {
            builder.add(option);
        }
        return OptionSections.annotate(builder.build(), section);
    }

    private static String hex(int color) {
        return String.format("%08X", color);
    }

    private static final class SearchOption implements Option<Boolean> {

        final @Nullable OptionIdentifier<Boolean> id;
        private final TextComponent name;
        private final TextComponent tooltip;

        SearchOption(@Nullable String id, String name, String tooltip) {
            this.id = id == null ? null : OptionIdentifier.create("test", "search/" + id, Boolean.class);
            this.name = TextComponent.literal(name);
            this.tooltip = TextComponent.literal(tooltip);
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
            return this.tooltip;
        }

        @Override
        public OptionImpact getImpact() {
            return null;
        }

        @Override
        public Control<Boolean> getControl() {
            return null;
        }

        @Override
        public Boolean getValue() {
            return false;
        }

        @Override
        public void setValue(Boolean value) {}

        @Override
        public void reset() {}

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
            return false;
        }

        @Override
        public void applyChanges() {}

        @Override
        public Collection<OptionFlag> getFlags() {
            return List.of();
        }

    }

    private static final class Context implements InteractionContext {

        @Override
        public void playClickSound() {}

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

    private static final class Recorder implements DrawContext {

        final List<String> strings = new ArrayList<>();
        final List<String> fills = new ArrayList<>();

        @Override
        public void fill(int x1, int y1, int x2, int y2, int color) {
            this.fills.add(x1 + "," + y1 + "," + x2 + "," + y2 + "#" + hex(color));
        }

        @Override
        public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
            this.strings.add(FONT.extractString(str) + "@" + x + "," + y + " #" + hex(color));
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
