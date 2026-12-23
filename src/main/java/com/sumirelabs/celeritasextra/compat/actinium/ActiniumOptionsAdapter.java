/*
 * Copyright (c) 2026 DHJComical/Actinium-Dev
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.actinium;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.sumirelabs.celeritasextra.Reference;
import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.client.gui.Translations;
import com.sumirelabs.celeritasextra.compat.nothirium.ForgeExtraConfigElements;
import com.sumirelabs.celeritasextra.compat.nothirium.VanillaExtraTextScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.ConfigGuiType;
import net.minecraftforge.fml.client.config.IConfigElement;

import dhj.embeddedt.embeddium.api.OptionGUIConstructionEvent;
import dhj.embeddedt.embeddium.api.options.OptionIdentifier;
import dhj.embeddedt.embeddium.api.options.control.ControlValueFormatter;
import dhj.embeddedt.embeddium.api.options.control.CyclingControl;
import dhj.embeddedt.embeddium.api.options.control.ExternalButtonControl;
import dhj.embeddedt.embeddium.api.options.control.SliderControl;
import dhj.embeddedt.embeddium.api.options.control.TickBoxControl;
import dhj.embeddedt.embeddium.api.options.structure.Option;
import dhj.embeddedt.embeddium.api.options.structure.OptionGroup;
import dhj.embeddedt.embeddium.api.options.structure.OptionImpl;
import dhj.embeddedt.embeddium.api.options.structure.OptionPage;
import dhj.embeddedt.embeddium.api.options.structure.OptionStorage;
import dhj.embeddedt.embeddium.impl.gui.framework.TextComponent;

/** Registers Extra's configuration pages in Actinium's video settings. */
public final class ActiniumOptionsAdapter {

    private ActiniumOptionsAdapter() {}

    public static void register() {
        OptionGUIConstructionEvent.BUS.addListener(ActiniumOptionsAdapter::addPages);
    }

    private static void addPages(OptionGUIConstructionEvent event) {
        // Actinium already manages fullscreen and VSync, including its backend-specific modes.
        var config = new ForgeExtraConfigElements(CeleritasExtraClientMod.options(), false);
        var storage = new OptionStorage<ForgeExtraConfigElements>() {

            @Override
            public ForgeExtraConfigElements getData() {
                return config;
            }
            @Override
            public void save() {
                config.apply();
            }

        };
        for (var category : config.categories()) {
            var groups = new ArrayList<OptionGroup>();
            String path = category.getName();
            collect(category, path, null, storage, groups);
            event.addPage(new OptionPage(OptionIdentifier.create(Reference.MOD_ID, path), label(category),
                List.copyOf(groups)));
        }
    }

    private static void collect(IConfigElement category, String path, String heading, OptionStorage<?> storage,
        List<OptionGroup> groups) {
        var group = OptionGroup.createBuilder().setId(OptionIdentifier.create(Reference.MOD_ID, "group/" + path));
        if (heading != null)
            group.setName(TextComponent.literal(heading));
        boolean hasOptions = false;
        for (var entry : category.getChildElements()) {
            if (entry.isProperty() && entry.showInGui()) {
                group.add(option(entry, path + "/" + entry.getQualifiedName(), storage));
                hasOptions = true;
            }
        }
        if (hasOptions)
            groups.add(group.build());

        for (var entry : category.getChildElements()) {
            if (!entry.isProperty() && entry.showInGui()) {
                String name = displayName(entry);
                collect(entry, path + "/" + entry.getQualifiedName(), heading == null ? name : heading + " · " + name,
                    storage, groups);
            }
        }
    }

    private static Option<?> option(IConfigElement entry, String path, OptionStorage<?> storage) {
        if (entry.isList() || entry.getType() == ConfigGuiType.STRING && entry.getValidValues() == null) {
            return builder(Void.class, storage, path, entry)
                .setBinding((ignored, value) -> {}, ignored -> null)
                .setControl(option -> new ExternalButtonControl(option, parent -> {
                    Object value = entry.isList() ? entry.getList() : entry.get();
                    Minecraft.getMinecraft().displayGuiScreen(new VanillaExtraTextScreen(parent, entry, value, edited -> {
                        if (Objects.deepEquals(value, edited))
                            return;
                        if (edited instanceof Object[] list)
                            entry.set(list);
                        else
                            entry.set(edited);
                        storage.save();
                    }));
                }, TextComponent.translatable("selectServer.edit")))
                .build();
        }

        return switch (entry.getType()) {
            case BOOLEAN -> builder(boolean.class, storage, path, entry)
                .setBinding((ignored, value) -> entry.set(value),
                    ignored -> Boolean.parseBoolean(entry.get().toString()))
                .setDefaultValue(Boolean.parseBoolean(entry.getDefault().toString()))
                .setControl(TickBoxControl::new)
                .build();
            case INTEGER -> builder(int.class, storage, path, entry)
                .setBinding((ignored, value) -> entry.set(value), ignored -> Integer.parseInt(entry.get().toString()))
                .setDefaultValue(Integer.parseInt(entry.getDefault().toString()))
                .setControl(option -> new SliderControl(option, Integer.parseInt(entry.getMinValue().toString()),
                    Integer.parseInt(entry.getMaxValue().toString()), 1, ControlValueFormatter.number()))
                .build();
            case STRING -> {
                var values = entry.getValidValues();
                var labels = entry.getValidValuesDisplay();
                var names = Arrays.stream(labels == null ? values : labels).map(TextComponent::literal)
                    .toArray(TextComponent[]::new);
                yield builder(String.class, storage, path, entry)
                    .setBinding((ignored, value) -> entry.set(value), ignored -> entry.get().toString())
                    .setDefaultValue(entry.getDefault().toString())
                    .setControl(option -> new CyclingControl<>(option, values, names))
                    .build();
            }
            default -> throw new IllegalArgumentException("Unsupported Actinium option type for " + path);
        };
    }

    private static <S, T> OptionImpl.Builder<S, T> builder(Class<T> type, OptionStorage<S> storage, String path,
        IConfigElement entry) {
        return OptionImpl.createBuilder(type, storage)
            .setId(OptionIdentifier.create(Reference.MOD_ID, "option/" + path, type))
            .setName(label(entry))
            .setTooltip(tooltip(entry));
    }

    private static TextComponent label(IConfigElement entry) {
        return TextComponent.literal(displayName(entry));
    }

    private static String displayName(IConfigElement entry) {
        String key = entry.getLanguageKey();
        return key != null && !key.isEmpty() && I18n.hasKey(key)
            ? Translations.format(key) : entry.getName();
    }

    private static TextComponent tooltip(IConfigElement entry) {
        String key = entry.getLanguageKey();
        if (key != null && !key.isEmpty()) {
            var tooltipKey = Translations.tooltipKey(key);
            if (I18n.hasKey(tooltipKey))
                return TextComponent.literal(Translations.format(tooltipKey));
        }
        String comment = entry.getComment();
        return TextComponent.literal(comment == null ? "" : Translations.decodeNewlines(comment));
    }

}
