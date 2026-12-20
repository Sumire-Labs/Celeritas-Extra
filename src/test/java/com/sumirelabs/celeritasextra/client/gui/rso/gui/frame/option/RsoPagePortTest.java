/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.OptionSections;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.MouseState;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.GroupHeader;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.Context;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.FakeOption;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.Recorder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.Store;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultOrder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.LabelWidget;

import static com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionTestFakes.FONT;
import static org.junit.jupiter.api.Assertions.*;

class RsoPagePortTest {

    private static final GuiTheme THEME = new GuiTheme(0xFF00FF00, 0xFF00AA00, 0xFF005500, 0xE0000000, 0x90000000, 0x40000000);
    private static final ModOptions MODS = new ModOptions("celeritasextra-test", TextComponent.literal("Test"), "1.0", THEME, null, false, List.of());
    private static final String MOD_ID = "celeritasextra-test";

    private static final OptionSections.Section QUALITY = section("quality", "Quality", false, false, null);
    private static final OptionSections.Section EXTRAS = section("extras", "Extras", true, false, null);
    private static final OptionSections.Section COLOURS = section("colours", "Colours", true, true, null);
    private static final OptionSections.Section TEXT = section("colours/text", "Text", true, true, COLOURS);
    private static final OptionSections.Section SKY = section("colours/sky", "Sky", true, false, COLOURS);

    private final Context input = new Context();
    private final Store store = new Store();
    private long now = 1_000;

    @BeforeEach
    void installFakes() {
        BaseWidget.setFontMetrics(FONT);
        BaseWidget.setKeyboardFocusVisible(false);
        MouseState.setLeftButtonSource(() -> false);
    }

    @AfterEach
    void resetFakes() {
        BaseWidget.setFontMetrics(null);
        BaseWidget.setKeyboardFocusVisible(false);
        MouseState.setLeftButtonSource(null);
    }

    // ---- Layout -----------------------------------------------------------------------------

    @Test
    void layoutPlacesHeadingsAboveGroupsAndPadsBetweenThem() {
        PageLayout layout = pageLayout(threeGroups(), Set.of());

        assertEquals(List.of("label Quality@0", "a@18", "b@36", "c@58", "label Extras@84 [open]", "d@102"), describe(layout));
        assertEquals(120, layout.contentHeight());
    }

    @Test
    void collapsedHeadingHidesItsOptionsButKeepsItsLabel() {
        PageLayout layout = pageLayout(threeGroups(), Set.of(key(EXTRAS)));

        assertEquals(List.of("label Quality@0", "a@18", "b@36", "c@58", "label Extras@84 [closed]"), describe(layout));
        assertEquals(102, layout.contentHeight());
    }

    @Test
    void nestedHeadingsStartCollapsedAndHideEverythingBeneathThem() {
        OptionPage page = nestedPage();

        assertEquals(List.of("label Colours@0 [closed]", "c@22"), describe(pageLayout(page, Set.of())));

        // Opening the parent shows each child heading once; Text starts collapsed, Sky open.
        assertEquals(List.of("label Colours@0 [open]", "label Text@18 [closed]", "label Sky@44 [open]", "b@62", "c@84"),
            describe(pageLayout(page, Set.of(key(COLOURS)))));

        // Toggling a heading that starts collapsed opens it.
        assertEquals(List.of("label Colours@0 [open]", "label Text@18 [open]", "a@36", "label Sky@62 [open]", "b@80", "c@102"),
            describe(pageLayout(page, Set.of(key(COLOURS), key(TEXT)))));
    }

    @Test
    void headingsAreFixedWhenCollapsingIsOff() {
        PageLayout layout = PageLayout.create(nestedPage(), false, List.of(), SearchResultOrder.DEFAULT, false, false, Set.of());

        assertEquals(List.of("label Colours@0", "label Text@18", "a@36", "label Sky@62", "b@80", "c@102"), describe(layout));
    }

    @Test
    void hiddenDisabledOptionsDropEmptyGroups() {
        FakeOption<Boolean> c = option("c");
        c.available = false;
        OptionPage page = page(group(QUALITY, option("a")), group(null, c), group(EXTRAS, option("d")));

        PageLayout layout = PageLayout.create(page, false, List.of(), SearchResultOrder.DEFAULT, true, true, Set.of());

        assertEquals(List.of("label Quality@0", "a@18", "label Extras@44 [open]", "d@62"), describe(layout));
    }

