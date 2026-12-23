/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.nothirium;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

import com.sumirelabs.celeritasextra.client.chest.ChestMeshing;
import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions;
import com.sumirelabs.celeritasextra.client.gui.Translations;
import com.sumirelabs.celeritasextra.client.particle.ParticleClassRegistry;
import com.sumirelabs.celeritasextra.client.zoom.ZoomCurve;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.client.config.ConfigGuiType;
import net.minecraftforge.fml.client.config.DummyConfigElement;
import net.minecraftforge.fml.client.config.DummyConfigElement.DummyCategoryElement;
import net.minecraftforge.fml.client.config.IConfigElement;

/** Adapts the existing Forge configuration to renderer-independent video option pages. */
public final class ForgeExtraConfigElements {

    private final CeleritasExtraGameOptions options;
    private final List<IConfigElement> categories = new ArrayList<>();
    private CeleritasExtraGameOptions.ScreenMode screenMode;
    private CeleritasExtraGameOptions.VerticalSyncOption vsync;
    private CeleritasExtraGameOptions.ScreenMode originalScreenMode;
    private CeleritasExtraGameOptions.VerticalSyncOption originalVsync;

    public ForgeExtraConfigElements(CeleritasExtraGameOptions options) {
        this(options, true);
    }

    public ForgeExtraConfigElements(CeleritasExtraGameOptions options, boolean includeWindowModeAndVsync) {
        this.options = options;
        var mc = Minecraft.getMinecraft();
        var registry = ParticleClassRegistry.getInstance();
        registry.scanFactories(mc.effectRenderer);
        var dimensions = new TreeSet<>(List.of(-1, 0, 1));
        dimensions.addAll(Arrays.asList(DimensionManager.getStaticDimensionIDs()));
        dimensions.addAll(options.renderSettings.dimensionFogOverrides.keySet());
        if (mc.world != null)
            dimensions.add(mc.world.provider.getDimension());
        dimensions.forEach(options.renderSettings::dimensionFog);
        options.writeChanges();
        options.applyForgeConfiguration();
        originalScreenMode = screenMode = CeleritasExtraGameOptions.ScreenMode.getCurrent(options);
        originalVsync = vsync = CeleritasExtraGameOptions.VerticalSyncOption.getCurrent(options);

        addCategory("animation", "sodium-extra.option.animations");
        addCategory("particle", "options.particles");
        addCategory("detail", "celeritasextra.option.page.sky_weather");
        addCategory("render", "celeritasextra.gui.render_settings");
        addCategory("extra", "celeritasextra.gui.misc_settings");
        addCategory("zoom", "celeritasextra.page.zoom");

        var window = new ArrayList<IConfigElement>();
        if (includeWindowModeAndVsync)
            addWindowModeAndVsync(window);

        var particleElements = new ArrayList<IConfigElement>();
        registry.getDiscoveredClasses().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
            .forEach(entry -> {
                particleElements
                    .add(new DummyConfigElement(entry.getValue() + " (" + registry.getModName(entry.getKey()) + ")",
                        100, ConfigGuiType.INTEGER, "", 0, 100) {

                        {
                            value = registry.getSpawnPercentage(entry.getKey());
                        }
                        @Override
                        public String getQualifiedName() {
                            return entry.getKey();
                        }
                        @Override
                        public String getComment() {
                            return Translations.format("celeritasextra.option.particle_spawn_percentage.tooltip",
                                entry.getValue())
                                + "\n" + entry.getKey();
                        }
                        @Override
                        public void set(Object selected) {
                            value = selected;
                            registry.setSpawnPercentage(entry.getKey(), ((Number) selected).intValue());
                            options.forgeConfiguration().get("particle_classes", "disabledClasses", new String[0])
                                .set(registry.getDisabledClassesArray());
                            options.forgeConfiguration().get("particle_classes", "spawnPercentages", new String[0])
                                .set(registry.getSpawnPercentagesArray());
                        }

                    });
            });
        if (!particleElements.isEmpty())
            categories.add(new DummyCategoryElement("particleClasses",
                "celeritasextra.gui.particle_classes", particleElements));
        var fogElements = new ArrayList<IConfigElement>();
        for (int dimension : dimensions) {
            String name = switch (dimension) {
                case -1 -> Translations.format("options.dimensions.minecraft.the_nether");
                case 0 -> Translations.format("options.dimensions.minecraft.overworld");
                case 1 -> Translations.format("options.dimensions.minecraft.the_end");
                default -> DimensionManager.isDimensionRegistered(dimension)
                    ? DimensionManager.getProviderType(dimension).getName()
                    : Integer.toString(dimension);
            };
            var category = options.forgeConfiguration().getCategory("dimension_fog_" + dimension);
            category.get("override").setLanguageKey("celeritasextra.gui.fog_override");
            category.get("fog").setLanguageKey("sodium-extra.option.fog_type.atmospheric");
            category.get("start").setLanguageKey("sodium-extra.option.fog_start");
            category.get("distance").setLanguageKey("sodium-extra.option.fog_distance");
            fogElements.add(new DummyCategoryElement(name + " (" + dimension + ")", "",
                new ConfigElement(category).getChildElements()) {

                @Override
                public String getQualifiedName() {
                    return category.getQualifiedName();
                }

            });
        }
        categories
            .add(new DummyCategoryElement("dimensionFog", "celeritasextra.option.page.dimension_fog", fogElements));
        arrangeVideoPages(window, particleElements, fogElements);
    }

