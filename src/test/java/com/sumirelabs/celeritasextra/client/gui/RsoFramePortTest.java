/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.draw.ScissorStackDrawContext;
import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenDirection;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.AbstractFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.BasicFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.ScrollableFrame;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.OptionRow;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.Holder;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.FlatButtonWidget;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.ScrollBarWidget;

import static org.junit.jupiter.api.Assertions.*;

class RsoFramePortTest {

    private static final FocusNavigationEvent TAB = new FocusNavigationEvent.TabNavigation(true);
    private static final FocusNavigationEvent SHIFT_TAB = new FocusNavigationEvent.TabNavigation(false);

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

    private final TestInteractionContext input = new TestInteractionContext() {};

    @BeforeEach
    void installFont() {
        BaseWidget.setFontMetrics(FONT);
    }

    @AfterEach
    void resetFont() {
        BaseWidget.setFontMetrics(null);
    }

    // ---- Tab navigation ---------------------------------------------------------------------

    @Test
    void tabWalksChildrenInOrderAndSkipsDisabledOnes() {
        var a = button(0, 0);
        var b = button(0, 30);
        var c = button(0, 60);
        b.setEnabled(false);
        var frame = frame(new LayoutBounds(0, 0, 100, 90), a, b, c);

        assertSame(a, focusNext(frame, TAB));
        assertSame(c, focusNext(frame, TAB));
        assertFalse(a.isFocused());
        assertNull(frame.nextFocusPath(TAB), "Tab past the last child leaves the container");

        assertSame(a, focusNext(frame, SHIFT_TAB));
        assertNull(frame.nextFocusPath(SHIFT_TAB));
    }

    @Test
    void shiftTabWithoutFocusStartsAtTheLastChild() {
        var a = button(0, 0);
        var b = button(0, 30);
        var frame = frame(new LayoutBounds(0, 0, 100, 60), a, b);

        assertSame(b, focusNext(frame, SHIFT_TAB));
    }

    @Test
    void tabOrderGroupsComeBeforeListOrder() {
        var late = new GroupedRow(new LayoutBounds(0, 0, 80, 20), 1);
        var early = new GroupedRow(new LayoutBounds(0, 30, 80, 20), 0);
        var frame = frame(new LayoutBounds(0, 0, 100, 60), late, early);

        assertSame(early, focusNext(frame, TAB));
        assertSame(late, focusNext(frame, TAB));
    }

    @Test
    void focusPathsDescendIntoNestedFramesAndCarryOnAfterThem() {
        var inner1 = button(0, 0);
        var inner2 = button(0, 30);
        var after = button(0, 70);
        var inner = frame(new LayoutBounds(0, 0, 100, 60), inner1, inner2);
        var outer = frame(new LayoutBounds(0, 0, 100, 100), inner, after);

        ComponentPath path = outer.nextFocusPath(TAB);
        assertInstanceOf(ComponentPath.Path.class, path);
        assertSame(outer, path.component());
        assertSame(inner1, path.leafComponent());
        path.applyFocus(true);
        assertSame(inner, outer.getFocused());
        assertSame(inner1, inner.getFocused());
        assertTrue(inner1.isFocused());

        assertSame(inner2, focusNext(outer, TAB));
        assertSame(after, focusNext(outer, TAB));
        assertFalse(inner2.isFocused(), "leaving the nested frame unfocuses its child");
        assertNull(inner.getFocused());

        ComponentPath current = outer.getCurrentFocusPath();
        assertNotNull(current);
        assertSame(after, current.leafComponent());
    }

    // ---- Arrow navigation -------------------------------------------------------------------

    @Test
    void arrowsMoveWithinRowsAndColumns() {
        var topLeft = button(0, 0);
        var topRight = button(50, 0);
        var bottomLeft = button(0, 30);
        var bottomRight = button(50, 30);
        var frame = frame(new LayoutBounds(0, 0, 100, 60), topLeft, topRight, bottomLeft, bottomRight);
        frame.setFocused(topLeft);

        assertSame(bottomLeft, arrowTarget(frame, ScreenDirection.DOWN));
        assertSame(topRight, arrowTarget(frame, ScreenDirection.RIGHT));
        assertNull(frame.nextFocusPath(arrow(ScreenDirection.UP)), "nothing lies above the top row");
        assertNull(frame.nextFocusPath(arrow(ScreenDirection.LEFT)));

        frame.setFocused(topRight);
        assertSame(bottomRight, arrowTarget(frame, ScreenDirection.DOWN));
        assertSame(topLeft, arrowTarget(frame, ScreenDirection.LEFT));
    }

