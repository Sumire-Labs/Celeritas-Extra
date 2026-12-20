/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.tab;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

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
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.draw.TintedBlit;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.AbstractFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.ScrollableFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionLayoutState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.ScrollBarWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.TabHeaderWidget;

import net.minecraft.client.gui.GuiScreen;

import static org.junit.jupiter.api.Assertions.*;

class RsoTabPortTest {

    private static final GuiTheme THEME_A = new GuiTheme(0xFF00FF00, 0xFF00AA00, 0xFF005500, 0xE0000000, 0x90000000, 0x40000000);
    private static final GuiTheme THEME_B = new GuiTheme(0xFF0000FF, 0xFF0000AA, 0xFF000055, 0xE0000000, 0x90000000, 0x40000000);
    private static final ModOptions ALPHA = mod("alpha", "Alpha", "1.0", THEME_A, null);
    private static final ModOptions BETA = mod("beta", "Beta", "2.0", THEME_B, null);
    private static final ModOptions GAMMA = mod("gamma", "Gamma", "3.0", THEME_A, "gamma:textures/icon.png");

    /** Six pixels per character, nine-pixel lines. */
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
            return component.toString();
        }

        @Override
        public int lineHeight() {
            return 9;
        }

    };

    private final Map<String, List<TestPage>> pages = new HashMap<>();
    private final Context input = new Context();
    private final Store store = new Store();
    private final Holder<String> selectedTab = new Holder<>(null);
    private final Holder<Integer> railOffset = new Holder<>(0);
    private final Holder<Boolean> scrollIntoView = new Holder<>(false);
    private final Set<String> collapsedGroups = new HashSet<>();
    private RsoConfig.TabHeaderCollapseMode collapseMode = RsoConfig.TabHeaderCollapseMode.ALL_EXPANDED;
    private int groupChanges;
    private int tabChanges;
    private int shaderClicks;
    private boolean shaderSelects;

    @BeforeEach
    void installFakes() {
        BaseWidget.setFontMetrics(FONT);
        BaseWidget.setKeyboardFocusVisible(false);
        RsoConfig.setTabHeaderCollapseMode(() -> this.collapseMode);
    }

    @AfterEach
    void resetFakes() {
        BaseWidget.setFontMetrics(null);
        BaseWidget.setKeyboardFocusVisible(false);
        RsoConfig.setTabHeaderCollapseMode(() -> RsoConfig.TabHeaderCollapseMode.ALL_EXPANDED);
    }

    // ---- Rail layout ------------------------------------------------------------------------

    @Test
    void railGroupsTabsUnderModHeadersAndSelectsTheFirstPage() {
        TabFrame frame = frame(standardTabs(), 300);

        // Multi-page groups list their tabs; single-page groups collapse to their header.
        assertEquals(List.of("header Alpha@0", "tab One*@22", "tab Two@40", "header Beta@62", "header Gamma@88", "page one"), describe(frame));
        assertEquals("test:one", frame.getSelectedTabKey().orElseThrow());
        assertSame(page("one"), frame.getSelectedFrame());
        assertEquals(new LayoutBounds(120, 0, 280, 300), page("one").getDimensions(), "the page fills what the rail leaves");
    }

    @Test
    void everyPageIsBuiltOnceUpFrontAndReused() {
        TabFrame frame = frame(standardTabs(), 300);

        frame.selectTab(tab(frame, "two"));
        frame.selectTab(tab(frame, "one"));

        assertEquals(1, this.pages.get("one").size());
        assertEquals(1, this.pages.get("two").size());
        assertEquals(1, this.pages.get("three").size());
        assertNull(this.pages.get("shaders"), "action tabs have no page");
    }

    @Test
    void headersShowNameAndVersionInTheModTheme() {
        TabFrame frame = frame(standardTabs(), 300);
        Recorder draw = new Recorder();

        frame.render(draw, -1, -1, 0);

        assertTrue(draw.strings.containsAll(List.of("Alpha@5,2", "1.0@5,12", "Beta@5,64", "2.0@5,74")), draw.strings::toString);
        assertEquals(THEME_A.themeLighter, draw.colorOf("Alpha@5,2"));
        assertEquals(THEME_A.themeDarker, draw.colorOf("1.0@5,12"));
        assertEquals(THEME_B.themeLighter, draw.colorOf("Beta@5,64"));
    }

    @Test
    void headerIconsPushTheTextAside() {
        TabFrame frame = frame(standardTabs(), 300);
        Recorder draw = new Recorder();

        frame.render(draw, -1, -1, 0);

        // 22-pixel header, 4-pixel spacing: a 14-pixel icon at (4, 92), text from x = 4 + 14 + 4.
        assertTrue(draw.blits.contains("gamma:textures/icon.png@4,92 14x14 #FFFFFFFF"), draw.blits::toString);
        assertTrue(draw.strings.contains("Gamma@22,90"), draw.strings::toString);
    }

    @Test
    void selectedTabsUseTheirModThemeAndHoveredTabsBrighten() {
        TabFrame frame = frame(standardTabs(), 300);
        Recorder draw = new Recorder();

        frame.render(draw, 5, 45, 0);

        assertEquals(THEME_A.themeLighter, draw.colorOf("One@10,27 shadow"));
        assertEquals(THEME_A.theme, draw.colorOf("Two@10,45 shadow"), "hovered");
        assertTrue(draw.fills.contains("0,22,2,40#" + hex(THEME_A.theme)), "selection bar on the selected tab");
    }

    @Test
    void railIsClippedToTheFrameButThePageDrawsItself() {
        TabFrame frame = frame(standardTabs(), 300);
        Recorder draw = new Recorder();

        frame.render(draw, -1, -1, 0);

        assertEquals("on 0,0,400,300", draw.scissors.get(0));
        assertEquals("off", draw.scissors.get(draw.scissors.size() - 1));
        assertEquals(1, page("one").renders);
    }

    // ---- Selection --------------------------------------------------------------------------

    @Test
    void clickingATabSelectsItRemembersItAndSwapsThePage() {
        TabFrame frame = frame(standardTabs(), 300);

        assertTrue(frame.mouseClicked(this.input, 5, 45, 0));

        assertEquals(List.of("header Alpha@0", "tab One@22", "tab Two*@40", "header Beta@62", "header Gamma@88", "page two"), describe(frame));
        assertEquals("test:two", this.selectedTab.get());
        assertEquals(1, this.tabChanges);
        assertEquals(1, this.input.clicks);
        assertSame(page("two"), frame.getSelectedFrame());
    }

    @Test
    void clickingACollapsedHeaderSelectsItsPageAndMarksTheHeader() {
        TabFrame frame = frame(standardTabs(), 300);

        frame.mouseClicked(this.input, 5, 70, 0);

        assertEquals("test:three", this.selectedTab.get());
        assertEquals("page three", describe(frame).get(5));
        Recorder draw = new Recorder();
        frame.render(draw, -1, -1, 0);
        assertTrue(draw.fills.contains("0,62,2,84#" + hex(THEME_B.theme)), "accent bar on the selected header");
    }

    @Test
    void actionTabsRunTheirHookButNeverBecomeSelected() {
        TabFrame frame = frame(standardTabs(), 300);

        frame.mouseClicked(this.input, 5, 95, 0);

        assertEquals(1, this.shaderClicks);
        assertEquals("test:one", frame.getSelectedTabKey().orElseThrow());
        assertNull(this.selectedTab.get());
        assertEquals(0, this.tabChanges);

        this.shaderSelects = true;
        assertFalse(frame.selectTab(tab(frame, "shaders")), "a hook that allows selection still has no page to show");
        assertEquals(2, this.shaderClicks);
        assertEquals("test:one", frame.getSelectedTabKey().orElseThrow());
    }

    @Test
    void enterOnAFocusedTabSelectsIt() {
        TabFrame frame = frame(standardTabs(), 300);
        frame.setFocused(button(frame, "two"));

        assertTrue(frame.keyPressed(this.input, KeyInput.of(Keyboard.KEY_RETURN)));

        assertEquals("test:two", frame.getSelectedTabKey().orElseThrow());
    }

    @Test
    void rememberedTabIsRestoredAndUnknownKeysFallBack() {
        this.selectedTab.set("test:two");
        assertEquals("test:two", frame(standardTabs(), 300).getSelectedTabKey().orElseThrow());

        this.selectedTab.set("test:shaders");
        assertEquals("test:one", frame(standardTabs(), 300).getSelectedTabKey().orElseThrow(), "action tabs are never restored");

        this.selectedTab.set("test:missing");
        assertEquals("test:one", frame(standardTabs(), 300).getSelectedTabKey().orElseThrow());
    }

    @Test
    void theDefaultSkipsLeadingActionTabs() {
        List<Tab<?>> tabs = new ArrayList<>();
        tabs.add(actionTab());
        tabs.addAll(standardTabs().subList(0, 3));

        TabFrame frame = frame(tabs, 300);

        assertEquals("test:one", frame.getSelectedTabKey().orElseThrow());
        assertEquals("header Gamma@0", describe(frame).get(0));
    }

    // ---- Scrolling and search ---------------------------------------------------------------

    @Test
    void anOverflowingRailScrollsWithTheWheel() {
        TabFrame frame = frame(standardTabs(), 60);

        assertTrue(describe(frame).contains("scrollbar"));
        assertEquals("tab One*@22", describe(frame).get(1));

        assertTrue(frame.mouseScrolled(this.input, 50, 30, 0, -2));

        assertEquals(12, this.railOffset.get());
        assertEquals(List.of("header Alpha@-12", "tab One*@10", "tab Two@28", "header Beta@50", "header Gamma@76"), describe(frame).subList(0, 5));
    }

    @Test
    void theSelectedTabCanBeScrolledIntoView() {
        this.selectedTab.set("test:three");
        this.scrollIntoView.set(true);

        TabFrame frame = frame(standardTabs(), 60);

        // Beta's header (62..84) moves up until its bottom meets the frame's.
        assertEquals(24, this.railOffset.get());
        assertEquals("header Beta@38", describe(frame).get(3));
        assertFalse(this.scrollIntoView.get());
    }

    @Test
    void searchingHidesTabsWithoutResults() {
        this.store.searchActive = true;
        this.store.results.add(new SearchResultEntry("test:three", null, null));

        TabFrame frame = frame(standardTabs(), 300);

        assertEquals(List.of("header Beta@0", "page one"), describe(frame));
    }

    @Test
    void aHeaderBuiltBeforeTheSearchSelectsItsTabInTheResults() {
        TabFrame frame = frame(standardTabs(), 300);
        this.store.searchActive = true;
        this.store.results.add(new SearchResultEntry("test:two", null, null));
        frame.refreshFromState();
        assertEquals("header Alpha@0", describe(frame).get(0));

        frame.mouseClicked(this.input, 5, 5, 0);

        assertEquals("test:two", this.selectedTab.get());
        assertSame(page("two"), frame.getSelectedFrame());
    }

    // ---- Collapsing groups by hand ---------------------------------------------------------

    @Test
    void manualHeadersCollapseTheirGroupButKeepItsPageOpen() {
        this.collapseMode = RsoConfig.TabHeaderCollapseMode.MANUAL;
        TabFrame frame = frame(standardTabs(), 300);

        assertTrue(frame.mouseClicked(this.input, 5, 5, 0));

        assertEquals(List.of("header Alpha@0", "header Beta@26", "header Gamma@52", "page one"), describe(frame));
        assertEquals(Set.of("alpha"), this.collapsedGroups);
        assertEquals(1, this.groupChanges);
        assertEquals("test:one", frame.getSelectedTabKey().orElseThrow());
        Recorder draw = new Recorder();
        frame.render(draw, -1, -1, 0);
        assertTrue(draw.fills.contains("0,0,2,22#" + hex(THEME_A.theme)), "the header of the open page is marked");

        frame.mouseClicked(this.input, 5, 5, 0);

        assertEquals(List.of("header Alpha@0", "tab One*@22", "tab Two@40", "header Beta@62", "header Gamma@88", "page one"), describe(frame));
        assertEquals(Set.of(), this.collapsedGroups);
        assertEquals(2, this.groupChanges);
    }

    @Test
    void manualHeadersOfSinglePageGroupsSelectTheirPage() {
        this.collapseMode = RsoConfig.TabHeaderCollapseMode.MANUAL;
        TabFrame frame = frame(standardTabs(), 300);

        frame.mouseClicked(this.input, 5, 70, 0);

        assertEquals("test:three", this.selectedTab.get());
        assertEquals(Set.of(), this.collapsedGroups);
        assertEquals(0, this.groupChanges);
    }

    @Test
    void onlyHeadersThatCollapseTheirGroupShowAChevron() {
        assertEquals(List.of(), chevrons(frame(standardTabs(), 300)), "headers that select show none");

        this.collapseMode = RsoConfig.TabHeaderCollapseMode.MANUAL;
        TabFrame frame = frame(standardTabs(), 300);
        assertEquals(List.of("\u25BC"), chevrons(frame), "single-page groups have nothing to collapse");

        frame.mouseClicked(this.input, 5, 5, 0);

        assertEquals(List.of("\u25B6"), chevrons(frame));
    }

    @Test
    void aSearchOpensCollapsedGroupsAndTheirHeadersSelect() {
        this.collapseMode = RsoConfig.TabHeaderCollapseMode.MANUAL;
        this.collapsedGroups.add("alpha");
        TabFrame frame = frame(standardTabs(), 300);
        assertEquals(List.of("header Alpha@0", "header Beta@26"), describe(frame).subList(0, 2));

        this.store.searchActive = true;
        this.store.results.add(new SearchResultEntry("test:one", null, null));
        this.store.results.add(new SearchResultEntry("test:two", null, null));
        frame.refreshFromState();

        assertEquals(List.of("header Alpha@0", "tab One*@22", "tab Two@40"), describe(frame).subList(0, 3));
        assertEquals(List.of(), chevrons(frame));

        frame.mouseClicked(this.input, 5, 5, 0);

        assertEquals("test:one", this.selectedTab.get(), "the header selects its first match");
        assertEquals(Set.of("alpha"), this.collapsedGroups, "the search leaves the saved groups alone");
        assertEquals(0, this.groupChanges);
    }

    @Test
    void aRememberedTabLeavesItsCollapsedGroupClosedButMarked() {
        this.collapseMode = RsoConfig.TabHeaderCollapseMode.MANUAL;
        this.collapsedGroups.add("alpha");
        this.selectedTab.set("test:two");

        TabFrame frame = frame(standardTabs(), 300);

        assertEquals(List.of("header Alpha@0", "header Beta@26", "header Gamma@52", "page two"), describe(frame));
        assertEquals(Set.of("alpha"), this.collapsedGroups);
        assertEquals(0, this.groupChanges);
        Recorder draw = new Recorder();
        frame.render(draw, -1, -1, 0);
        assertTrue(draw.fills.contains("0,0,2,22#" + hex(THEME_A.theme)));
    }

    // ---- Tabs from option pages -------------------------------------------------------------

    @Test
    void optionPagesBecomeScrollablePageTabs() {
        OptionPage page = new OptionPage(OptionIdentifier.create("test", "video"), TextComponent.literal("Video"), List.of());

        Tab<ScrollableFrame> tab = Tab.builder().from(new GuiScreen() {}, ALPHA, page, new Holder<>(0), this.store);

        assertEquals("test:video", tab.key());
        assertEquals("Video", FONT.extractString(tab.getTitle()));
        assertSame(page, tab.getPage());
        assertTrue(tab.hasFrame());
        ScrollableFrame frame = tab.getFrameFunction().apply(new LayoutBounds(120, 0, 280, 300));
        assertEquals(new LayoutBounds(120, 0, 280, 300), frame.getDimensions());
    }

    @Test
    void tabKeysJoinModIdAndPath() {
        assertEquals("celeritas:general", Tab.key(OptionIdentifier.create("celeritas", "general")));
    }

    @Test
    void longHeaderNamesScrollBackAndForth() {
        // 30 pixels of overflow at 10 px/s: 1 s pause, 3 s out, 1 s pause, 3 s back.
        assertEquals(0, TabHeaderWidget.scrollOffset(30, 500));
        assertEquals(15, TabHeaderWidget.scrollOffset(30, 2_500), 1e-9);
        assertEquals(30, TabHeaderWidget.scrollOffset(30, 4_500));
        assertEquals(15, TabHeaderWidget.scrollOffset(30, 6_500), 1e-9);
        assertEquals(0, TabHeaderWidget.scrollOffset(30, 8_000 + 500));
    }

    @Test
    void longHeaderNamesAreClippedToTheHeader() {
        ModOptions longName = mod("long", "A very long mod name indeed", "1.0", THEME_A, null);
        var header = new TabHeaderWidget(new LayoutBounds(0, 0, 100, 22), longName);
        Recorder draw = new Recorder();

        header.render(draw, -1, -1, 0);

        // Header clip, then the name's own clip: x 5 to 100 - 2, one line high.
        assertEquals(List.of("on 0,0,100,22", "on 5,2,98,11", "off", "off"), draw.scissors);
        assertFalse(header.isActive(), "a header without an action is not focusable");
        assertNull(header.nextFocusPath(new FocusNavigationEvent.TabNavigation(true)));
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private List<Tab<?>> standardTabs() {
        List<Tab<?>> tabs = new ArrayList<>();
        tabs.add(pageTab("one", "One", ALPHA));
        tabs.add(pageTab("two", "Two", ALPHA));
        tabs.add(pageTab("three", "Three", BETA));
        tabs.add(actionTab());
        return tabs;
    }

    private Tab<TestPage> pageTab(String id, String title, ModOptions mod) {
        return new Tab<>(OptionIdentifier.create("test", id), mod, TextComponent.literal(title), null, null, dim -> {
            var page = new TestPage(dim, id);
            this.pages.computeIfAbsent(id, ignored -> new ArrayList<>()).add(page);
            return page;
        });
    }

    private Tab<?> actionTab() {
        BooleanSupplier hook = () -> {
            this.shaderClicks++;
            return this.shaderSelects;
        };
        return new Tab<AbstractFrame>(OptionIdentifier.create("test", "shaders"), GAMMA, TextComponent.literal("Shaders"), null, hook, null);
    }

    private TabFrame frame(List<Tab<?>> tabs, int height) {
        return TabFrame.createBuilder()
            .setDimension(new LayoutBounds(0, 0, 400, height))
            .addTabs(list -> list.addAll(tabs))
            .onSetTab(() -> this.tabChanges++)
            .setTabRailSelectedTab(this.selectedTab)
            .setTabRailScrollBarOffset(this.railOffset)
            .setScrollSelectedTabIntoView(this.scrollIntoView)
            .setManuallyCollapsedTabGroups(this.collapsedGroups)
            .setOnTabGroupsChanged(() -> this.groupChanges++)
            .setOptionStateStore(this.store)
            .build();
    }

    private TestPage page(String id) {
        return this.pages.get(id).get(0);
    }

    private static Tab<?> tab(TabFrame frame, String id) {
        return frame.getTabs().stream().filter(tab -> tab.key().equals("test:" + id)).findFirst().orElseThrow();
    }

    private static TabButtonWidget button(TabFrame frame, String id) {
        for (GuiEventListener child : frame.children()) {
            if (child instanceof TabButtonWidget button && button.tab().key().equals("test:" + id)) {
                return button;
            }
        }
        throw new AssertionError("no tab button " + id);
    }

    private static List<String> describe(TabFrame frame) {
        List<String> children = new ArrayList<>();
        for (GuiEventListener child : frame.children()) {
            if (child instanceof TabHeaderWidget header) {
                Recorder draw = new Recorder();
                header.render(draw, -1000, -1000, 0);
                String name = draw.strings.get(0);
                children.add("header " + name.substring(0, name.indexOf('@')) + "@" + header.getY());
            } else if (child instanceof TabButtonWidget button) {
                children.add("tab " + FONT.extractString(button.tab().getTitle()) + (button.isSelected() ? "*" : "") + "@" + button.getY());
            } else if (child instanceof TestPage page) {
                children.add("page " + page.id);
            } else if (child instanceof ScrollBarWidget) {
                children.add("scrollbar");
            } else {
                children.add(child.getClass().getSimpleName());
            }
        }
        return children;
    }

    private static List<String> chevrons(TabFrame frame) {
        List<String> chevrons = new ArrayList<>();
        for (GuiEventListener child : frame.children()) {
            if (child instanceof TabHeaderWidget header) {
                Recorder draw = new Recorder();
                header.render(draw, -1000, -1000, 0);
                for (String string : draw.strings) {
                    String text = string.substring(0, string.indexOf('@'));
                    if (text.equals("\u25B6") || text.equals("\u25BC")) {
                        chevrons.add(text);
                    }
                }
            }
        }
        return chevrons;
    }

    private static ModOptions mod(String id, String name, String version, GuiTheme theme, @Nullable String icon) {
        return new ModOptions(id, TextComponent.literal(name), version, theme, icon, false, List.of());
    }

    private static String hex(int color) {
        return String.format("%08X", color);
    }

    private static final class TestPage extends AbstractFrame {

        final String id;
        int renders;

        TestPage(LayoutBounds dim, String id) {
            super(dim, null, false, ALPHA);
            this.id = id;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            this.renders++;
        }

    }

    private static final class Store implements OptionStateStore {

        final Map<OptionIdentifier<?>, OptionUiState> uiStates = new HashMap<>();
        final Map<OptionIdentifier<?>, OptionLayoutState> layoutStates = new HashMap<>();
        final List<SearchResultEntry> results = new ArrayList<>();
        final Set<OptionIdentifier<?>> collapsed = new HashSet<>();
        boolean searchActive;

        @Override
        public OptionUiState optionUiState(OptionIdentifier<?> id) {
            return this.uiStates.computeIfAbsent(id, ignored -> new OptionUiState());
        }

        @Override
        public OptionLayoutState optionLayoutState(OptionIdentifier<?> id) {
            return this.layoutStates.computeIfAbsent(id, ignored -> new OptionLayoutState());
        }

        @Override
        public boolean searchActive() {
            return this.searchActive;
        }

        @Override
        public List<SearchResultEntry> searchResults() {
            return this.results;
        }

        @Override
        public Set<OptionIdentifier<?>> collapsedOptionGroups() {
            return this.collapsed;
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
        final List<Integer> colors = new ArrayList<>();
        final List<String> fills = new ArrayList<>();
        final List<String> scissors = new ArrayList<>();
        final List<String> blits = new ArrayList<>();

        int colorOf(String string) {
            int index = this.strings.indexOf(string);
            assertTrue(index >= 0, () -> string + " not in " + this.strings);
            return this.colors.get(index);
        }

        @Override
        public void fill(int x1, int y1, int x2, int y2, int color) {
            this.fills.add(x1 + "," + y1 + "," + x2 + "," + y2 + "#" + hex(color));
        }

        @Override
        public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
            this.strings.add(FONT.extractString(str) + "@" + x + "," + y + (shadow ? " shadow" : ""));
            this.colors.add(color);
            return x + FONT.getStringWidth(str);
        }

        @Override
        public void blitTinted(String icon, int x, int y, int width, int height, int argb) {
            this.blits.add(icon + "@" + x + "," + y + " " + width + "x" + height + " #" + hex(argb));
        }

        @Override
        public void blitWholeImage(String icon, int x, int y, int width, int height) {
            throw new AssertionError("icons must be drawn through TintedBlit");
        }

        @Override
        public void pushMatrix() {}

        @Override
        public void translate(double x, double y, double z) {}

        @Override
        public void popMatrix() {}

        @Override
        public void enableScissor(int x1, int y1, int x2, int y2) {
            this.scissors.add("on " + x1 + "," + y1 + "," + x2 + "," + y2);
        }

        @Override
        public void disableScissor() {
            this.scissors.add("off");
        }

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
