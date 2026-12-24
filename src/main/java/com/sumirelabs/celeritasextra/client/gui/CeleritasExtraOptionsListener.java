/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.util.List;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.OptionGUIConstructionEvent;
import org.taumc.celeritas.api.OptionGroupConstructionEvent;
import org.taumc.celeritas.api.options.control.ControlValueFormatter;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.structure.*;
import org.taumc.celeritas.impl.compat.modernui.MuiGuiScaleHook;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.compat.scalingguis.ScalingGuisCompat;
import com.sumirelabs.celeritasextra.compat.window.WindowCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;

/**
 * Hooks into the Celeritas options GUI so Celeritas Extra can extend it.
 * <p>
 * Two construction events are handled:
 * - {@link OptionGUIConstructionEvent} adds the Celeritas Extra pages built by
 * {@link CeleritasExtraGameOptionPages}.
 * - {@link OptionGroupConstructionEvent} rewrites the vanilla WINDOW group,
 * swapping the plain Fullscreen and VSync boolean toggles for richer
 * three-way cycling controls, and connecting GUI Scale to ScalingGUIs.
 */
public class CeleritasExtraOptionsListener {

    private static final CeleritasExtraOptionsStorage celeritasExtraOpts = new CeleritasExtraOptionsStorage();

    /**
     * Registers every Celeritas Extra option page when the Celeritas options GUI is built.
     *
     * @param event the GUI construction event the pages are added to
     */
    public static void onCeleritasOptionsConstruct(OptionGUIConstructionEvent event) {
        CeleritasExtraMod.LOGGER.info("Registering Celeritas Extra options pages");

        var pages = CeleritasExtraGameOptionPages.registeredPages();
        pages.forEach(event::addPage);
        CeleritasExtraMod.LOGGER.info("Successfully registered {} Celeritas Extra option pages", pages.size());
    }

    /**
     * Replaces vanilla options in the WINDOW group:
     * - Fullscreen → 3-way Screen Mode on compatible desktop runtimes
     * - VSync → 3-way VSync (Off / On / Adaptive)
     * - GUI Scale → the same slider over ScalingGUIs' main scale, when that mod is installed
     */
    public static void onOptionGroupConstruct(OptionGroupConstructionEvent event) {
        if (!event.getId().matches(StandardOptions.Group.WINDOW)) {
            return;
        }

        List<Option<?>> options = event.getOptions();
        for (int i = 0; i < options.size(); i++) {
            Option<?> option = options.get(i);
            if (option.getId() == null)
                continue;

            if (option.getId().matches(StandardOptions.Option.FULLSCREEN)) {
                if (WindowModeSupport.canOfferBorderless()) {
                    options.set(i, createScreenModeOption());
                    CeleritasExtraMod.LOGGER.debug("Replaced Fullscreen option with screen mode control");
                }
            } else if (option.getId().matches(StandardOptions.Option.VSYNC)
                && WindowCompat.supportsAdaptiveVsync()) {
                // Without adaptive VSync the third mode would only snap back to On, so keep the plain toggle.
                options.set(i, createVSyncOption());
                CeleritasExtraMod.LOGGER.debug("Replaced VSync option with adaptive VSync control");
            } else if (option.getId().matches(StandardOptions.Option.GUI_SCALE)) {
                ScalingGuisCompat scalingGuis = ScalingGuisCompat.find();
                if (scalingGuis != null) {
                    options.set(i, createGuiScaleOption(option, scalingGuis));
                    CeleritasExtraMod.LOGGER.debug("Connected the GUI Scale option to ScalingGUIs");
                }
            }
        }
    }

