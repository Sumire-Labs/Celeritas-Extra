/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.FontMetricsProvider;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.util.Dim2i;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.ControlElement;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionStorage;

import com.sumirelabs.celeritasextra.client.gui.DefaultValueOption;
import com.sumirelabs.celeritasextra.client.gui.draw.TintedBlit;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionLayoutState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionUiState;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.SearchResultEntry;

/** Fakes shared by the option row and page tests: a fixed-width font, options, controls, state and a draw recorder. */
final class OptionTestFakes {

    private OptionTestFakes() {}

    /** Six pixels per character, nine-pixel lines; styled text measures as its inner text, translations as key(args). */
    static final FontMetricsProvider FONT = new FontMetricsProvider() {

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
                String key = translatable.keys().get(0);
                if (translatable.args().isEmpty()) {
                    return key;
                }
                List<String> args = new ArrayList<>();
                for (Object arg : translatable.args()) {
                    args.add(arg instanceof TextComponent text ? extractString(text) : String.valueOf(arg));
                }
                return key + "(" + String.join(", ", args) + ")";
            }
            return component.toString();
        }

        @Override
        public int lineHeight() {
            return 9;
        }

    };

    static class FakeOption<T> implements Option<T> {

        final TextComponent name;
        T value;
        T stored;
        boolean available = true;
        Control<T> control;
        OptionIdentifier<?> id;
        TextComponent tooltip = TextComponent.literal("");
        OptionImpact impact;

        FakeOption(String name, T value) {
            this.name = TextComponent.literal(name);
            this.value = value;
            this.stored = value;
        }

        @SuppressWarnings("unchecked")
        @Override
        public OptionIdentifier<T> getId() {
            return (OptionIdentifier<T>) this.id;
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
            return this.impact;
        }

        @Override
        public Control<T> getControl() {
            return this.control;
        }

        @Override
        public T getValue() {
            return this.value;
        }

        @Override
        public void setValue(T value) {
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
            return this.available;
        }

        @Override
        public boolean hasChanged() {
            return !Objects.equals(this.value, this.stored);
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

    static final class DefaultedOption<T> extends FakeOption<T> implements DefaultValueOption<T> {

        private final T defaultValue;

        DefaultedOption(String name, T value, T defaultValue) {
            super(name, value);
            this.defaultValue = defaultValue;
        }

        @Override
        public T getDefaultValue() {
            return this.defaultValue;
        }

    }

    static class RecordingControl implements Control<Integer> {

        private final Option<Integer> option;
        RecordingElement last;

        RecordingControl(Option<Integer> option) {
            this.option = option;
        }

        @Override
        public Option<Integer> getOption() {
            return this.option;
        }

        @Override
        public ControlElement<Integer> createElement(Dim2i dim) {
            this.last = new RecordingElement(this.option, dim);
            return this.last;
        }

        @Override
        public int getMaxWidth() {
            return 60;
        }

    }

    static final class RecordingElement extends ControlElement<Integer> {

        int clicks;
        int renders;

        RecordingElement(Option<Integer> option, Dim2i dim) {
            super(option, dim);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            this.renders++;
        }

        @Override
        public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
            if (!this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.clicks++;
            return true;
        }

    }

    static final class Store implements OptionStateStore {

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

    static final class Context implements InteractionContext {

        int clicks;
        boolean shift;
        private String clipboard = "";

        @Override
        public void playClickSound() {
            this.clicks++;
        }

        @Override
        public boolean isSpecialKeyDown(SpecialKey key) {
            return key == SpecialKey.SHIFT && this.shift;
        }

        @Override
        public String getClipboard() {
            return this.clipboard;
        }

        @Override
        public void setClipboard(String text) {
            this.clipboard = text;
        }

    }

    static final class Recorder implements DrawContext, TintedBlit.Target {

        final List<Integer> fillColors = new ArrayList<>();
        final List<String> strings = new ArrayList<>();
        final List<TextComponent> components = new ArrayList<>();
        final List<Integer> textColors = new ArrayList<>();
        final List<String> blits = new ArrayList<>();
        int matrixDepth;
        double z;

        int fillsWithColor(int color) {
            return (int) this.fillColors.stream().filter(c -> c == color).count();
        }

        @Override
        public void fill(int x1, int y1, int x2, int y2, int color) {
            this.fillColors.add(color);
        }

        @Override
        public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
            this.components.add(str);
            this.textColors.add(color);
            this.strings.add(FONT.extractString(str) + "@" + x + "," + y + (shadow ? " shadow" : "") + (this.z != 0 ? " z" + (int) this.z : ""));
            return x + FONT.getStringWidth(str);
        }

        @Override
        public void blitTinted(String icon, int x, int y, int width, int height, int argb) {
            this.blits.add(icon + "@" + x + "," + y + " #" + String.format("%08X", argb));
        }

        @Override
        public void blitWholeImage(String icon, int x, int y, int width, int height) {
            throw new AssertionError("icons must be drawn through TintedBlit");
        }

        @Override
        public void pushMatrix() {
            this.matrixDepth++;
        }

        @Override
        public void translate(double x, double y, double z) {
            this.z += z;
        }

        @Override
        public void popMatrix() {
            this.matrixDepth--;
            this.z = 0;
        }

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