    @Test
    void arrowWithoutFocusEntersFromTheOppositeEdge() {
        var topLeft = button(0, 0);
        var topRight = button(50, 0);
        var bottomLeft = button(0, 30);
        var frame = frame(new LayoutBounds(0, 0, 100, 60), topLeft, topRight, bottomLeft);

        assertSame(topLeft, arrowTarget(frame, ScreenDirection.DOWN));
        assertSame(bottomLeft, arrowTarget(frame, ScreenDirection.UP));
        assertSame(topRight, arrowTarget(frame, ScreenDirection.LEFT));
    }

    @Test
    void arrowFallsBackToTheNearestElementAhead() {
        var top = button(0, 0);
        var offsetBelow = button(60, 40);
        var farBelow = button(60, 90);
        var frame = frame(new LayoutBounds(0, 0, 160, 120), top, farBelow, offsetBelow);
        frame.setFocused(top);

        assertSame(offsetBelow, arrowTarget(frame, ScreenDirection.DOWN), "no column overlap, so the nearest element below wins");
    }

    // ---- Mouse routing ----------------------------------------------------------------------

    @Test
    void clickFocusesTheChildAndTheReleaseEndsTheDrag() {
        var presses = new int[1];
        var a = new FlatButtonWidget(new LayoutBounds(0, 0, 80, 20), TextComponent.literal("A"), () -> presses[0]++, true, false);
        var b = button(0, 30);
        var frame = frame(new LayoutBounds(0, 0, 100, 60), a, b);

        assertTrue(frame.mouseClicked(input, 5, 5, 0));
        assertEquals(1, presses[0]);
        assertSame(a, frame.getFocused());
        assertTrue(a.isFocused());
        assertTrue(frame.isDragging());

        frame.mouseReleased(input, 5, 5, 0);
        assertFalse(frame.isDragging());

        assertFalse(frame.mouseClicked(input, 90, 55, 0), "empty space is not handled");
        assertSame(a, frame.getFocused());
    }

    @Test
    void basicFrameRebuildDropsFocusOfRemovedChildren() {
        var a = button(0, 0);
        var b = button(0, 30);
        var children = new ArrayList<Supplier<GuiEventListener>>();
        children.add(() -> a);
        children.add(() -> b);
        var frame = new BasicFrame(new LayoutBounds(0, 0, 100, 60), null, false, children);
        frame.setFocused(b);

        children.remove(1);
        frame.buildFrame();
        assertNull(frame.getFocused());
        assertFalse(b.isFocused());
        assertEquals(List.of(a), frame.children());
    }

    // ---- Scrolling --------------------------------------------------------------------------

    @Test
    void scrollLayoutReservesRoomForTheVerticalBar() {
        var content = new ColumnFrame(new LayoutBounds(0, 0, 100, 200), 10);
        var scroll = scrollable(new LayoutBounds(0, 0, 110, 100), content, new Holder<>(0));

        assertEquals(0, content.getY());
        assertEquals(89, content.getWidth(), "content width shrinks by the bar and its gap");
        assertEquals(2, scroll.children().size());
        assertInstanceOf(ScrollBarWidget.class, scroll.children().getFirst());
        assertSame(content, scroll.children().get(1));
    }

    @Test
    void wheelScrollsContentAndOffsetSurvivesARebuild() {
        var offset = new Holder<>(0);
        var content = new ColumnFrame(new LayoutBounds(0, 0, 100, 200), 10);
        var scroll = scrollable(new LayoutBounds(0, 0, 110, 100), content, offset);

        assertTrue(scroll.mouseScrolled(input, 50, 50, 0, -1));
        assertEquals(-6, content.getY());
        assertEquals(6, offset.get());
        assertEquals(14, content.rows.get(1).getY());

        var rebuiltContent = new ColumnFrame(new LayoutBounds(0, 0, 100, 200), 10);
        scrollable(new LayoutBounds(0, 0, 110, 100), rebuiltContent, offset);
        assertEquals(-6, rebuiltContent.getY());

        assertFalse(scroll.mouseScrolled(input, 50, 150, 0, -1), "outside the viewport and the bar");
    }