    private void addWindowModeAndVsync(List<IConfigElement> window) {
        var modes = CeleritasExtraGameOptions.ScreenMode.values();
        window.add(new DummyConfigElement("screenMode", "WINDOWED", ConfigGuiType.STRING,
            "sodium.extras.options.screen.title", Arrays.stream(modes).map(Enum::name).toArray(String[]::new),
            Arrays.stream(modes).map(CeleritasExtraGameOptions.ScreenMode::getLocalizedName).toArray(String[]::new)) {

            {
                value = screenMode.name();
            }
            @Override
            public void set(Object selected) {
                value = selected;
                screenMode = CeleritasExtraGameOptions.ScreenMode.valueOf(selected.toString());
            }

        });
        var syncModes = CeleritasExtraGameOptions.VerticalSyncOption.getAvailableOptions();
        window.add(new DummyConfigElement("vsync", "ON", ConfigGuiType.STRING, "options.vsync",
            Arrays.stream(syncModes).map(Enum::name).toArray(String[]::new),
            Arrays.stream(syncModes).map(CeleritasExtraGameOptions.VerticalSyncOption::getLocalizedName)
                .toArray(String[]::new)) {

            {
                value = vsync.name();
            }
            @Override
            public void set(Object selected) {
                value = selected;
                vsync = CeleritasExtraGameOptions.VerticalSyncOption.valueOf(selected.toString());
            }

        });
    }

