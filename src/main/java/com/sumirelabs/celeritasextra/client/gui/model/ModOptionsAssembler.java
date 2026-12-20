/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;

/** Groups Celeritas option pages by the mod that added them, the way the RSO tab rail lists them. */
public final class ModOptionsAssembler {

    /**
     * Celeritas has no per-mod colours, so every group shares this theme: the selected-tab underline colour, with
     * a lighter shade halfway to white and a darker one at three quarters brightness.
     */
    public static final GuiTheme DEFAULT_THEME = new GuiTheme(0xFF94E4D3, 0xFFC9F1E9, 0xFF6FAB9E,
        GuiThemes.DEFAULT_BUTTON.bgHighlight, GuiThemes.DEFAULT_BUTTON.bgDefault, GuiThemes.DEFAULT_BUTTON.bgInactive);

    /** What a group's header shows. {@code icon} is a texture location, or {@code null} for none. */
    public record ModHeader(TextComponent name, String version, @Nullable String icon) {
    }

    private ModOptionsAssembler() {}

    /**
     * Builds one group per mod, in the order the mods' first pages appear, followed by groups that only hold
     * action tabs. Pages without options are left out, as Celeritas's own screen leaves them out.
     *
     * @param groupKey maps a page's mod id to its group's {@link ModOptions#configId()}
     * @param header   gives the header of a group, by its config id
     */
    public static List<ModOptions> assemble(List<OptionPage> pages, List<ActionTab> actionTabs,
        UnaryOperator<String> groupKey, Function<String, ModHeader> header) {
        Map<String, List<OptionPage>> grouped = new LinkedHashMap<>();
        for (OptionPage page : pages) {
            if (page.getOptions().isEmpty()) {
                continue;
            }
            grouped.computeIfAbsent(groupKey.apply(page.getId().getModId()), ignored -> new ArrayList<>()).add(page);
        }
        for (ActionTab tab : actionTabs) {
            grouped.computeIfAbsent(tab.configId(), ignored -> new ArrayList<>());
        }

        List<ModOptions> modOptions = new ArrayList<>(grouped.size());
        grouped.forEach((configId, groupPages) -> {
            ModHeader modHeader = header.apply(configId);
            modOptions.add(new ModOptions(configId, modHeader.name(), modHeader.version(), DEFAULT_THEME,
                modHeader.icon(), false, groupPages));
        });
        return List.copyOf(modOptions);
    }

}