    @Test
    void searchLayoutListsMatchesInPageOrderUnderTheirHeadings() {
        OptionPage page = threeGroups();
        List<SearchResultEntry> results = results(page, "d", "a", "c");

        PageLayout layout = PageLayout.create(page, true, results, SearchResultOrder.PAGE_DISPLAY, false, true, Set.of(key(EXTRAS)));

        // Search ignores collapsing, and its headings cannot be toggled.
        assertEquals(List.of("label Quality@4", "a@22", "c@44", "label Extras@70", "d@88"), describe(layout));
        assertEquals(106, layout.contentHeight());
    }

    @Test
    void rankedSearchKeepsResultOrderAndOnlyRepeatsDifferingHeadings() {
        OptionPage page = nestedPage();

        PageLayout layout = PageLayout.create(page, true, results(page, "b", "a", "c"), SearchResultOrder.RANKED, false, true, Set.of());

        assertEquals(List.of("label Colours@4", "label Sky@22", "b@40", "label Text@66", "a@84", "c@106"), describe(layout));
    }

    @Test
    void emptySearchShowsNothing() {
        PageLayout layout = PageLayout.create(threeGroups(), true, List.of(), SearchResultOrder.DEFAULT, false, true, Set.of());

        assertEquals(List.of(), layout.rows());
        assertEquals(0, layout.contentHeight());
    }

    // ---- Frame ------------------------------------------------------------------------------

    @Test
    void frameBuildsRowsInsideItsBoundsAndShrinksToItsContent() {
        PageFrame frame = frame(threeGroups(), new LayoutBounds(10, 20, 200, 300));

        assertEquals(new LayoutBounds(10, 20, 200, 120), frame.getDimensions());
        assertEquals(List.of("Quality@20", "a@38", "b@56", "c@78", "Extras@104", "d@122"), describeChildren(frame));
        assertEquals(4, rows(frame).size());
        assertTrue(rows(frame).stream().allMatch(row -> row instanceof BooleanOptionRow));

        var state = this.store.optionLayoutState(CeleritasOptions.id(rows(frame).get(1).getOption()));
        assertEquals(new LayoutBounds(10, 38 + 18, 200, 18), state.bounds());
        assertEquals(frame.getDimensions(), state.parentBounds());
    }

    @Test
    void headingsUseTheThemedLabelColour() {
        PageFrame frame = frame(threeGroups(), new LayoutBounds(0, 0, 200, 300));
        var draw = new Recorder();

        frame.render(draw, -1, -1, 0);

        int quality = draw.strings.indexOf("Quality@79,0 shadow");
        assertTrue(quality >= 0, draw.strings::toString);
        assertEquals(THEME.themeLighter, draw.textColors.get(quality));
    }

    @Test
    void rebuildingKeepsRowsForTheSameOption() {
        PageFrame frame = frame(threeGroups(), new LayoutBounds(0, 0, 200, 300));
        List<OptionRow> before = List.copyOf(rows(frame));

        frame.rebuildFrameContent();

        assertEquals(before.size(), rows(frame).size());
        for (int i = 0; i < before.size(); i++) {
            assertSame(before.get(i), rows(frame).get(i));
        }
    }

    @Test
    void clickingAHeadingCollapsesItAndKeepsFocusOnIt() {
        PageFrame frame = frame(threeGroups(), new LayoutBounds(0, 0, 200, 300));
        LabelWidget extras = label(frame, "Extras");

        assertTrue(frame.mouseClicked(this.input, 5, 90, 0));

        assertEquals(Set.of(key(EXTRAS)), this.store.collapsed);
        assertEquals(1, this.input.clicks);
        assertEquals(List.of("Quality@0", "a@18", "b@36", "c@58", "Extras@84"), describeChildren(frame));
        assertSame(extras, label(frame, "Extras"), "the heading widget is reused so focus survives the rebuild");
        assertSame(extras, frame.getFocused());
        assertEquals(102, frame.getHeight());

        frame.mouseClicked(this.input, 5, 90, 0);

        assertEquals(Set.of(), this.store.collapsed);
        assertEquals(6, describeChildren(frame).size());
    }

