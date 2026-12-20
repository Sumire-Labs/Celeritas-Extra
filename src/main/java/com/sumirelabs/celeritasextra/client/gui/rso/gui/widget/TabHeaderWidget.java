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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/widget/TabHeaderWidget.java.
 * Celeritas: the mod name is a TextComponent, the scroll clock is System.nanoTime (as Minecraft's Util.getMillis), and narration and cursor shapes are dropped.
 * Celeritas Extra: a header that opens and collapses its group by hand shows a chevron at its right edge, as option group
 * headings do.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.widget;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.IconRenderer;

public class TabHeaderWidget extends BaseWidget {

    // tweak these to taste
    private static final float SCROLL_SPEED_PX_PER_SEC = 10f;
    private static final int TEXT_PADDING_RIGHT = 2;
    private static final long DWELL_MS = 1000;
    private static final int HEADER_BACKGROUND = 0xBE000000;
    private static final int HEADER_BACKGROUND_HOVERED = 0xE0000000;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int SECONDARY_TEXT_COLOR = 0xFFAAAAAA;
    private static final int TEXT_X = 5;
    private static final int ICON_SPACING = 4;
    private static final String CHEVRON_COLLAPSED = "\u25B6";
    private static final String CHEVRON_EXPANDED = "\u25BC";
    private static final int CHEVRON_GAP = 4;
    private static final int CHEVRON_PADDING_RIGHT = 4;

    private final ModOptions modOptions;
    private final @Nullable Runnable action;
    private boolean selected;
    private boolean collapsible;
    private boolean collapsed;

    public TabHeaderWidget(LayoutBounds dim, ModOptions modOptions) {
        this(dim, modOptions, null, false);
    }

    public TabHeaderWidget(LayoutBounds dim, ModOptions modOptions, @Nullable Runnable action, boolean selected) {
        super(dim);
        this.modOptions = modOptions;
        this.action = action;
        this.selected = selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    /** Shows a chevron for {@code collapsed} when clicking this header opens and collapses its group. */
    public void setCollapsible(boolean collapsible, boolean collapsed) {
        this.collapsible = collapsible;
        this.collapsed = collapsed;
    }

    /** The room a collapse chevron takes at a header's right edge, including the gap before the name. */
    public static int collapseChevronWidth(FontMetricsProvider font) {
        return Math.max(font.getStringWidth(CHEVRON_COLLAPSED), font.getStringWidth(CHEVRON_EXPANDED)) + CHEVRON_GAP + CHEVRON_PADDING_RIGHT;
    }

    public void applyScissor(DrawContext context, int x, int y, int width, int height, Runnable action) {
        context.enableScissor(x, y, x + width, y + height);
        action.run();
        context.disableScissor();
    }

    private void drawScrollingString(DrawContext context, TextComponent text, int x, int y, int color, int availableWidth) {
        if (availableWidth <= 0 || text == null || this.font.extractString(text).isEmpty()) return;

        int textWidth = this.font.getStringWidth(text);
        int lineHeight = this.font.lineHeight();

        if (textWidth <= availableWidth) {
            context.drawString(text, x, y, color, false);
            return;
        }

        int overflow = textWidth - availableWidth;

        if (RsoConfig.config().isReducedMotion()) {
            this.applyScissor(context, x, y, availableWidth, lineHeight, () -> context.drawString(text, x, y, color, false));
            return;
        }

        double offset = scrollOffset(overflow, System.nanoTime() / 1_000_000L);

        this.applyScissor(context, x, y, availableWidth, lineHeight, () -> context.drawString(text, (int) (x - offset), y, color, false));
    }

    /** How far text that overflows by {@code overflow} pixels has scrolled at {@code nowMs}, in [0, overflow]. */
    public static double scrollOffset(int overflow, long nowMs) {
        // Duration (in ms) to traverse overflow pixels at the chosen speed
        double speedPxPerMs = SCROLL_SPEED_PX_PER_SEC / 1000.0;
        long travelMs = Math.max(1L, (long) Math.ceil(overflow / speedPxPerMs));

        // Full cycle: dwell(start) + forward + dwell(end) + back
        long cycleMs = DWELL_MS + travelMs + DWELL_MS + travelMs;

        long t = nowMs % cycleMs;

        if (t < DWELL_MS) {
            // pause at start
            return 0.0;
        } else if (t < DWELL_MS + travelMs) {
            // scroll forward 0 -> overflow
            long tt = t - DWELL_MS;
            return Math.min(overflow, tt * speedPxPerMs);
        } else if (t < DWELL_MS + travelMs + DWELL_MS) {
            // pause at end
            return overflow;
        } else {
            // scroll back overflow -> 0
            long tt = t - (DWELL_MS + travelMs + DWELL_MS);
            return Math.max(0.0, overflow - tt * speedPxPerMs);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.hovered = this.action != null && this.isMouseOver(mouseX, mouseY);
        this.applyScissor(context, this.getX(), this.getY(), this.getWidth(), this.getHeight(), () -> {
            int primaryTextColor = this.primaryTextColor();
            int secondaryTextColor = this.secondaryTextColor();
            this.drawRect(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), this.hovered ? HEADER_BACKGROUND_HOVERED : HEADER_BACKGROUND);
            if (this.selected) {
                this.drawRect(context, this.getX(), this.getY(), this.getX() + 2, this.getLimitY(), this.accentColor());
            }
            int xOffset;
            if (!RsoConfig.config().isTabHeaderIcons() || this.modOptions.icon() == null) {
                xOffset = TEXT_X;
            } else {
                xOffset = IconRenderer.renderIconWithSpacing(context, this.modOptions.icon(), primaryTextColor, this.modOptions.iconMonochrome(), this.getX(), this.getY(), this.getHeight(), ICON_SPACING);
            }

            int textX = this.getX() + xOffset;
            int available = (this.getX() + this.getWidth()) - textX - (this.collapsible ? collapseChevronWidth(this.font) : TEXT_PADDING_RIGHT);

            if (RsoConfig.config().isTabHeaderVersionLabels()) {
                this.drawScrollingString(context, this.modOptions.name(), textX, this.getY() + 2, primaryTextColor, available);
                this.drawScrollingString(context, TextComponent.literal(this.modOptions.version()), textX, this.getY() + 12, secondaryTextColor, available);
            } else {
                int centeredY = this.getY() + Math.ceilDiv(this.getHeight() - this.font.lineHeight(), 2);
                this.drawScrollingString(context, this.modOptions.name(), textX, centeredY, primaryTextColor, available);
            }

            if (this.collapsible) {
                String chevron = this.collapsed ? CHEVRON_COLLAPSED : CHEVRON_EXPANDED;
                int chevronX = this.getLimitX() - CHEVRON_PADDING_RIGHT - this.font.getStringWidth(chevron);
                int chevronY = this.getY() + Math.ceilDiv(this.getHeight() - this.font.lineHeight(), 2);
                context.drawString(TextComponent.literal(chevron), chevronX, chevronY, secondaryTextColor, false);
            }

            if (this.shouldRenderFocusBorder()) {
                this.drawBorder(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), GuiThemes.OPTION_FOCUS_BORDER);
            }
        });
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        if (this.action != null && button == 0 && this.isMouseOver(mouseX, mouseY)) {
            this.action.run();
            this.playClickSound(context);
            return true;
        }

        return false;
    }

    @Override
    public boolean keyPressed(InteractionContext context, KeyInput input) {
        if (this.action != null && this.isFocused() && input.isSelection()) {
            this.action.run();
            this.playClickSound(context);
            return true;
        }

        return false;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent navigation) {
        if (this.action == null || this.isFocused()) {
            return null;
        }

        return ComponentPath.leaf(this);
    }

    @Override
    public boolean isActive() {
        return this.action != null;
    }

    private boolean useThemedText() {
        return RsoConfig.config().isColorThemes() && RsoConfig.config().isThemedHeadersAndLabels();
    }

    private GuiTheme theme() {
        return this.modOptions.theme();
    }

    private int primaryTextColor() {
        return this.useThemedText() ? this.theme().themeLighter : TEXT_COLOR;
    }

    private int secondaryTextColor() {
        return this.useThemedText() ? this.theme().themeDarker : SECONDARY_TEXT_COLOR;
    }

    private int accentColor() {
        return this.useThemedText() ? this.theme().theme : TEXT_COLOR;
    }

}