    @Test
    void focusingARowOutsideTheViewportScrollsItIntoView() {
        var content = new ColumnFrame(new LayoutBounds(0, 0, 100, 200), 10);
        var scroll = scrollable(new LayoutBounds(0, 0, 110, 100), content, new Holder<>(0));
        var row = content.rows.get(8);

        assertTrue(scroll.focusOptionRow(row));
        assertSame(content, scroll.getFocused());
        assertSame(row, content.getFocused());
        assertEquals(80, row.getY(), "row 8 now ends at the viewport bottom");
        assertEquals(-80, content.getY());

        assertSame(content.rows.get(4), scroll.findFirstVisibleOptionRow());
        assertSame(content.rows.get(8), scroll.findLastVisibleOptionRow());
        assertSame(content.rows.getFirst(), scroll.findFirstOptionRow());
        assertSame(content.rows.getLast(), scroll.findLastOptionRow());

        assertTrue(scroll.focusOptionRow(content.rows.get(1)));
        assertEquals(0, content.rows.get(1).getY(), "scrolling up aligns the row with the viewport top");
    }

    @Test
    void tabIntoRowsBelowTheFoldScrolls() {
        var content = new ColumnFrame(new LayoutBounds(0, 0, 100, 200), 10);
        var scroll = scrollable(new LayoutBounds(0, 0, 110, 100), content, new Holder<>(0));

        assertInstanceOf(ScrollBarWidget.class, focusNext(scroll, TAB), "the scroll bar comes first, as upstream outside controller mode");
        GuiEventListener focused = null;
        for (int i = 0; i < 6; i++) {
            focused = focusNext(scroll, TAB);
        }
        assertSame(content.rows.get(5), focused);
        assertEquals(80, content.rows.get(5).getY(), "the newly focused row is scrolled up to the viewport bottom");
    }

    @Test
    void scrollShortcutsClampToTheContent() {
        var content = new ColumnFrame(new LayoutBounds(0, 0, 100, 200), 10);
        var scroll = scrollable(new LayoutBounds(0, 0, 110, 100), content, new Holder<>(0));

        assertFalse(scroll.scrollToStart(), "already at the start");
        assertTrue(scroll.scrollPage(1));
        assertEquals(-82, content.getY(), "a page is the viewport height minus one row");
        assertTrue(scroll.scrollToEnd());
        assertEquals(-100, content.getY());
        assertFalse(scroll.scrollPage(1));
        assertTrue(scroll.scrollToStart());
        assertEquals(0, content.getY());
    }

    @Test
    void shortContentHasNoScrollBar() {
        var content = new ColumnFrame(new LayoutBounds(0, 0, 100, 60), 3);
        var scroll = scrollable(new LayoutBounds(0, 0, 110, 100), content, new Holder<>(0));

        assertEquals(List.of(content), scroll.children());
        assertFalse(scroll.scrollToEnd());
        assertFalse(scroll.mouseScrolled(input, 50, 50, 0, -1));
        assertSame(content.rows.getLast(), scroll.findLastVisibleOptionRow());

        var draw = new ScissorRecorder();
        scroll.render(draw, 0, 0, 0);
        assertEquals(List.of(), draw.calls, "no clipping without scroll bars");
    }

    @Test
    void scrollingFrameClipsToItsViewportAndHoldsAreReleasedEverywhere() {
        var content = new ColumnFrame(new LayoutBounds(0, 0, 100, 200), 10);
        var scroll = scrollable(new LayoutBounds(0, 0, 110, 100), content, new Holder<>(0));

        var draw = new ScissorRecorder();
        scroll.render(draw, 0, 0, 0);
        assertEquals(List.of("enable 0,0,99,100", "disable"), draw.calls);

        scroll.releaseActionButtonLayoutHolds();
        assertTrue(content.rows.stream().allMatch(row -> row.released == 1));
    }

    // ---- Scissor stack ----------------------------------------------------------------------