    @Test
    void aToggleHandlerTakesOverTheRebuild() {
        PageFrame frame = frame(threeGroups(), new LayoutBounds(0, 0, 200, 300));
        List<OptionIdentifier<?>> toggled = new ArrayList<>();
        frame.setGroupToggleRebuildHandler(toggled::add);

        frame.mouseClicked(this.input, 5, 90, 0);

        assertEquals(List.of(key(EXTRAS)), toggled);
        assertEquals(Set.of(key(EXTRAS)), this.store.collapsed);
        assertEquals(6, describeChildren(frame).size(), "the handler decides when to rebuild");
    }

    @Test
    void movingTheFrameMovesItsRows() {
        PageFrame frame = frame(threeGroups(), new LayoutBounds(0, 0, 200, 300));

        frame.updateFrameDim(new LayoutBounds(30, 40, 180, 120));

        assertEquals(List.of("Quality@40", "a@58", "b@76", "c@98", "Extras@124", "d@142"), describeChildren(frame));
        OptionRow d = rows(frame).get(3);
        assertEquals(new LayoutBounds(30, 142, 180, 18), d.getDimensions());
        var state = this.store.optionLayoutState(CeleritasOptions.id(d.getOption()));
        assertEquals(d.getDimensions(), state.bounds());
        assertEquals(new LayoutBounds(30, 40, 180, 120), state.parentBounds());
    }

    // ---- Tooltips ---------------------------------------------------------------------------

    @Test
    void tooltipAppearsBelowTheHoveredRowAfterTheDelay() {
        FakeOption<Boolean> a = option("a");
        a.tooltip = TextComponent.literal("Makes it pretty");
        a.impact = OptionImpact.LOW;
        PageFrame frame = frame(page(group(null, a)), new LayoutBounds(0, 0, 200, 300));

        assertNoTooltip(renderAt(frame, 5, 5), "the first frame only picks the target");
        assertNoTooltip(renderAt(frame, 5, 5), "the delay starts on the second frame");
        this.now += 499;
        Recorder waiting = renderAt(frame, 5, 5);
        assertNoTooltip(waiting, "still inside the delay");
        this.now += 1;

        Recorder draw = renderAt(frame, 5, 5);

        String impact = "sodium.options.performance_impact_string(" + FONT.extractString(OptionImpact.LOW.getLocalizedName()) + ")";
        assertTrue(draw.strings.containsAll(List.of("Makes it pretty@3,21 shadow z90", impact + "@3,33 shadow z90")), draw.strings::toString);
        assertEquals(1, draw.fillsWithColor(0xE0000000) - waiting.fillsWithColor(0xE0000000));
        assertEquals(0, draw.matrixDepth);
    }

    @Test
    void tooltipBorderUsesTheTheme() {
        PageFrame frame = frame(page(group(null, option("a"))), new LayoutBounds(0, 0, 200, 300));
        renderAt(frame, 5, 5);
        Recorder waiting = renderAt(frame, 5, 5);
        this.now += 500;

        Recorder draw = renderAt(frame, 5, 5);

        assertEquals(4, draw.fillsWithColor(THEME.theme) - waiting.fillsWithColor(THEME.theme));
    }

    @Test
    void tooltipFlipsAboveRowsNearTheBottomOfTheViewport() {
        FakeOption<Boolean> b = option("b");
        b.tooltip = TextComponent.literal("Lower");
        PageFrame frame = frame(page(group(null, option("a"), b)), new LayoutBounds(0, 0, 200, 40));

        Recorder draw = showTooltip(frame, 5, 20);

        // Box: 1 line * 12 + 3 = 15 high; below would end at 51 > 40, so it moves to 36 - 15 - 18 = 3.
        assertTrue(draw.strings.contains("Lower@3,6 shadow z90"), draw.strings::toString);
    }

    @Test
    void movingToAnotherRowRestartsTheDelay() {
        FakeOption<Boolean> b = option("b");
        b.tooltip = TextComponent.literal("Second");
        PageFrame frame = frame(page(group(null, option("a"), b)), new LayoutBounds(0, 0, 200, 300));
        showTooltip(frame, 5, 5);

        assertNoTooltip(renderAt(frame, 5, 20), "a new target waits again");
        assertNoTooltip(renderAt(frame, 5, 20), "the delay restarts");
        this.now += 500;

        assertTrue(renderAt(frame, 5, 20).strings.contains("Second@3,39 shadow z90"));
    }

