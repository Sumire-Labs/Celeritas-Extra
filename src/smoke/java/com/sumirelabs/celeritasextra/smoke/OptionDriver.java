/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;

import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionPage;

import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptionPages;

import net.minecraft.client.Minecraft;

/** Enumerates the Celeritas Extra options and applies values the way the Celeritas options screen does. */
final class OptionDriver {

    static final String[] PAGE_NAMES = {"animation", "particle", "sky_clouds", "weather_fog", "render", "hud",
        "zoom", "interface"};

    static final class Entry {

        final Option<?> option;
        final String page;
        final String id;

        Entry(Option<?> option, String page) {
            this.option = option;
            this.page = page;
            this.id = id(option);
        }

        String control() {
            Control<?> control = option.getControl();
            return control == null ? "none" : control.getClass().getSimpleName();
        }

        @Override
        public String toString() {
            return page + "/" + id;
        }

    }

    private OptionDriver() {}

    static List<Entry> collect() {
        List<Entry> entries = new ArrayList<>();
        List<OptionPage> pages = CeleritasExtraGameOptionPages.registeredPages();
        for (int i = 0; i < pages.size(); i++) {
            String page = i < PAGE_NAMES.length ? PAGE_NAMES[i] : "page" + i;
            for (OptionGroup group : pages.get(i).getGroups()) {
                for (Option<?> option : group.getOptions()) {
                    entries.add(new Entry(option, page));
                }
            }
        }
        return entries;
    }

    static String id(Option<?> option) {
        OptionIdentifier<?> id = option.getId();
        return id == null ? "<no id>" : id.getModId() + ":" + id.getPath();
    }

    /** Values other than the current one: the opposite toggle, the slider ends, or the other cycle entries. */
    static List<Object> candidates(Option<?> option) {
        Control<?> control = option.getControl();
        Object current = option.getValue();
        List<Object> values = new ArrayList<>();
        if (control instanceof TickBoxControl) {
            values.add(!(Boolean) current);
        } else if (control instanceof SliderControl) {
            int min = (Integer) read(control, SliderControl.class, "min");
            int max = (Integer) read(control, SliderControl.class, "max");
            if (!Objects.equals(current, min)) {
                values.add(min);
            }
            if (!Objects.equals(current, max)) {
                values.add(max);
            }
        } else if (control instanceof CyclingControl) {
            for (Object value : (Object[]) read(control, CyclingControl.class, "allowedValues")) {
                if (!Objects.equals(current, value)) {
                    values.add(value);
                }
            }
        }
        return values;
    }

    static String describeControl(Option<?> option) {
        Control<?> control = option.getControl();
        if (control instanceof SliderControl) {
            return "slider " + read(control, SliderControl.class, "min") + ".."
                + read(control, SliderControl.class, "max")
                + " step " + read(control, SliderControl.class, "interval");
        }
        if (control instanceof CyclingControl) {
            StringJoiner joiner = new StringJoiner(",", "cycle ", "");
            for (Object value : (Object[]) read(control, CyclingControl.class, "allowedValues")) {
                joiner.add(String.valueOf(value));
            }
            return joiner.toString();
        }
        return control == null ? "none" : control.getClass().getSimpleName();
    }

    /** Applies one value like CeleritasVideoOptionsScreen: apply, save, then the flag side effects. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static Set<OptionFlag> apply(Option option, Object value) {
        option.setValue(value);
        if (!option.hasChanged()) {
            return Collections.emptySet();
        }
        Set<OptionFlag> flags = EnumSet.noneOf(OptionFlag.class);
        flags.addAll(option.getFlags());
        option.applyChanges();
        option.getStorage().save(flags);
        Minecraft mc = Minecraft.getMinecraft();
        if (flags.contains(OptionFlag.REQUIRES_RENDERER_RELOAD) && mc.renderGlobal != null) {
            mc.renderGlobal.loadRenderers();
        }
        if (flags.contains(OptionFlag.REQUIRES_RENDERER_UPDATE) && mc.renderGlobal != null) {
            mc.renderGlobal.setDisplayListEntitiesDirty();
        }
        if (flags.contains(OptionFlag.REQUIRES_ASSET_RELOAD)) {
            mc.getTextureMapBlocks().setMipmapLevels(mc.gameSettings.mipmapLevels);
            mc.refreshResources();
        }
        return flags;
    }

    static int settleTicks(Set<OptionFlag> flags) {
        if (flags.contains(OptionFlag.REQUIRES_RENDERER_RELOAD)) {
            return 50;
        }
        if (flags.contains(OptionFlag.REQUIRES_ASSET_RELOAD)) {
            return 15;
        }
        return 4;
    }

    static Object read(Object target, Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot read " + owner.getSimpleName() + "." + name, exception);
        }
    }

}
