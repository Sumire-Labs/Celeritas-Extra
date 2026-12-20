/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;
import org.taumc.celeritas.impl.gui.VintageDrawContext;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.client.gui.model.ActionTab;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptions;
import com.sumirelabs.celeritasextra.client.gui.model.ModOptionsAssembler;
import com.sumirelabs.celeritasextra.client.gui.model.OptionsHost;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.RsoVideoOptionsScreen;
import com.sumirelabs.celeritasextra.mixin.options_search.VideoOptionsControllerAccess;
import com.sumirelabs.celeritasextra.mixin.options_search.VideoOptionsScreenAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/**
 * Serves the RSO screen the options of a Celeritas video settings screen: the same pages, applied the way
 * Celeritas applies them, with Celeritas's flag side effects and extra tabs.
 */
public final class CeleritasOptionsHost implements OptionsHost {

    /** Celeritas files its own pages under Embeddium's mod id, which has no Forge mod of its own. */
    private static final Map<String, String> MOD_ID_ALIASES = Map.of("embeddium", "celeritas");

    private final GuiScreen celeritasScreen;
    private final VideoOptionsControllerAccess controller;
    private final List<OptionPage> pages;
    private final List<ActionTab> actionTabs;
    private final List<ModOptions> modOptions;

    private CeleritasOptionsHost(GuiScreen celeritasScreen, VideoOptionsControllerAccess controller) {
        this.celeritasScreen = celeritasScreen;
        this.controller = controller;
        this.pages = List.copyOf(controller.celeritasExtra$pages());
        this.actionTabs = collectActionTabs(controller);
        DrawContext context = new VintageDrawContext();
        this.modOptions = ModOptionsAssembler.assemble(this.pages, this.actionTabs, CeleritasOptionsHost::groupKey,
            configId -> header(configId, context));
    }

    /** Whether {@code screen} is a Celeritas video settings screen this host can read. */
    public static boolean canHost(@Nullable GuiScreen screen) {
        return (Object) screen instanceof VideoOptionsScreenAccess access
            && (Object) access.celeritasExtra$controller() instanceof VideoOptionsControllerAccess;
    }

    /** The RSO screen showing {@code screen}'s options, or {@code null} when {@code screen} cannot be hosted. */
    public static @Nullable RsoVideoOptionsScreen screenFor(GuiScreen screen) {
        if (!canHost(screen)) {
            return null;
        }
        VideoOptionsScreenAccess access = (VideoOptionsScreenAccess) (Object) screen;
        var controller = (VideoOptionsControllerAccess) (Object) access.celeritasExtra$controller();
        return new RsoVideoOptionsScreen(access.celeritasExtra$prevScreen(), new CeleritasOptionsHost(screen, controller));
    }

    @Override
    public List<ModOptions> modOptions() {
        return this.modOptions;
    }

    @Override
    public List<ActionTab> actionTabs() {
        return this.actionTabs;
    }

    @Override
    public Set<String> collapsedTabGroups() {
        return CeleritasExtraClientMod.options().extraSettings.collapsedTabGroups;
    }

    @Override
    public void saveCollapsedTabGroups() {
        CeleritasExtraClientMod.options().saveCollapsedTabGroups();
    }

    @Override
    public boolean anyOptionChanged() {
        return this.options().anyMatch(Option::hasChanged);
    }

    @Override
    public void applyAllOptions() {
        Set<OptionStorage<?>> dirtyStorages = new HashSet<>();
        EnumSet<OptionFlag> flags = EnumSet.noneOf(OptionFlag.class);

        this.options().forEach(option -> {
            if (!option.hasChanged()) {
                return;
            }
            option.applyChanges();
            flags.addAll(option.getFlags());
            dirtyStorages.add(option.getStorage());
        });

        for (OptionStorage<?> storage : dirtyStorages) {
            storage.save(flags);
        }
        this.controller.celeritasExtra$applyFlagSideEffects(Collections.unmodifiableSet(flags));

        // The GUI choice is itself an option: switching it off hands the screen back to Celeritas.
        if (!CeleritasExtraClientMod.options().extraSettings.useNewGui) {
            Minecraft.getMinecraft().displayGuiScreen(this.celeritasScreen);
        }
    }

    @Override
    public void resetAllOptions() {
        this.options().forEach(Option::reset);
    }

    private Stream<Option<?>> options() {
        return this.pages.stream().flatMap(page -> page.getOptions().stream());
    }

    /**
     * Celeritas's extra tabs that only run an action. Tabs that open a Celeritas frame are left out, as the RSO
     * screen cannot show those frames.
     */
    private static List<ActionTab> collectActionTabs(VideoOptionsControllerAccess controller) {
        Map<String, List<org.embeddedt.embeddium.impl.gui.frame.tab.Tab<?>>> extraTabs = new LinkedHashMap<>();
        controller.celeritasExtra$createExtraTabs(extraTabs);

        List<ActionTab> actionTabs = new ArrayList<>();
        extraTabs.forEach((modId, tabs) -> {
            for (var tab : tabs) {
                if (tab.frameFunction() != null) {
                    CeleritasExtraMod.LOGGER.warn("The RSO options screen cannot show Celeritas tab {}", tab.id());
                    continue;
                }
                Supplier<Boolean> onSelect = tab.onSelectFunction();
                actionTabs.add(new ActionTab(groupKey(modId), tab.id(), tab.title(),
                    () -> onSelect == null || Boolean.TRUE.equals(onSelect.get())));
            }
        });
        return List.copyOf(actionTabs);
    }

    static String groupKey(String modId) {
        String alias = MOD_ID_ALIASES.get(modId);
        return alias != null && !Loader.isModLoaded(modId) && Loader.isModLoaded(alias) ? alias : modId;
    }

    private static ModOptionsAssembler.ModHeader header(String configId, DrawContext context) {
        ModContainer container = Loader.instance().getIndexedModList().get(configId);
        String version = container == null ? "" : container.getDisplayVersion();
        return new ModOptionsAssembler.ModHeader(context.getFriendlyModName(configId), version,
            context.getModLogoPath(configId));
    }

}