    @Test
    void keyboardFocusAndSelectedSearchResultsAlsoShowTooltips() {
        FakeOption<Boolean> a = option("a");
        a.tooltip = TextComponent.literal("Focused");
        FakeOption<Boolean> b = option("b");
        b.tooltip = TextComponent.literal("Selected");
        PageFrame frame = frame(page(group(null, a, b)), new LayoutBounds(0, 0, 200, 300));

        frame.setFocused(rows(frame).get(0));
        assertNoTooltip(showTooltip(frame, 500, 500), "focus counts only while the keyboard focus is visible");

        BaseWidget.setKeyboardFocusVisible(true);
        assertTrue(showTooltip(frame, 500, 500).strings.contains("Focused@3,21 shadow z90"));

        BaseWidget.setKeyboardFocusVisible(false);
        this.store.searchActive = true;
        this.store.optionUiState(b.id).setSelected(true);
        assertTrue(showTooltip(frame, 500, 500).strings.contains("Selected@3,39 shadow z90"));
    }

    @Test
    void optionsAddedByAnotherModSayWhichModAddedThem() {
        FakeOption<Boolean> extra = option("extra");
        extra.id = OptionIdentifier.create("othermod", "extra");
        extra.tooltip = TextComponent.literal("From elsewhere");
        PageFrame frame = frame(page(group(null, extra)), new LayoutBounds(0, 0, 200, 300));

        Recorder draw = showTooltip(frame, 5, 5);

        assertTrue(draw.strings.containsAll(List.of("From elsewhere@3,21 shadow z90",
            "embeddium.options.added_by_mod_string(othermod)@3,33 shadow z90")), draw.strings::toString);
    }

    @Test
    void vanillaOptionsOnCeleritasPagesAreNotCalledAddedByAnotherMod() {
        FakeOption<Boolean> bobbing = option("bobbing");
        bobbing.id = OptionIdentifier.create("minecraft", "view_bobbing");
        bobbing.tooltip = TextComponent.literal("Bobbing");
        var celeritasPage = new OptionPage(OptionIdentifier.create("embeddium", "general"), TextComponent.literal("General"),
            List.of(group(null, bobbing)));
        PageFrame frame = frame(celeritasPage, new LayoutBounds(0, 0, 200, 300));

        Recorder draw = showTooltip(frame, 5, 5);

        assertTrue(draw.strings.contains("Bobbing@3,21 shadow z90"), draw.strings::toString);
        assertTrue(draw.strings.stream().noneMatch(s -> s.contains("added_by_mod")), draw.strings::toString);
    }

    @Test
    void headingsAndRowsOutsideTheViewportGetNoTooltip() {
        PageFrame frame = frame(threeGroups(), new LayoutBounds(0, 0, 200, 300));

        assertNoTooltip(showTooltip(frame, 5, 5), "headings have no tooltip");
        assertNoTooltip(showTooltip(frame, 5, 250), "below the content");
    }

    // ---- Headings ---------------------------------------------------------------------------