    private void arrangeVideoPages(List<IConfigElement> window, List<IConfigElement> particles,
        List<IConfigElement> fogDimensions) {
        var animation = categoryEntries("animation");
        var particle = categoryEntries("particle");
        var detail = categoryEntries("detail");
        var render = categoryEntries("render");
        var extra = categoryEntries("extra");
        var zoom = take(categoryEntries("zoom"), "zoom", "keyMode", "level", "scrollZoom", "zoomInTime", "zoomInCurve",
            "zoomOutTime", "zoomOutCurve", "relativeSensitivity", "relativeViewBobbing", "cinematicCamera", "zoomHand",
            "hideHud");
        var clouds = take(render, "clouds", "modernClouds", "cloudHeight", "cloudDistance", "cloudScale",
            "cloudTranslucency");
        var fog = take(render, "fog", "fogStart", "fogDistance");
        var weather = take(detail, "rainSnow", "rainSnowCulling");
        weather.addAll(fog);
        fog = weather;
        fog.addAll(take(detail, "voidFog"));
        fog.add(new DummyCategoryElement("dimensionFog", "celeritasextra.option.page.dimension_fog", fogDimensions));
        var entities = take(render, "itemFrames", "armorStands", "paintings", "playerNameTag", "itemFrameNameTag",
            "entityRenderDistance", "itemFrameLodDistance", "itemFrameThreeFaceCulling", "itemFrameThreeFaceDistance",
            "mapBackFaceCulling", "entityDistanceExemptions");
        var overlay = take(extra, "showFps", "showFPSExtended", "showCoords", "showMemory", "showMemoryExtended",
            "showLocalTime", "use12HourClock", "showWorldDay", "showSessionTime", "showEntityCount",
            "showRenderedEntities", "showBiome", "ignoreReducedDebugInfo", "overlayCorner", "textContrast",
            "steadyDebugHud", "steadyDebugHudRefreshInterval");
        var colorPages = new ArrayList<IConfigElement>();
        for (var line : CeleritasExtraGameOptions.HudLine.values()) {
            var category = options.forgeConfiguration().getCategory(line.category());
            category.setPropertyOrder(List.of(CeleritasExtraGameOptions.HudLine.CHANNELS));
            var channels = new ArrayList<IConfigElement>();
            for (int channel = 0; channel < 3; channel++) {
                String key = CeleritasExtraGameOptions.HudLine.CHANNEL_LABELS[channel];
                var property = category.get(CeleritasExtraGameOptions.HudLine.CHANNELS[channel]);
                channels.add(new ConfigElement(property) {

                    @Override
                    public String getLanguageKey() {
                        return "";
                    }
                    @Override
                    public String getName() {
                        return Translations.format(key);
                    }
                    @Override
                    public String getComment() {
                        return Translations.format(Translations.tooltipKey(key));
                    }

                });
            }
            colorPages.add(new DummyCategoryElement(line.name(), line.colorLabelKey(), channels));
        }
        overlay.add(new DummyCategoryElement("hudColors", "celeritasextra.gui.hud_colors", colorPages));
        var hud = new ArrayList<IConfigElement>();
        hud.add(
            new DummyCategoryElement("fps", "celeritasextra.group.fps", take(overlay, "showFps", "showFPSExtended")));
        hud.add(new DummyCategoryElement("coordinates", "celeritasextra.group.coordinates",
            take(overlay, "showCoords", "ignoreReducedDebugInfo")));
        hud.add(new DummyCategoryElement("memory", "celeritasextra.group.memory",
            take(overlay, "showMemory", "showMemoryExtended")));
        hud.add(new DummyCategoryElement("time", "celeritasextra.group.time",
            take(overlay, "showLocalTime", "use12HourClock", "showWorldDay", "showSessionTime")));
        hud.add(new DummyCategoryElement("world", "celeritasextra.group.world",
            take(overlay, "showEntityCount", "showRenderedEntities", "showBiome")));
        hud.add(new DummyCategoryElement("appearance", "celeritasextra.group.appearance",
            take(overlay, "overlayCorner", "textContrast", "hudColors")));
        hud.add(new DummyCategoryElement("debug", "celeritasextra.group.debug",
            take(overlay, "steadyDebugHud", "steadyDebugHudRefreshInterval")));
        hud.addAll(overlay);
        window.addAll(take(extra, "menuFpsLimit", "inactiveFpsLimit", "minimizedFpsLimit"));
        extra.addAll(take(render, "preventShaders"));
        if (!particles.isEmpty())
            particle.add(new DummyCategoryElement("particleClasses", "celeritasextra.gui.particle_classes", particles));
        // The chest switches follow sign text culling, as on Celeritas's own page.
        var chests = take(render, "chestMeshing", "moddedChestMeshing");
        render.addAll(indexAfter(render, "signTextCulling"), chests);
        var drawing = new ArrayList<IConfigElement>();
        drawing.addAll(take(detail, "biomeColors"));
        drawing.addAll(entities);
        drawing.addAll(render);
        detail.addAll(clouds);
        var extras = new ArrayList<IConfigElement>();
        extras.addAll(extra);
        extras.addAll(window);
        categories.clear();
        page("animation", "sodium-extra.option.animations", animation);
        page("particle", "options.particles", particle);
        page("sky_clouds", "celeritasextra.page.sky_clouds", detail);
        page("weather_fog", "celeritasextra.page.weather_fog", fog);
        page("render", "celeritasextra.page.render_optimization", drawing);
        page("hud", "celeritasextra.page.hud", hud);
        page("zoom", "celeritasextra.page.zoom", zoom);
        page("extra", "celeritasextra.page.interface", extras);
    }

    private List<IConfigElement> categoryEntries(String name) {
        return new ArrayList<>(categories.stream().filter(category -> category.getName().equals(name))
            .findFirst().orElseThrow().getChildElements());
    }

    private static List<IConfigElement> take(List<IConfigElement> source, String... names) {
        var selected = new ArrayList<IConfigElement>();
        for (String name : names) {
            var element = source.stream().filter(entry -> entry.getName().equals(name)).findFirst().orElse(null);
            if (element != null) {
                selected.add(element);
                source.remove(element);
            }
        }
        return selected;
    }

    /**
     * Chest meshing hooks Celeritas's section meshing, which Pintonium shares and Nothirium lacks, so its switches
     * show wherever it works. The textures it learns and the exclusions are kept in the file only, as on Celeritas's
     * own page.
     */
    static boolean hidesChestProperty(String name, boolean chestMeshingSupported) {
        if (name.equals("chestMeshingTextures") || name.equals("chestMeshingExclusions"))
            return true;
        return !chestMeshingSupported && (name.equals("chestMeshing") || name.equals("moddedChestMeshing"));
    }

    private static int indexAfter(List<IConfigElement> source, String name) {
        for (int i = 0; i < source.size(); i++)
            if (source.get(i).getName().equals(name))
                return i + 1;
        return source.size();
    }

    private void page(String name, String key, List<IConfigElement> entries) {
        categories.add(new DummyCategoryElement(name, key, entries));
    }

