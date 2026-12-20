/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

import static org.junit.jupiter.api.Assertions.*;

class SignTextCacheTest {

    private final Object font = new Object();

    private static SignTextCache filled(Object font, ITextComponent source, List<ITextComponent> split) {
        var cache = new SignTextCache(4);
        cache.validate(font, false);
        cache.putSplit(1, source, split);
        cache.putFormatted(1, "§rText§r");
        cache.putWidth(1, 42);
        return cache;
    }

    @Test
    void reusesEveryStepForTheSameComponent() {
        var source = new TextComponentString("Text");
        List<ITextComponent> split = List.of(new TextComponentString("Text"));
        var cache = filled(font, source, split);
        cache.validate(font, false);
        assertSame(split, cache.split(1, source));
        assertEquals(1, cache.lineOfFirst(split.get(0)));
        String formatted = cache.formatted(1);
        assertEquals(1, cache.lineOfFormatted(formatted));
        assertEquals(42, cache.width(1));
    }

    @Test
    void aReplacedComponentIsRecomputed() {
        var source = new TextComponentString("Text");
        var cache = filled(font, source, List.of(new TextComponentString("Text")));
        assertNull(cache.split(1, new TextComponentString("Text")));
        assertNull(cache.split(0, source));
        List<ITextComponent> replaced = List.of(new TextComponentString("New"));
        var newSource = new TextComponentString("New");
        cache.putSplit(1, newSource, replaced);
        assertSame(replaced, cache.split(1, newSource));
        assertNull(cache.formatted(1));
        assertEquals(-1, cache.width(1));
    }

    @Test
    void matchesFormattedStringsByIdentityOnly() {
        var cache = filled(font, new TextComponentString("Text"), List.of(new TextComponentString("Text")));
        // The edited line is decorated into a new string, which must be measured normally.
        assertEquals(-1, cache.lineOfFormatted(new String("§rText§r")));
        assertEquals(-1, cache.lineOfFormatted(null));
    }

    @Test
    void aFontChangeOrReloadForgetsEveryLine() {
        var source = new TextComponentString("Text");
        var split = List.<ITextComponent>of(new TextComponentString("Text"));
        var cache = filled(font, source, split);
        cache.validate(new Object(), false);
        assertNull(cache.split(1, source));

        cache = filled(font, source, split);
        cache.validate(font, true);
        assertNull(cache.split(1, source));

        cache = filled(font, source, split);
        SignTextCache.invalidateAll();
        cache.validate(font, false);
        assertNull(cache.split(1, source));
        assertEquals(-1, cache.width(1));
    }

    @Test
    void findsLinesByIdentity() {
        var lines = new ITextComponent[]{new TextComponentString("a"), new TextComponentString("a")};
        assertEquals(1, SignTextCache.lineOf(lines, lines[1]));
        assertEquals(-1, SignTextCache.lineOf(lines, new TextComponentString("a")));
        var cache = new SignTextCache(4);
        cache.putSplit(-1, lines[0], List.of());
        cache.putSplit(4, lines[0], List.of());
        assertEquals(-1, cache.lineOfFirst(lines[0]));
    }

}