    @Test
    void headingsComeFromCeleritasExtraSections() {
        OptionGroup plain = group(null, option("a"));
        OptionGroup text = group(TEXT, option("b"));

        assertNull(CeleritasOptions.header(plain));
        GroupHeader header = CeleritasOptions.header(text);
        assertNotNull(header);
        assertEquals(List.of("Colours", "Text"), header.chain().stream().map(h -> FONT.extractString(h.title())).toList());
        assertEquals(OptionIdentifier.create("celeritasextra", "section/test/colours/text"), header.key());
        assertTrue(header.collapsible());
        assertTrue(header.initiallyCollapsed());
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private OptionPage threeGroups() {
        return page(group(QUALITY, option("a"), option("b")), group(null, option("c")), group(EXTRAS, option("d")));
    }

    private OptionPage nestedPage() {
        return page(group(TEXT, option("a")), group(SKY, option("b")), group(null, option("c")));
    }

    private static PageLayout pageLayout(OptionPage page, Set<OptionIdentifier<?>> toggled) {
        return PageLayout.create(page, false, List.of(), SearchResultOrder.DEFAULT, false, true, toggled);
    }

    private PageFrame frame(OptionPage page, LayoutBounds dim) {
        var tooltip = new OptionTooltipController(dim, page, MODS, this.store, () -> this.now);
        return new PageFrame(null, dim, false, page, MODS, this.store, tooltip);
    }

    private Recorder renderAt(PageFrame frame, int mouseX, int mouseY) {
        var draw = new Recorder();
        frame.render(draw, mouseX, mouseY, 0);
        return draw;
    }

    /** Renders twice at the same spot and once more after the delay, so a tooltip is drawn if one applies. */
    private Recorder showTooltip(PageFrame frame, int mouseX, int mouseY) {
        renderAt(frame, -1000, -1000);
        renderAt(frame, mouseX, mouseY);
        renderAt(frame, mouseX, mouseY);
        this.now += 500;
        return renderAt(frame, mouseX, mouseY);
    }

    private static void assertNoTooltip(Recorder draw, String message) {
        assertTrue(draw.strings.stream().noneMatch(s -> s.endsWith(" z90")), () -> message + ": " + draw.strings);
    }

    private static List<String> describe(PageLayout layout) {
        List<String> rows = new ArrayList<>();
        for (PageLayout.Row row : layout.rows()) {
            if (row instanceof PageLayout.LabelRow label) {
                String state = label.collapsible() ? (label.collapsed() ? " [closed]" : " [open]") : "";
                rows.add("label " + FONT.extractString(label.text()) + "@" + label.y() + state);
            } else if (row instanceof PageLayout.OptionRow option) {
                rows.add(FONT.extractString(option.option().getName()) + "@" + option.y());
            }
        }
        return rows;
    }

    private static List<OptionRow> rows(PageFrame frame) {
        List<OptionRow> rows = new ArrayList<>();
        for (GuiEventListener child : frame.children()) {
            if (child instanceof OptionRow row) {
                rows.add(row);
            }
        }
        return rows;
    }

    private static List<String> describeChildren(PageFrame frame) {
        List<String> children = new ArrayList<>();
        for (GuiEventListener child : frame.children()) {
            BaseWidget widget = (BaseWidget) child;
            String name = child instanceof OptionRow row ? FONT.extractString(row.getOption().getName()) : labelText(widget);
            children.add(name + "@" + widget.getY());
        }
        return children;
    }

    private static String labelText(BaseWidget label) {
        var draw = new Recorder();
        label.render(draw, -1, -1, 0);
        // Collapsible headings draw a chevron before the title.
        String last = draw.strings.get(draw.strings.size() - 1);
        return last.substring(0, last.indexOf('@'));
    }

    private static LabelWidget label(PageFrame frame, String title) {
        for (GuiEventListener child : frame.children()) {
            if (child instanceof LabelWidget label && labelText(label).equals(title)) {
                return label;
            }
        }
        throw new AssertionError("no heading " + title);
    }

    private static OptionIdentifier<?> key(OptionSections.Section section) {
        return OptionIdentifier.create("celeritasextra", "section/" + section.id());
    }

    private static List<SearchResultEntry> results(OptionPage page, String... names) {
        List<SearchResultEntry> results = new ArrayList<>();
        for (String name : names) {
            Option<?> option = page.getOptions().stream()
                .filter(o -> FONT.extractString(o.getName()).equals(name))
                .findFirst()
                .orElseThrow();
            results.add(new SearchResultEntry("tab", CeleritasOptions.id(option), option));
        }
        return results;
    }

    private static FakeOption<Boolean> option(String name) {
        FakeOption<Boolean> option = new FakeOption<>(name, false);
        option.id = OptionIdentifier.create(MOD_ID, "page/" + name);
        option.control = new TickBoxControl(option);
        return option;
    }

    private static OptionGroup group(@Nullable OptionSections.Section section, Option<?>... options) {
        var builder = new OptionGroup.Builder();
        for (Option<?> option : options) {
            builder.add(option);
        }
        return OptionSections.annotate(builder.build(), section);
    }

    private static OptionPage page(OptionGroup... groups) {
        return new OptionPage(OptionIdentifier.create(MOD_ID, "page"), TextComponent.literal("Page"), List.of(groups));
    }

    private static OptionSections.Section section(String id, String title, boolean collapsible, boolean collapsed, @Nullable OptionSections.Section parent) {
        return new OptionSections.Section("test/" + id, TextComponent.literal(title), collapsible, collapsed, parent);
    }

}
