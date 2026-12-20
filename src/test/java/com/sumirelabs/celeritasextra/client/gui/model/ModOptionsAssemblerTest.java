/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.junit.jupiter.api.Test;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;

import static org.junit.jupiter.api.Assertions.*;

class ModOptionsAssemblerTest {

    private static final UnaryOperator<String> SAME = UnaryOperator.identity();

    @Test
    void groupsPagesByModInTheOrderModsFirstAppear() {
        OptionPage video = page("alpha", "video", 1);
        OptionPage extra = page("beta", "extra", 1);
        OptionPage more = page("alpha", "more", 2);

        List<ModOptions> mods = ModOptionsAssembler.assemble(List.of(video, extra, more), List.of(), SAME, ModOptionsAssemblerTest::header);

        assertEquals(List.of("alpha", "beta"), mods.stream().map(ModOptions::configId).toList());
        assertEquals(List.of(video, more), mods.get(0).pages());
        assertEquals(List.of(extra), mods.get(1).pages());
    }

    @Test
    void pagesWithoutOptionsAreLeftOut() {
        OptionPage video = page("alpha", "video", 1);
        OptionPage empty = page("alpha", "empty", 0);
        OptionPage onlyEmpty = page("beta", "empty", 0);

        List<ModOptions> mods = ModOptionsAssembler.assemble(List.of(video, empty, onlyEmpty), List.of(), SAME, ModOptionsAssemblerTest::header);

        assertEquals(1, mods.size());
        assertEquals(List.of(video), mods.get(0).pages());
    }

    @Test
    void groupsWithOnlyActionTabsFollowTheOthers() {
        OptionPage video = page("alpha", "video", 1);
        ActionTab shaders = new ActionTab("gamma", OptionIdentifier.create("gamma", "shaders"), TextComponent.literal("Shaders"), () -> false);
        ActionTab alphaAction = new ActionTab("alpha", OptionIdentifier.create("alpha", "action"), TextComponent.literal("Action"), () -> false);

        List<ModOptions> mods = ModOptionsAssembler.assemble(List.of(video), List.of(shaders, alphaAction), SAME, ModOptionsAssemblerTest::header);

        assertEquals(List.of("alpha", "gamma"), mods.stream().map(ModOptions::configId).toList());
        assertEquals(List.of(), mods.get(1).pages());
    }

    @Test
    void theGroupKeyMergesModIds() {
        OptionPage general = page("embeddium", "general", 1);
        ActionTab shaders = new ActionTab("celeritas", OptionIdentifier.create("celeritas", "shader_packs"), TextComponent.literal("Shaders"), () -> false);
        Map<String, String> aliases = Map.of("embeddium", "celeritas");

        List<ModOptions> mods = ModOptionsAssembler.assemble(List.of(general), List.of(shaders), id -> aliases.getOrDefault(id, id), ModOptionsAssemblerTest::header);

        assertEquals(1, mods.size());
        assertEquals("celeritas", mods.get(0).configId());
        assertEquals(List.of(general), mods.get(0).pages());
    }

    @Test
    void headersComeFromTheLookupAndEveryGroupSharesTheTheme() {
        List<ModOptions> mods = ModOptionsAssembler.assemble(List.of(page("alpha", "video", 1)), List.of(), SAME, ModOptionsAssemblerTest::header);

        ModOptions alpha = mods.get(0);
        assertEquals("Mod alpha", ((TextComponent.Literal) alpha.name()).text());
        assertEquals("1.2.3", alpha.version());
        assertEquals("alpha:logo.png", alpha.icon());
        assertFalse(alpha.iconMonochrome());
        assertSame(ModOptionsAssembler.DEFAULT_THEME, alpha.theme());
    }

    private static ModOptionsAssembler.ModHeader header(String configId) {
        return new ModOptionsAssembler.ModHeader(TextComponent.literal("Mod " + configId), "1.2.3", configId + ":logo.png");
    }

    private static OptionPage page(String mod, String path, int options) {
        var builder = new OptionGroup.Builder();
        for (int i = 0; i < options; i++) {
            builder.add(new Stub(mod + "/" + path + "/" + i));
        }
        return new OptionPage(OptionIdentifier.create(mod, path), TextComponent.literal(path), List.of(builder.build()));
    }

    private record Stub(String name) implements Option<Boolean> {

        @Override
        public OptionIdentifier<Boolean> getId() {
            return null;
        }

        @Override
        public TextComponent getName() {
            return TextComponent.literal(this.name);
        }

        @Override
        public TextComponent getTooltip() {
            return TextComponent.literal("");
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

}
