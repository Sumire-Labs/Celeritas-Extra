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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/OptionTooltipController.java.
 * Celeritas tooltips: lines are TextComponents split by the DrawContext, the box is lifted to z 90 like Celeritas's own tooltip, and options added to another mod's page say which mod added them, as Celeritas's tooltip does (vanilla options count as Celeritas's own there).
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.gui.framework.TextFormattingStyle;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.widget.BaseWidget;

final class OptionTooltipController {

    private static final int DEFAULT_TOOLTIP_BORDER_COLOR = 0xFF94E4D3;
    private static final int TEXT_PADDING = 3;
    private static final int BOX_PADDING = 3;
    private static final int LINE_HEIGHT = 12;
    private static final double TOOLTIP_Z = 90;

    private final LayoutBounds viewportBounds;
    private final OptionPage page;
    private final ModOptions modOptions;
    private final OptionStateStore optionStateStore;
    private final LongSupplier clock;
    private long targetStartTime;
    private @Nullable OptionRow targetElement;

    OptionTooltipController(LayoutBounds viewportBounds, OptionPage page, ModOptions modOptions, OptionStateStore optionStateStore) {
        this(viewportBounds, page, modOptions, optionStateStore, System::currentTimeMillis);
    }

    OptionTooltipController(LayoutBounds viewportBounds, OptionPage page, ModOptions modOptions, OptionStateStore optionStateStore, LongSupplier clock) {
        this.viewportBounds = viewportBounds;
        this.page = page;
        this.modOptions = modOptions;
        this.optionStateStore = optionStateStore;
        this.clock = clock;
    }

    void render(DrawContext context, List<OptionRow> optionRows, int mouseX, int mouseY) {
        OptionRow targetElement = this.findTargetOptionRow(optionRows, mouseX, mouseY);
        if (targetElement != null && this.targetElement == targetElement) {
            if (this.targetStartTime == 0) {
                this.targetStartTime = this.clock.getAsLong();
            }

            this.renderTooltip(context, targetElement);
        } else {
            this.targetStartTime = 0;
            this.targetElement = targetElement;
        }
    }

    private @Nullable OptionRow findTargetOptionRow(List<OptionRow> optionRows, int mouseX, int mouseY) {
        OptionRow hoveredElement = this.findHoveredOptionRow(optionRows, mouseX, mouseY);
        if (hoveredElement != null) {
            return hoveredElement;
        }

        OptionRow focusedElement = this.findFocusedOptionRow(optionRows);
        if (focusedElement != null) {
            return focusedElement;
        }

        return this.findSelectedSearchResultRow(optionRows);
    }

    private @Nullable OptionRow findHoveredOptionRow(List<OptionRow> optionRows, int mouseX, int mouseY) {
        if (!this.viewportBounds.contains(mouseX, mouseY)) {
            return null;
        }

        return optionRows.stream()
            .filter(this::isVisibleOptionRow)
            .filter(optionRow -> optionRow.isMouseOver(mouseX, mouseY))
            .findFirst()
            .orElse(null);
    }

    private @Nullable OptionRow findFocusedOptionRow(List<OptionRow> optionRows) {
        if (!BaseWidget.isKeyboardFocusVisible()) {
            return null;
        }

        return optionRows.stream()
            .filter(this::isVisibleOptionRow)
            .filter(OptionRow::isFocused)
            .findFirst()
            .orElse(null);
    }

    private @Nullable OptionRow findSelectedSearchResultRow(List<OptionRow> optionRows) {
        if (!this.optionStateStore.searchActive()) {
            return null;
        }

        return optionRows.stream()
            .filter(this::isVisibleOptionRow)
            .filter(this::isSelectedSearchResult)
            .findFirst()
            .orElse(null);
    }

    private boolean isSelectedSearchResult(OptionRow optionRow) {
        OptionIdentifier<?> id = CeleritasOptions.id(optionRow.getOption());
        return id != null && this.optionStateStore.optionUiState(id).isSelected();
    }

    private boolean isVisibleOptionRow(OptionRow optionRow) {
        return this.viewportBounds.overlaps(optionRow.getDimensions());
    }

    private void renderTooltip(DrawContext context, OptionRow element) {
        if (this.targetStartTime + RsoConfig.config().getTooltipDelayMs() > this.clock.getAsLong()) {
            return;
        }

        LayoutBounds dim = element.getDimensions();
        int boxWidth = dim.width();
        int boxY = dim.getLimitY();
        int boxX = dim.x();
        List<TextComponent> tooltip = this.buildTooltip(context, element.getOption(), boxWidth);

        if (tooltip.isEmpty()) {
            return;
        }

        int boxHeight = (tooltip.size() * LINE_HEIGHT) + BOX_PADDING;
        int boxYLimit = boxY + boxHeight;
        int boxYCutoff = this.viewportBounds.getLimitY();

        if (boxYLimit > boxYCutoff) {
            boxY -= boxHeight + dim.height();
        }

        if (boxY < 0) {
            boxY = dim.getLimitY();
        }

        context.pushMatrix();
        try {
            context.translate(0, 0, TOOLTIP_Z);
            context.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xE0000000);
            int borderColor = RsoConfig.config().isColorThemes() && RsoConfig.config().isThemedTooltipBorders()
                ? this.modOptions.theme().theme
                : DEFAULT_TOOLTIP_BORDER_COLOR;
            BaseWidget.border(context, boxX, boxY, boxX + boxWidth, boxY + boxHeight, borderColor);

            for (int i = 0; i < tooltip.size(); i++) {
                context.drawString(tooltip.get(i), boxX + TEXT_PADDING, boxY + TEXT_PADDING + (i * LINE_HEIGHT), 0xFFFFFFFF, true);
            }
        } finally {
            context.popMatrix();
        }
    }

    private List<TextComponent> buildTooltip(DrawContext context, Option<?> option, int boxWidth) {
        List<TextComponent> tooltip = new ArrayList<>();
        OptionIdentifier<?> id = CeleritasOptions.id(option);

        if (RsoConfig.config().isTooltipOptionIds() && id != null) {
            tooltip.add(TextComponent.literal(id.toString()).withStyle(TextFormattingStyle.GRAY));
            tooltip.add(TextComponent.literal(""));
        }

        tooltip.addAll(context.split(option.getTooltip(), boxWidth - (TEXT_PADDING * 2)));

        OptionImpact impact = option.getImpact();
        if (impact != null) {
            tooltip.add(TextComponent.translatable("sodium.options.performance_impact_string", impact.getLocalizedName()).withStyle(TextFormattingStyle.GRAY));
        }

        OptionIdentifier<?> pageId = this.page.getId();
        if (id != null && OptionIdentifier.isPresent(pageId) && !Objects.equals(tooltipModId(id.getModId()), tooltipModId(pageId.getModId()))) {
            tooltip.add(TextComponent.translatable("embeddium.options.added_by_mod_string",
                context.getFriendlyModName(id.getModId()).withStyle(TextFormattingStyle.WHITE)).withStyle(TextFormattingStyle.GRAY));
        }

        return tooltip;
    }

    // Vanilla options live on Celeritas's own pages, whose ids OptionIdentifier.create turns from embeddium into celeritas.
    private static @Nullable String tooltipModId(@Nullable String modId) {
        return "minecraft".equals(modId) || "embeddium".equals(modId) ? "celeritas" : modId;
    }

}