    @Test
    void nestedScissorsIntersectAndRestoreTheOuterRegion() {
        var recorder = new ScissorRecorder();
        var draw = new ScissorStackDrawContext(recorder);

        draw.enableScissor(0, 0, 100, 100);
        draw.enableScissor(50, 50, 200, 200);
        draw.enableScissor(150, 150, 160, 160);
        draw.disableScissor();
        draw.disableScissor();
        draw.disableScissor();

        assertEquals(List.of(
            "enable 0,0,100,100",
            "enable 50,50,100,100",
            "enable 150,150,150,150",
            "enable 50,50,100,100",
            "enable 0,0,100,100",
            "disable"
        ), recorder.calls);
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private static FlatButtonWidget button(int x, int y) {
        return new FlatButtonWidget(new LayoutBounds(x, y, 40, 20), TextComponent.literal("B"), () -> {}, true, false);
    }

    private static BasicFrame frame(LayoutBounds dim, GuiEventListener... children) {
        var suppliers = new ArrayList<Supplier<GuiEventListener>>();
        for (GuiEventListener child : children) {
            suppliers.add(() -> child);
        }
        return new BasicFrame(dim, null, false, suppliers);
    }

    private static ScrollableFrame scrollable(LayoutBounds dim, AbstractFrame content, Holder<Integer> offset) {
        return new ScrollableFrame(dim, null, null, content, false, offset, new Holder<>(0));
    }

    private static FocusNavigationEvent arrow(ScreenDirection direction) {
        return new FocusNavigationEvent.ArrowNavigation(direction);
    }

    /** Moves focus as the screen will: unfocus the old path, focus the new one. */
    private static GuiEventListener focusNext(GuiEventListener root, FocusNavigationEvent event) {
        ComponentPath next = root.nextFocusPath(event);
        assertNotNull(next, "expected somewhere for focus to go");
        ComponentPath current = root.getCurrentFocusPath();
        if (current != null) {
            current.applyFocus(false);
        }
        next.applyFocus(true);
        return next.leafComponent();
    }

    private static GuiEventListener arrowTarget(GuiEventListener root, ScreenDirection direction) {
        ComponentPath next = root.nextFocusPath(arrow(direction));
        assertNotNull(next, "expected an element " + direction);
        return next.leafComponent();
    }

    /** A focusable row that only knows its bounds. */
    private static class TestRow extends BaseWidget implements OptionRow {

        int released;

        TestRow(LayoutBounds dim) {
            super(dim);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {}

        @Override
        public Option<?> getOption() {
            return null;
        }

        @Override
        public void releaseActionButtonLayoutHold() {
            this.released++;
        }

        @Override
        public boolean handleBackNavigation() {
            return false;
        }

        @Override
        public boolean undoFocusedActionButton(InteractionContext context) {
            return false;
        }

        @Override
        public void clearActionButtonFocus() {}

    }

    private static final class GroupedRow extends TestRow {

        private final int group;

        GroupedRow(LayoutBounds dim, int group) {
            super(dim);
            this.group = group;
        }

        @Override
        public int getTabOrderGroup() {
            return this.group;
        }

    }

    /** Stacks 20px rows from its own top edge, so moving the frame moves its rows as a page frame would. */
    private static final class ColumnFrame extends AbstractFrame {

        final List<TestRow> rows = new ArrayList<>();

        ColumnFrame(LayoutBounds dim, int count) {
            super(dim, null, false, null);
            for (int i = 0; i < count; i++) {
                this.rows.add(new TestRow(new LayoutBounds(dim.x(), dim.y() + i * 20, dim.width(), 20)));
            }
            this.buildFrame();
        }

        @Override
        public void buildFrame() {
            this.children.clear();
            for (int i = 0; i < this.rows.size(); i++) {
                TestRow row = this.rows.get(i);
                row.setDim(new LayoutBounds(this.getX(), this.getY() + i * 20, this.getWidth(), 20));
                this.children.add(row);
            }
            super.buildFrame();
        }

        @Override
        public void updateFrameDim(LayoutBounds dim) {
            this.setDim(dim);
            this.buildFrame();
        }

    }

    private static final class ScissorRecorder implements DrawContext {

        final List<String> calls = new ArrayList<>();

        @Override
        public void enableScissor(int x1, int y1, int x2, int y2) {
            this.calls.add("enable " + x1 + "," + y1 + "," + x2 + "," + y2);
        }

        @Override
        public void disableScissor() {
            this.calls.add("disable");
        }

        @Override
        public void fill(int x1, int y1, int x2, int y2, int color) {}

        @Override
        public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
            return x;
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