    /**
     * Builds the replacement for the vanilla Fullscreen toggle: a three-way
     * cycling control over {@link CeleritasExtraGameOptions.ScreenMode} offering
     * windowed, borderless, and fullscreen modes.
     *
     * @return the configured screen-mode option
     */
    private static OptionImpl<CeleritasExtraGameOptions, CeleritasExtraGameOptions.ScreenMode> createScreenModeOption() {
        return OptionDefaults
            .register(OptionImpl.createBuilder(CeleritasExtraGameOptions.ScreenMode.class, celeritasExtraOpts)
                .setId(StandardOptions.Option.FULLSCREEN.cast())
                .setName(TextComponent.literal(Translations.format("sodium.extras.options.screen.title")))
                .setTooltip(TextComponent.literal(
                    Translations.format("sodium.extras.options.screen.desc")))
                .setControl(option -> new CyclingControl<>(option, CeleritasExtraGameOptions.ScreenMode.class,
                    new TextComponent[]{
                        TextComponent.literal(CeleritasExtraGameOptions.ScreenMode.WINDOWED.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.ScreenMode.BORDERLESS.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.ScreenMode.FULLSCREEN.getLocalizedName())
                    }))
                .setBinding(CeleritasExtraGameOptions.ScreenMode::apply,
                    CeleritasExtraGameOptions.ScreenMode::getCurrent)
                .build(), CeleritasExtraGameOptions.ScreenMode.WINDOWED);
    }

    /**
     * Builds the replacement for the GUI Scale slider while ScalingGUIs is installed.
     *
     * @param original    the renderer's option, whose storage, name, and tooltip are kept
     * @param scalingGuis the scales that ScalingGUIs applies
     * @return the configured GUI scale option
     */
    @SuppressWarnings("unchecked")
    private static OptionImpl<GameSettings, Integer> createGuiScaleOption(Option<?> original,
        ScalingGuisCompat scalingGuis) {
        return OptionImpl.createBuilder(int.class, (OptionStorage<GameSettings>) original.getStorage())
            .setId(StandardOptions.Option.GUI_SCALE.cast())
            .setName(original.getName())
            .setTooltip(original.getTooltip())
            .setControl(option -> new SliderControl(option, 0, MuiGuiScaleHook.getMaxGuiScale(), 1,
                ControlValueFormatter.guiScale()))
            .setBinding((settings, scale) -> {
                // Resizing reopens the screen, where ScalingGUIs applies its own scale, so change that one first.
                scalingGuis.setMainScale(scale);
                settings.guiScale = scale;
                Minecraft mc = Minecraft.getMinecraft();
                mc.resize(mc.displayWidth, mc.displayHeight);
            }, settings -> scalingGuis.mainScale())
            .build();
    }

    /**
     * Builds the replacement for the vanilla VSync toggle: a three-way cycling
     * control over {@link CeleritasExtraGameOptions.VerticalSyncOption} offering
     * off, on, and adaptive modes.
     *
     * @return the configured vertical-sync option
     */
    private static OptionImpl<CeleritasExtraGameOptions, CeleritasExtraGameOptions.VerticalSyncOption> createVSyncOption() {
        return OptionDefaults
            .register(OptionImpl.createBuilder(CeleritasExtraGameOptions.VerticalSyncOption.class, celeritasExtraOpts)
                .setId(StandardOptions.Option.VSYNC.cast())
                .setName(TextComponent.translatable("options.vsync"))
                .setTooltip(TextComponent.literal(
                    Translations.format("celeritasextra.option.vsync.tooltip")))
                .setControl(option -> new CyclingControl<>(option, CeleritasExtraGameOptions.VerticalSyncOption.class,
                    new TextComponent[]{
                        TextComponent.literal(CeleritasExtraGameOptions.VerticalSyncOption.OFF.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.VerticalSyncOption.ON.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.VerticalSyncOption.ADAPTIVE.getLocalizedName())
                    }))
                .setBinding(CeleritasExtraGameOptions.VerticalSyncOption::apply,
                    CeleritasExtraGameOptions.VerticalSyncOption::getCurrent)
                .setImpact(OptionImpact.VARIES)
                .build(), CeleritasExtraGameOptions.VerticalSyncOption.ON);
    }

}
