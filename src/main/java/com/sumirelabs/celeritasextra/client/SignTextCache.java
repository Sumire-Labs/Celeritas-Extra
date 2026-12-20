/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import java.util.Arrays;
import java.util.List;

import net.minecraft.util.text.ITextComponent;

/**
 * Per-sign memo of the text vanilla prepares on every frame: the split of each line, its formatted string and
 * its width. A line is recomputed when its component is replaced, when the font or its Unicode mode changes, and
 * after a resource reload. Render thread only.
 */
public final class SignTextCache {

    /** Implemented by signs so the cache lives and dies with the block entity. */
    public interface Holder {

        SignTextCache celeritasExtra$signTextCache();

    }

    private static int generation;

    private final ITextComponent[] sources;
    private final List<?>[] splits;
    private final String[] formatted;
    private final int[] widths;
    private Object font;
    private boolean unicode;
    private int cachedGeneration;

    public SignTextCache(int lines) {
        sources = new ITextComponent[lines];
        splits = new List<?>[lines];
        formatted = new String[lines];
        widths = new int[lines];
        Arrays.fill(widths, -1);
        cachedGeneration = generation;
    }

    /** Glyph widths may have changed with the reloaded resources. */
    public static void invalidateAll() {
        generation++;
    }

    /** Forgets every line when the font, its Unicode mode or the loaded resources changed. */
    public void validate(Object font, boolean unicode) {
        if (font == this.font && unicode == this.unicode && cachedGeneration == generation)
            return;
        Arrays.fill(sources, null);
        Arrays.fill(splits, null);
        Arrays.fill(formatted, null);
        Arrays.fill(widths, -1);
        this.font = font;
        this.unicode = unicode;
        cachedGeneration = generation;
    }

    /** The line that holds exactly this component, or -1. */
    public static int lineOf(ITextComponent[] lines, ITextComponent source) {
        for (int i = 0; i < lines.length; i++) {
            if (lines[i] == source)
                return i;
        }
        return -1;
    }

    /** The split computed earlier for this exact component on this line, or null. */
    @SuppressWarnings("unchecked")
    public List<ITextComponent> split(int line, ITextComponent source) {
        return inRange(line) && sources[line] == source ? (List<ITextComponent>) splits[line] : null;
    }

    public void putSplit(int line, ITextComponent source, List<ITextComponent> split) {
        if (!inRange(line))
            return;
        sources[line] = source;
        splits[line] = split;
        formatted[line] = null;
        widths[line] = -1;
    }

    /** The line whose cached split starts with exactly this component, or -1. */
    public int lineOfFirst(ITextComponent component) {
        for (int i = 0; i < splits.length; i++) {
            var split = splits[i];
            if (split != null && !split.isEmpty() && split.get(0) == component)
                return i;
        }
        return -1;
    }

    public String formatted(int line) {
        return inRange(line) ? formatted[line] : null;
    }

    public void putFormatted(int line, String text) {
        if (inRange(line))
            formatted[line] = text;
    }

    /** The line whose cached formatted string is exactly this instance, or -1. */
    public int lineOfFormatted(String text) {
        if (text == null)
            return -1;
        for (int i = 0; i < formatted.length; i++) {
            if (formatted[i] == text)
                return i;
        }
        return -1;
    }

    /** The cached width of the line, or -1. */
    public int width(int line) {
        return inRange(line) ? widths[line] : -1;
    }

    public void putWidth(int line, int width) {
        if (inRange(line))
            widths[line] = width;
    }

    private boolean inRange(int line) {
        return line >= 0 && line < sources.length;
    }

}