    private void addCategory(String category, String languageKey) {
        var source = options.forgeConfiguration().getCategory(category);
        var children = new ArrayList<IConfigElement>();
        for (Property property : source.getOrderedValues()) {
            if (property.getName().equals("useNewGui")
                && !com.sumirelabs.celeritasextra.compat.CeleritasGuiCompatibility.hasControllerGui())
                continue;
            if (property.getName().equals("replaceSearchWithRso")
                && !com.sumirelabs.celeritasextra.compat.CeleritasGuiCompatibility.hasNativeSearch())
                continue;
            if (property.getName().equals("useAdaptiveSync") || property.getName().equals("tabGroupCollapse")
                || property.getName().equals("collapsedTabGroups"))
                continue;
            if (hidesChestProperty(property.getName(), ChestMeshing.isSupported()))
                continue;
            String key = ForgeExtraTranslations.key(category, property.getName());
            if (key != null)
                property.setLanguageKey(key);
            if (category.equals("render") && property.getName().equals("cloudTranslucency")) {
                children.add(enumElement(property, CeleritasExtraGameOptions.CloudTranslucency.values(),
                    Arrays.stream(CeleritasExtraGameOptions.CloudTranslucency.values())
                        .map(CeleritasExtraGameOptions.CloudTranslucency::getLocalizedName).toArray(String[]::new)));
            } else if (category.equals("extra") && property.getName().equals("overlayCorner")) {
                children.add(enumElement(property, CeleritasExtraGameOptions.OverlayCorner.values(),
                    Arrays.stream(CeleritasExtraGameOptions.OverlayCorner.values())
                        .map(CeleritasExtraGameOptions.OverlayCorner::getLocalizedName).toArray(String[]::new)));
            } else if (category.equals("extra") && property.getName().equals("textContrast")) {
                children.add(enumElement(property, CeleritasExtraGameOptions.TextContrast.values(),
                    Arrays.stream(CeleritasExtraGameOptions.TextContrast.values())
                        .map(CeleritasExtraGameOptions.TextContrast::getLocalizedName).toArray(String[]::new)));
            } else if (category.equals("zoom") && property.getName().equals("keyMode")) {
                children.add(enumElement(property, CeleritasExtraGameOptions.ZoomKeyMode.values(),
                    Arrays.stream(CeleritasExtraGameOptions.ZoomKeyMode.values())
                        .map(CeleritasExtraGameOptions.ZoomKeyMode::getLocalizedName).toArray(String[]::new)));
            } else if (category.equals("zoom") && property.getName().endsWith("Curve")) {
                children.add(enumElement(property, ZoomCurve.values(),
                    Arrays.stream(ZoomCurve.values()).map(ZoomCurve::getLocalizedName).toArray(String[]::new)));
            } else {
                children.add(new ConfigElement(property));
            }
        }
        categories.add(new DummyCategoryElement(category, languageKey, children));
    }

    public List<IConfigElement> categories() {
        return categories;
    }

    static IConfigElement enumElement(Property property, Enum<?>[] values, String[] labels) {
        return new ConfigElement(property) {

            @Override
            public ConfigGuiType getType() {
                return ConfigGuiType.STRING;
            }
            @Override
            public Object get() {
                return values[property.getInt()].name();
            }
            @Override
            public Object getDefault() {
                return values[Integer.parseInt(property.getDefault())].name();
            }
            @Override
            public String[] getValidValues() {
                return Arrays.stream(values).map(Enum::name).toArray(String[]::new);
            }
            @Override
            public String[] getValidValuesDisplay() {
                return labels;
            }
            @Override
            public void set(Object selected) {
                for (Enum<?> value : values) {
                    if (value.name().equals(selected.toString())) {
                        property.set(value.ordinal());
                        return;
                    }
                }
                throw new IllegalArgumentException("Unknown enum value: " + selected);
            }

        };
    }

    public void apply() {
        boolean oldModernClouds = options.renderSettings.modernClouds;
        boolean oldSky = options.detailSettings.sky;
        boolean oldStars = options.detailSettings.stars;
        int oldStarCount = options.detailSettings.totalStars;
        boolean oldBiomeColors = options.detailSettings.biomeColors;
        options.applyForgeConfiguration();
        if (vsync != originalVsync)
            CeleritasExtraGameOptions.VerticalSyncOption.apply(options, vsync);
        if (screenMode != originalScreenMode)
            CeleritasExtraGameOptions.ScreenMode.apply(options, screenMode);
        originalScreenMode = screenMode;
        originalVsync = vsync;
        options.writeChanges();
        var mc = Minecraft.getMinecraft();
        if (oldModernClouds != options.renderSettings.modernClouds) {
            mc.refreshResources();
        } else if (mc.world != null && (oldSky != options.detailSettings.sky || oldStars != options.detailSettings.stars
            || oldStarCount != options.detailSettings.totalStars
            || oldBiomeColors != options.detailSettings.biomeColors)) {
            mc.renderGlobal.loadRenderers();
        }
    }

}
