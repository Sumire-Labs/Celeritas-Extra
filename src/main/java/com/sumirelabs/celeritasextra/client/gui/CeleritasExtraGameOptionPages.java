/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.ControlValueFormatter;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.*;

import com.google.common.collect.ImmutableList;
import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.client.particle.ParticleClassRegistry;
import com.sumirelabs.celeritasextra.client.render.cloud.ModernCloudAssets;
import com.sumirelabs.celeritasextra.client.zoom.ZoomCurve;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.DimensionManager;

/**
 * Builds the Celeritas Extra option pages shown in the Celeritas video-settings UI.
 * <p>
 * The page factories assemble purpose-specific pages from the
 * reusable {@link #booleanOption} and {@link #sliderOption} builders. Options bind directly to the
 * fields of {@link CeleritasExtraGameOptions} through {@link CeleritasExtraOptionsStorage}, and
 * dependent controls use {@code enabled} predicates so sub-options grey out while their parent is off.
 */
public class CeleritasExtraGameOptionPages {

    /** User-facing categories. Legacy factories remain available to integrations. */
    public static List<OptionPage> registeredPages() {
        return List.of(animation(), particle(), skyAndClouds(), weatherAndFog(), render(), hud(), zoom(),
            interfaceOptions());
    }

    public static OptionPage details() {
        return new OptionPage(CeleritasExtraOptionPages.DETAILS,
            TextComponent.literal(Translations.format("sodium-extra.option.details")),
            ImmutableList.copyOf(skyGroups()));
    }

    public static OptionPage render() {
        var groups = new ArrayList<OptionGroup>();
        groups.addAll(entitiesGroups());
        groups.addAll(blocksGroups());
        return new OptionPage(CeleritasExtraOptionPages.RENDER,
            TextComponent.literal(Translations.format("celeritasextra.page.render_optimization")),
            ImmutableList.copyOf(groups));
    }

    public static OptionPage extras() {
        var groups = new ArrayList<OptionGroup>();
        groups.addAll(overlayGroups());
        groups.addAll(cloudsGroups());
        groups.addAll(miscGroups());
        return new OptionPage(CeleritasExtraOptionPages.EXTRAS,
            TextComponent.literal(Translations.format("sodium-extra.option.extras")), ImmutableList.copyOf(groups));
    }

    public static OptionPage skyAndClouds() {
        var groups = new ArrayList<OptionGroup>(skyOnlyGroups());
        groups.addAll(cloudsGroups());
        return new OptionPage(CeleritasExtraOptionPages.SKY_CLOUDS,
            TextComponent.translatable("celeritasextra.page.sky_clouds"), ImmutableList.copyOf(groups));
    }
    public static OptionPage weatherAndFog() {
        var groups = new ArrayList<OptionGroup>(weatherGroups());
        groups.addAll(fogGroups());
        groups.addAll(dimensionFogGroups());
        return new OptionPage(CeleritasExtraOptionPages.WEATHER_FOG,
            TextComponent.translatable("celeritasextra.page.weather_fog"), ImmutableList.copyOf(groups));
    }
    public static OptionPage hud() {
        return new OptionPage(CeleritasExtraOptionPages.HUD, TextComponent.translatable("celeritasextra.page.hud"),
            ImmutableList.copyOf(overlayGroups()));
    }
    public static OptionPage interfaceOptions() {
        return new OptionPage(CeleritasExtraOptionPages.EXTRAS,
            TextComponent.translatable("celeritasextra.page.interface"), ImmutableList.copyOf(miscGroups()));
    }
    public static OptionPage zoom() {
        return new OptionPage(CeleritasExtraOptionPages.ZOOM, TextComponent.translatable("celeritasextra.page.zoom"),
            ImmutableList.copyOf(zoomGroups()));
    }
    private static List<OptionGroup> skyGroups() {
        var groups = new ArrayList<OptionGroup>(skyOnlyGroups());
        groups.addAll(weatherGroups());
        return groups;
    }
    private static List<OptionGroup> weatherGroups() {
        var groups = new ArrayList<OptionGroup>();
        groups.add(group("groups/sky/1")
            .add(booleanOption("soundCategory.weather",
                (opts, v) -> opts.detailSettings.rainSnow = v,
                opts -> opts.detailSettings.rainSnow))
            .add(booleanOption("celeritasextra.option.rain_snow_culling",
                (opts, v) -> opts.detailSettings.rainSnowCulling = v, opts -> opts.detailSettings.rainSnowCulling))
            .build());
        return groups;
    }

    private static OptionGroup.Builder group(String id) {
        return new OptionGroup.Builder() {

            @Override
            public OptionGroup build() {
                return OptionSections.annotate(super.build(), OptionSections.forId(id));
            }

        }.setId(OptionIdentifier.create("celeritasextra", id));
    }

    private record OptionContext(String label, String scope) {

        private static final OptionContext NONE = new OptionContext("", "");

    }

    private static <T> OptionIdentifier<T> optionId(String key, Class<T> type, OptionContext context) {
        return OptionIdentifier.create("celeritasextra",
            context.scope() + key.toLowerCase(Locale.ROOT).replace('$', '/'), type);
    }

    private static final CeleritasExtraOptionsStorage celeritasExtraOpts = new CeleritasExtraOptionsStorage();

    /**
     * Plain toggle with no flag, performance impact, or enable gate.
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter) {
        return booleanOption(translationKey, setter, getter, null, null, null);
    }

    /**
     * Toggle carrying a performance {@link OptionImpact} hint.
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionImpact impact) {
        return booleanOption(translationKey, setter, getter, null, impact, null);
    }

    /**
     * Toggle carrying an {@link OptionFlag} (e.g. an asset or renderer reload on change).
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionFlag flag) {
        return booleanOption(translationKey, setter, getter, flag, null, null);
    }

    /**
     * Toggle carrying both an {@link OptionFlag} and a performance {@link OptionImpact} hint.
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionFlag flag,
        OptionImpact impact) {
        return booleanOption(translationKey, setter, getter, flag, impact, null);
    }

    /**
     * Enable-gated toggle: greyed out (live) while {@code enabled} returns false.
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        BooleanSupplier enabled) {
        return booleanOption(translationKey, setter, getter, null, null, enabled);
    }

    /**
     * Enable-gated toggle carrying a performance-impact hint.
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionImpact impact,
        BooleanSupplier enabled) {
        return booleanOption(translationKey, setter, getter, null, impact, enabled);
    }

    /**
     * Enable-gated toggle with a flag (e.g. asset reload).
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionFlag flag,
        BooleanSupplier enabled) {
        return booleanOption(translationKey, setter, getter, flag, null, enabled);
    }

    /**
     * Canonical toggle builder that every other {@code booleanOption} overload delegates to.
     * <p>
     * Binds a {@link TickBoxControl} to the given getter/setter, taking the localized name and tooltip
     * from {@code translationKey} (the tooltip uses its {@code .tooltip} suffix) and applying the
     * optional flag, impact, and enable predicate when present.
     *
     * @param translationKey lang key for the option name and, via its {@code .tooltip} suffix, its tooltip
     * @param flag           optional {@link OptionFlag} applied when the value changes, or {@code null}
     * @param impact         optional performance-impact hint, or {@code null}
     * @param enabled        optional predicate; when it returns false the control is shown greyed out
     * @return the built option
     */
    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionFlag flag,
        OptionImpact impact,
        BooleanSupplier enabled) {
        return booleanOption(translationKey, Translations.tooltipKey(translationKey), setter, getter, flag, impact,
            enabled);
    }

    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey, String tooltipKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionFlag flag, OptionImpact impact, BooleanSupplier enabled) {
        return booleanOption(translationKey, tooltipKey, setter, getter, flag, impact, enabled, OptionContext.NONE);
    }

    private static OptionImpl<CeleritasExtraGameOptions, Boolean> booleanOption(
        String translationKey, String tooltipKey,
        BiConsumer<CeleritasExtraGameOptions, Boolean> setter,
        Function<CeleritasExtraGameOptions, Boolean> getter,
        OptionFlag flag, OptionImpact impact, BooleanSupplier enabled, OptionContext context) {
        var builder = OptionImpl.createBuilder(boolean.class, celeritasExtraOpts)
            .setId(optionId(translationKey, boolean.class, context))
            .setName(TextComponent.literal(contextualText(context, translationKey, " · ")))
            .setTooltip(TextComponent.literal(contextualText(context, tooltipKey, "\n")))
            .setControl(TickBoxControl::new)
            .setBinding(setter, getter);
        if (flag != null)
            builder.setFlags(flag);
        if (impact != null)
            builder.setImpact(impact);
        if (enabled != null)
            builder.setEnabledPredicate(enabled);
        return OptionDefaults.register(builder.build(), getter.apply(new CeleritasExtraGameOptions()));
    }

    /**
     * Integer slider with no enable gate or performance-impact hint.
     */
    private static OptionImpl<CeleritasExtraGameOptions, Integer> sliderOption(
        String translationKey,
        int min, int max, int step,
        ControlValueFormatter formatter,
        BiConsumer<CeleritasExtraGameOptions, Integer> setter,
        Function<CeleritasExtraGameOptions, Integer> getter) {
        return sliderOption(translationKey, min, max, step, formatter, setter, getter, null, null);
    }

    /**
     * Integer slider gated by an {@code enabled} predicate.
     */
    private static OptionImpl<CeleritasExtraGameOptions, Integer> sliderOption(
        String translationKey,
        int min, int max, int step,
        ControlValueFormatter formatter,
        BiConsumer<CeleritasExtraGameOptions, Integer> setter,
        Function<CeleritasExtraGameOptions, Integer> getter,
        BooleanSupplier enabled) {
        return sliderOption(translationKey, min, max, step, formatter, setter, getter, enabled, null);
    }

    /**
     * Canonical integer-slider builder that the other {@code sliderOption} overloads delegate to.
     * <p>
     * Binds a {@link SliderControl} over the inclusive {@code [min, max]} range (in increments of
     * {@code step}) to the given getter/setter, taking the localized name and tooltip from
     * {@code translationKey} and applying the optional enable predicate and impact hint when present.
     *
     * @param translationKey lang key for the option name and, via its {@code .tooltip} suffix, its tooltip
     * @param min            inclusive minimum slider value
     * @param max            inclusive maximum slider value
     * @param step           increment between selectable values
     * @param formatter      renders the current value for display
     * @param enabled        optional predicate; when it returns false the slider is shown greyed out
     * @param impact         optional performance-impact hint
     * @return the built option
     */
    private static OptionImpl<CeleritasExtraGameOptions, Integer> sliderOption(
        String translationKey,
        int min, int max, int step,
        ControlValueFormatter formatter,
        BiConsumer<CeleritasExtraGameOptions, Integer> setter,
        Function<CeleritasExtraGameOptions, Integer> getter,
        BooleanSupplier enabled,
        OptionImpact impact) {
        return sliderOption(translationKey, min, max, step, formatter, setter, getter,
            enabled, impact, null);
    }

    private static OptionImpl<CeleritasExtraGameOptions, Integer> sliderOption(
        String translationKey,
        int min, int max, int step,
        ControlValueFormatter formatter,
        BiConsumer<CeleritasExtraGameOptions, Integer> setter,
        Function<CeleritasExtraGameOptions, Integer> getter,
        BooleanSupplier enabled,
        OptionImpact impact,
        OptionFlag flag) {
        return sliderOption(translationKey, min, max, step, formatter, setter, getter, enabled, impact, flag,
            OptionContext.NONE);
    }

    private static OptionImpl<CeleritasExtraGameOptions, Integer> sliderOption(
        String translationKey, int min, int max, int step, ControlValueFormatter formatter,
        BiConsumer<CeleritasExtraGameOptions, Integer> setter,
        Function<CeleritasExtraGameOptions, Integer> getter,
        BooleanSupplier enabled, OptionImpact impact, OptionFlag flag, OptionContext context) {
        var builder = OptionImpl.createBuilder(int.class, celeritasExtraOpts)
            .setId(optionId(translationKey, int.class, context))
            .setName(TextComponent.literal(contextualText(context, translationKey, " · ")))
            .setTooltip(TextComponent.literal(contextualText(context, Translations.tooltipKey(translationKey), "\n")))
            .setControl(option -> new SliderControl(option, min, max, step, formatter))
            .setBinding(setter, getter);
        if (enabled != null)
            builder.setEnabledPredicate(enabled);
        if (impact != null)
            builder.setImpact(impact);
        if (flag != null)
            builder.setFlags(flag);
        return OptionDefaults.register(builder.build(), getter.apply(new CeleritasExtraGameOptions()));
    }

    private static String contextualText(OptionContext context, String key, String separator) {
        return context.label().isEmpty()
            ? Translations.format(key)
            : context.label() + separator + Translations.format(key);
    }

    private static ControlValueFormatter quantityOrDefault(String unitKey, String zeroKey) {
        return value -> TextComponent
            .literal(value == 0 ? Translations.format(zeroKey) : Translations.format(unitKey, value));
    }

    /**
     * Builds the Animations page: a master toggle gating per-type animation switches (water, lava,
     * fire, portal, and block animations), all flagged to reload assets when changed.
     *
     * @return the assembled animations option page
     */
    public static OptionPage animation() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> allAnimations = booleanOption("gui.all",
            "sodium-extra.option.animations_all.tooltip",
            (opts, v) -> opts.animationSettings.animation = v,
            opts -> opts.animationSettings.animation,
            OptionFlag.REQUIRES_ASSET_RELOAD, OptionImpact.MEDIUM, null, new OptionContext("", "animation/"));
        BooleanSupplier animationsOn = () -> allAnimations.getValue();

        groups.add(group("groups/animation/0")
            .add(allAnimations)
            .build());

        groups.add(group("groups/animation/1")
            .add(booleanOption("tile.water.name",
                (opts, v) -> opts.animationSettings.water = v,
                opts -> opts.animationSettings.water,
                OptionFlag.REQUIRES_ASSET_RELOAD, animationsOn))
            .add(booleanOption("tile.lava.name",
                (opts, v) -> opts.animationSettings.lava = v,
                opts -> opts.animationSettings.lava,
                OptionFlag.REQUIRES_ASSET_RELOAD, animationsOn))
            .add(booleanOption("tile.fire.name",
                (opts, v) -> opts.animationSettings.fire = v,
                opts -> opts.animationSettings.fire,
                OptionFlag.REQUIRES_ASSET_RELOAD, animationsOn))
            .add(booleanOption("tile.portal.name",
                (opts, v) -> opts.animationSettings.portal = v,
                opts -> opts.animationSettings.portal,
                OptionFlag.REQUIRES_ASSET_RELOAD, animationsOn))
            .add(booleanOption("sodium-extra.option.block_animations",
                (opts, v) -> opts.animationSettings.blockAnimations = v,
                opts -> opts.animationSettings.blockAnimations,
                OptionFlag.REQUIRES_ASSET_RELOAD, animationsOn))
            .build());

        return new OptionPage(CeleritasExtraOptionPages.ANIMATION,
            TextComponent.literal(Translations.format("sodium-extra.option.animations")), ImmutableList.copyOf(groups));
    }

    /**
     * Builds the Particles page: the master and built-in particle toggles, followed by dynamically
     * discovered per-class toggles grouped by owning mod.
     * <p>
     * Particle-class discovery is re-run defensively here and wrapped in a guard, so a discovery
     * failure cannot abort the page build or drop the static toggles above it.
     *
     * @return the assembled particles option page
     */
    public static OptionPage particle() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> allParticles = booleanOption("gui.all",
            "sodium-extra.option.particles_all.tooltip",
            (opts, v) -> opts.particleSettings.particles = v,
            opts -> opts.particleSettings.particles,
            null, OptionImpact.HIGH, null, new OptionContext("", "particle/"));
        BooleanSupplier particlesOn = () -> allParticles.getValue();

        groups.add(group("groups/particle/0")
            .add(allParticles)
            .build());

        groups.add(group("groups/particle/1")
            .add(booleanOption("subtitles.weather.rain",
                (opts, v) -> opts.particleSettings.rainSplash = v,
                opts -> opts.particleSettings.rainSplash,
                particlesOn))
            .add(booleanOption("subtitles.block.generic.break",
                (opts, v) -> opts.particleSettings.blockBreak = v,
                opts -> opts.particleSettings.blockBreak,
                particlesOn))
            .add(booleanOption("subtitles.block.generic.hit",
                (opts, v) -> opts.particleSettings.blockBreaking = v,
                opts -> opts.particleSettings.blockBreaking,
                particlesOn))
            .build());

        // Dynamic per-class particle controls, grouped by mod. Discovery normally happens at
        // world load; re-scanning here is a defensive supplement. Guarded so a discovery failure
        // can never abort the page build and drop the static toggles above (or later pages).
        try {
            ParticleClassRegistry registry = ParticleClassRegistry.getInstance();
            registry.scanFactories(Minecraft.getMinecraft().effectRenderer);

            var discovered = registry.getDiscoveredClasses();
            if (!discovered.isEmpty()) {
                var byMod = new TreeMap<String, List<Map.Entry<String, String>>>();
                for (var entry : discovered.entrySet()) {
                    String fullName = entry.getKey();
                    String modId = registry.getModName(fullName);
                    if (modId == null) {
                        modId = "unknown";
                    }
                    byMod.computeIfAbsent(modId, k -> new ArrayList<>()).add(entry);
                }

                for (var modEntry : byMod.entrySet()) {
                    var modId = modEntry.getKey();
                    var groupBuilder = group("groups/particle/mod/" + modId);
                    var classEntries = modEntry.getValue();
                    classEntries.sort(Comparator.comparing(Map.Entry::getValue));

                    for (var classEntry : classEntries) {
                        var fullClassName = classEntry.getKey();
                        var simpleClassName = classEntry.getValue();
                        String displayName = simpleClassName + " (" + modId + ")";

                        groupBuilder.add(OptionDefaults.register(OptionImpl.createBuilder(int.class, celeritasExtraOpts)
                            .setId(optionId("particle/" + fullClassName, int.class, OptionContext.NONE))
                            .setName(TextComponent.literal(displayName))
                            .setTooltip(TextComponent.literal(
                                Translations.format("celeritasextra.option.particle_spawn_percentage.tooltip",
                                    simpleClassName)
                                    + "\n" + fullClassName))
                            .setControl(
                                option -> new SliderControl(option, 0, 100, 1, ControlValueFormatter.percentage()))
                            .setBinding(
                                (opts, value) -> registry.setSpawnPercentage(fullClassName, value),
                                opts -> registry.getSpawnPercentage(fullClassName))
                            .setEnabledPredicate(particlesOn)
                            .build(), 100));
                    }
                    groups.add(groupBuilder.build());
                }
            }
        } catch (Throwable t) {
            CeleritasExtraMod.LOGGER.warn("Failed to build dynamic particle toggles", t);
        }

        return new OptionPage(CeleritasExtraOptionPages.PARTICLE,
            TextComponent.literal(Translations.format("options.particles")), ImmutableList.copyOf(groups));
    }

    public static OptionPage sky() {
        var groups = skyGroups();
        return new OptionPage(CeleritasExtraOptionPages.SKY,
            TextComponent.literal(Translations.format("celeritasextra.option.page.sky_weather")),
            ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> skyOnlyGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> starsOption = booleanOption("sodium-extra.option.stars",
            (opts, v) -> opts.detailSettings.stars = v,
            opts -> opts.detailSettings.stars,
            OptionFlag.REQUIRES_RENDERER_RELOAD);
        BooleanSupplier starsOn = () -> starsOption.getValue();

        groups.add(group("groups/sky/0")
            .add(booleanOption("sodium-extra.option.sky",
                (opts, v) -> opts.detailSettings.sky = v,
                opts -> opts.detailSettings.sky,
                OptionFlag.REQUIRES_RENDERER_RELOAD))
            .add(booleanOption("sodium-extra.option.sun",
                (opts, v) -> opts.detailSettings.sun = v,
                opts -> opts.detailSettings.sun))
            .add(booleanOption("sodium-extra.option.moon",
                (opts, v) -> opts.detailSettings.moon = v,
                opts -> opts.detailSettings.moon))
            .add(starsOption)
            .add(sliderOption("options.total_stars",
                500, 32000, 500, ControlValueFormatter.number(),
                (opts, v) -> opts.detailSettings.totalStars = v,
                opts -> opts.detailSettings.totalStars,
                starsOn, OptionImpact.MEDIUM, OptionFlag.REQUIRES_RENDERER_RELOAD))
            .build());

        groups.add(group("groups/sky/colors")
            .add(booleanOption("sodium-extra.option.sky_colors",
                (opts, v) -> opts.detailSettings.skyColors = v,
                opts -> opts.detailSettings.skyColors))
            .build());

        return groups;
    }

    public static OptionPage clouds() {
        var groups = cloudsGroups();
        return new OptionPage(CeleritasExtraOptionPages.CLOUDS,
            TextComponent.literal(Translations.format("celeritasextra.option.page.clouds")),
            ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> cloudsGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> cloudsOption = booleanOption("options.renderClouds",
            (opts, v) -> opts.renderSettings.clouds = v,
            opts -> opts.renderSettings.clouds);
        BooleanSupplier cloudsOn = () -> cloudsOption.getValue();

        OptionImpl<CeleritasExtraGameOptions, Boolean> modernCloudsOption = booleanOption(
            "celeritasextra.option.modern_clouds",
            (opts, v) -> opts.renderSettings.modernClouds = v,
            opts -> opts.renderSettings.modernClouds,
            OptionFlag.REQUIRES_ASSET_RELOAD,
            () -> cloudsOn.getAsBoolean() && ModernCloudAssets.isAvailable());

        groups.add(group("groups/clouds/0")
            .add(cloudsOption)
            .add(modernCloudsOption)
            .build());

        groups.add(group("groups/clouds/1")
            .add(sliderOption("sodium-extra.option.cloud_height",
                CeleritasExtraGameOptions.RenderSettings.USE_WORLD_CLOUD_HEIGHT, 384, 16,
                v -> TextComponent.literal(v < 0
                    ? Translations.format("generator.default")
                    : Translations.format("sodium-extra.units.blocks", v)),
                (opts, v) -> opts.renderSettings.cloudHeight = v,
                opts -> opts.renderSettings.cloudHeight,
                cloudsOn))
            .add(sliderOption("sodium-extra.option.cloud_distance",
                0, 128, 1, quantityOrDefault("options.chunks", "generator.default"),
                (opts, v) -> opts.renderSettings.cloudDistance = v,
                opts -> opts.renderSettings.cloudDistance,
                cloudsOn, OptionImpact.HIGH))
            .add(sliderOption("options.cloud_scale",
                CeleritasExtraGameOptions.RenderSettings.CLOUD_SCALE_MIN,
                CeleritasExtraGameOptions.RenderSettings.CLOUD_SCALE_MAX,
                1, v -> TextComponent.literal(String.format(Locale.ROOT, "%.2fx",
                    (float) v / CeleritasExtraGameOptions.RenderSettings.CLOUD_SCALE_VANILLA)),
                (opts, v) -> opts.renderSettings.cloudScale = v,
                opts -> opts.renderSettings.cloudScale,
                cloudsOn))
            .add(OptionDefaults.register(OptionImpl
                .createBuilder(CeleritasExtraGameOptions.CloudTranslucency.class, celeritasExtraOpts)
                .setId(optionId("cloud_translucency", CeleritasExtraGameOptions.CloudTranslucency.class,
                    OptionContext.NONE))
                .setName(TextComponent.literal(Translations.format("options.mode_cloud_translucency")))
                .setTooltip(TextComponent.literal(Translations.format("options.mode_cloud_translucency.tooltip")))
                .setControl(option -> new CyclingControl<>(option, CeleritasExtraGameOptions.CloudTranslucency.class,
                    new TextComponent[]{
                        TextComponent.literal(CeleritasExtraGameOptions.CloudTranslucency.DEFAULT.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.CloudTranslucency.ALWAYS.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.CloudTranslucency.NEVER.getLocalizedName())
                    }))
                .setBinding((opts, value) -> opts.renderSettings.cloudTranslucency = value,
                    opts -> opts.renderSettings.cloudTranslucency)
                .setEnabledPredicate(cloudsOn)
                .build(), CeleritasExtraGameOptions.CloudTranslucency.DEFAULT))
            .build());

        return groups;
    }

    public static OptionPage fog() {
        var groups = fogGroups();
        return new OptionPage(CeleritasExtraOptionPages.FOG,
            TextComponent.literal(Translations.format("celeritasextra.option.page.fog")), ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> fogGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> fogOption = booleanOption(
            "sodium-extra.option.fog_type.atmospheric",
            (opts, v) -> opts.renderSettings.fog = v,
            opts -> opts.renderSettings.fog);
        BooleanSupplier fogOn = () -> fogOption.getValue();

        groups.add(group("groups/fog/0")
            .add(fogOption)
            .add(sliderOption("sodium-extra.option.fog_start",
                0, 200, 10, ControlValueFormatter.percentage(),
                (opts, v) -> opts.renderSettings.fogStart = v,
                opts -> opts.renderSettings.fogStart,
                fogOn))
            .add(sliderOption("sodium-extra.option.fog_distance",
                0, 32, 1, quantityOrDefault("options.chunks", "generator.default"),
                (opts, v) -> opts.renderSettings.fogDistance = v,
                opts -> opts.renderSettings.fogDistance,
                fogOn))
            .build());

        groups.add(group("groups/fog/1")
            .add(booleanOption("options.void_fog",
                (opts, v) -> opts.detailSettings.voidFog = v,
                opts -> opts.detailSettings.voidFog))
            .build());

        return groups;
    }

    public static OptionPage dimensionFog() {
        var groups = dimensionFogGroups();
        return new OptionPage(CeleritasExtraOptionPages.DIMENSION_FOG,
            TextComponent.literal(Translations.format("celeritasextra.option.page.dimension_fog")),
            ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> dimensionFogGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        // Include vanilla, registered mod dimensions, saved overrides, and the current server dimension.
        Set<Integer> dimensions = new TreeSet<>(List.of(-1, 0, 1));
        dimensions.addAll(Arrays.asList(DimensionManager.getStaticDimensionIDs()));
        dimensions.addAll(celeritasExtraOpts.getData().renderSettings.dimensionFogOverrides.keySet());
        if (Minecraft.getMinecraft().world != null)
            dimensions.add(Minecraft.getMinecraft().world.provider.getDimension());
        for (int dimension : dimensions) {
            String dimensionName = switch (dimension) {
                case -1 -> Translations.format("options.dimensions.minecraft.the_nether");
                case 0 -> Translations.format("options.dimensions.minecraft.overworld");
                case 1 -> Translations.format("options.dimensions.minecraft.the_end");
                default -> DimensionManager.isDimensionRegistered(dimension)
                    ? DimensionManager.getProviderType(dimension).getName()
                    : Integer.toString(dimension);
            };
            dimensionName += " (" + dimension + ")";
            var context = new OptionContext(dimensionName, "dimension/" + dimension + "/");
            var override = OptionDefaults.register(OptionImpl.createBuilder(boolean.class, celeritasExtraOpts)
                .setId(optionId("fog_override", boolean.class, context))
                .setName(TextComponent
                    .literal(Translations.format("celeritasextra.option.dimension_fog_override", dimensionName)))
                .setTooltip(
                    TextComponent.literal(Translations.format("celeritasextra.option.dimension_fog_override.tooltip")))
                .setControl(TickBoxControl::new)
                .setBinding((opts, value) -> opts.renderSettings.dimensionFog(dimension).override = value,
                    opts -> opts.renderSettings.dimensionFog(dimension).override)
                .build(), false);
            BooleanSupplier overriding = override::getValue;
            var enabled = booleanOption("sodium-extra.option.fog_type.atmospheric",
                "sodium-extra.option.fog_type.atmospheric.tooltip",
                (opts, value) -> opts.renderSettings.dimensionFog(dimension).fog = value,
                opts -> opts.renderSettings.dimensionFog(dimension).fog, null, null, overriding, context);
            BooleanSupplier customFogOn = () -> override.getValue() && enabled.getValue();
            var dimensionGroup = group("groups/dimension_fog/" + dimension).add(override).add(enabled)
                .add(sliderOption("sodium-extra.option.fog_start", 0, 200, 10, ControlValueFormatter.percentage(),
                    (opts, value) -> opts.renderSettings.dimensionFog(dimension).start = value,
                    opts -> opts.renderSettings.dimensionFog(dimension).start, customFogOn, null, null, context))
                .add(sliderOption("sodium-extra.option.fog_distance", 0, 32, 1,
                    quantityOrDefault("options.chunks", "generator.default"),
                    (opts, value) -> opts.renderSettings.dimensionFog(dimension).distance = value,
                    opts -> opts.renderSettings.dimensionFog(dimension).distance, customFogOn, null, null, context))
                .build();
            OptionSections.annotate(dimensionGroup, new OptionSections.Section("dimension/" + dimension,
                TextComponent.literal(dimensionName), true, true, OptionSections.DIMENSIONS));
            groups.add(dimensionGroup);
        }
        return groups;
    }

    public static OptionPage entities() {
        var groups = entitiesGroups();
        return new OptionPage(CeleritasExtraOptionPages.ENTITIES,
            TextComponent.literal(Translations.format("celeritasextra.option.page.entities")),
            ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> entitiesGroups() {
        List<OptionGroup> groups = new ArrayList<>();
        groups.add(OptionGroup.createBuilder().add(booleanOption("celeritasextra.option.item_vertex_cache",
            (opts, v) -> opts.renderSettings.itemVertexCache = v, opts -> opts.renderSettings.itemVertexCache))
            .build());

        OptionImpl<CeleritasExtraGameOptions, Boolean> itemFramesOption = booleanOption("item.frame.name",
            (opts, v) -> opts.renderSettings.itemFrames = v,
            opts -> opts.renderSettings.itemFrames);
        BooleanSupplier itemFramesOn = () -> itemFramesOption.getValue();
        var threeFaces = booleanOption("celeritasextra.option.item_frame_three_faces",
            (opts, value) -> opts.renderSettings.itemFrameThreeFaceCulling = value,
            opts -> opts.renderSettings.itemFrameThreeFaceCulling, itemFramesOn);

        groups.add(group("groups/entities/0")
            .add(itemFramesOption)
            .add(threeFaces)
            .add(sliderOption("celeritasextra.option.item_frame_three_face_distance", 2, 16, 1,
                value -> TextComponent.literal(Translations.format("sodium-extra.units.blocks", value)),
                (opts, value) -> opts.renderSettings.itemFrameThreeFaceDistance = value,
                opts -> opts.renderSettings.itemFrameThreeFaceDistance,
                () -> itemFramesOn.getAsBoolean() && threeFaces.getValue()))
            .add(sliderOption("celeritasextra.option.item_frame_lod_distance",
                0, 256, 1, quantityOrDefault("sodium-extra.units.blocks", "options.off"),
                (opts, v) -> opts.renderSettings.itemFrameLodDistance = v,
                opts -> opts.renderSettings.itemFrameLodDistance,
                itemFramesOn, OptionImpact.LOW))
            .add(booleanOption("celeritasextra.option.map_back_face_culling",
                (opts, v) -> opts.renderSettings.mapBackFaceCulling = v,
                opts -> opts.renderSettings.mapBackFaceCulling, itemFramesOn))
            .add(booleanOption("sodium-extra.option.item_frame_name_tag",
                (opts, v) -> opts.renderSettings.itemFrameNameTag = v,
                opts -> opts.renderSettings.itemFrameNameTag,
                itemFramesOn))
            .build());

        groups.add(group("groups/entities/1")
            .add(sliderOption("celeritasextra.option.entity_render_distance",
                0, 256, 1, quantityOrDefault("sodium-extra.units.blocks", "generator.default"),
                (opts, v) -> opts.renderSettings.entityRenderDistance = v,
                opts -> opts.renderSettings.entityRenderDistance))
            .add(booleanOption("entity.ArmorStand.name",
                (opts, v) -> opts.renderSettings.armorStands = v,
                opts -> opts.renderSettings.armorStands))
            .add(booleanOption("entity.Painting.name",
                (opts, v) -> opts.renderSettings.paintings = v,
                opts -> opts.renderSettings.paintings))
            .add(booleanOption("sodium-extra.option.player_name_tag",
                (opts, v) -> opts.renderSettings.playerNameTag = v,
                opts -> opts.renderSettings.playerNameTag))
            .build());

        return groups;
    }

    public static OptionPage blocks() {
        var groups = blocksGroups();
        return new OptionPage(CeleritasExtraOptionPages.BLOCKS,
            TextComponent.literal(Translations.format("celeritasextra.option.page.block_rendering")),
            ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> blocksGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> beaconsOption = booleanOption("sodium-extra.option.beacon_beam",
            (opts, v) -> opts.renderSettings.beacons = v,
            opts -> opts.renderSettings.beacons);
        BooleanSupplier beaconsOn = () -> beaconsOption.getValue();

        groups.add(group("groups/blocks/0")
            .add(sliderOption("celeritasextra.option.tile_entity_render_distance",
                0, 256, 1, quantityOrDefault("sodium-extra.units.blocks", "generator.default"),
                (opts, v) -> opts.renderSettings.tileEntityRenderDistance = v,
                opts -> opts.renderSettings.tileEntityRenderDistance))
            .add(booleanOption("celeritasextra.option.sign_text_culling",
                (opts, v) -> opts.renderSettings.signTextCulling = v,
                opts -> opts.renderSettings.signTextCulling))
            .add(booleanOption("celeritasextra.option.chest_meshing",
                (opts, v) -> opts.renderSettings.chestMeshing = v,
                opts -> opts.renderSettings.chestMeshing,
                OptionFlag.REQUIRES_RENDERER_RELOAD))
            .add(booleanOption("celeritasextra.option.modded_chest_meshing",
                (opts, v) -> opts.renderSettings.moddedChestMeshing = v,
                opts -> opts.renderSettings.moddedChestMeshing,
                OptionFlag.REQUIRES_RENDERER_RELOAD))
            .build());

        groups.add(group("groups/blocks/1")
            .add(beaconsOption)
            .add(booleanOption("sodium-extra.option.limit_beacon_beam_height",
                (opts, v) -> opts.renderSettings.limitBeaconBeamHeight = v,
                opts -> opts.renderSettings.limitBeaconBeamHeight,
                beaconsOn))
            .build());

        groups.add(group("groups/blocks/2")
            .add(booleanOption("tile.pistonBase.name",
                (opts, v) -> opts.renderSettings.pistons = v,
                opts -> opts.renderSettings.pistons))
            .add(booleanOption("sodium-extra.option.enchanting_table_book",
                (opts, v) -> opts.renderSettings.enchantingTableBooks = v,
                opts -> opts.renderSettings.enchantingTableBooks))
            .build());

        groups.add(group("groups/blocks/3")
            .add(booleanOption("sodium-extra.option.light_updates",
                (opts, v) -> opts.renderSettings.lightUpdates = v,
                opts -> opts.renderSettings.lightUpdates,
                OptionImpact.HIGH))
            .build());

        groups.add(group("groups/blocks/colors").add(booleanOption("sodium-extra.option.biome_colors",
            (opts, v) -> opts.detailSettings.biomeColors = v,
            opts -> opts.detailSettings.biomeColors,
            OptionFlag.REQUIRES_RENDERER_RELOAD)).build());
        return groups;
    }

    public static OptionPage overlay() {
        var groups = overlayGroups();
        return new OptionPage(CeleritasExtraOptionPages.OVERLAY,
            TextComponent.literal(Translations.format("celeritasextra.option.page.overlay")),
            ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> overlayGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        var showMemory = booleanOption("celeritasextra.option.show_memory",
            (opts, value) -> opts.extraSettings.showMemory = value, opts -> opts.extraSettings.showMemory);
        var showClock = booleanOption("celeritasextra.option.show_local_time",
            (opts, value) -> opts.extraSettings.showLocalTime = value, opts -> opts.extraSettings.showLocalTime);

        OptionImpl<CeleritasExtraGameOptions, Boolean> showFpsOption = booleanOption("sodium-extra.option.show_fps",
            (opts, v) -> opts.extraSettings.showFps = v,
            opts -> opts.extraSettings.showFps);
        BooleanSupplier fpsOn = () -> showFpsOption.getValue();

        OptionImpl<CeleritasExtraGameOptions, Boolean> steadyHudOption = booleanOption(
            "sodium-extra.option.steady_debug_hud",
            (opts, v) -> opts.extraSettings.steadyDebugHud = v,
            opts -> opts.extraSettings.steadyDebugHud);
        BooleanSupplier steadyHudOn = () -> steadyHudOption.getValue();

        groups.add(group("groups/overlay/0")
            .add(showFpsOption)
            .add(booleanOption("sodium-extra.option.show_fps_extended",
                (opts, v) -> opts.extraSettings.showFPSExtended = v,
                opts -> opts.extraSettings.showFPSExtended,
                fpsOn))
            .build());

        groups.add(group("groups/overlay/1")
            .add(booleanOption("sodium-extra.option.show_coordinates",
                (opts, v) -> opts.extraSettings.showCoords = v,
                opts -> opts.extraSettings.showCoords))
            .add(booleanOption("celeritasextra.option.ignore_reduced_debug_info",
                (opts, v) -> opts.extraSettings.ignoreReducedDebugInfo = v,
                opts -> opts.extraSettings.ignoreReducedDebugInfo))
            .build());

        groups.add(group("groups/overlay/memory")
            .add(showMemory)
            .add(booleanOption("celeritasextra.option.show_memory_extended",
                (opts, value) -> opts.extraSettings.showMemoryExtended = value,
                opts -> opts.extraSettings.showMemoryExtended,
                showMemory::getValue))
            .build());

        groups.add(group("groups/overlay/information")
            .add(showClock)
            .add(booleanOption("celeritasextra.option.use_12_hour_clock",
                (opts, value) -> opts.extraSettings.use12HourClock = value, opts -> opts.extraSettings.use12HourClock,
                showClock::getValue))
            .add(booleanOption("celeritasextra.option.show_world_day",
                (opts, value) -> opts.extraSettings.showWorldDay = value, opts -> opts.extraSettings.showWorldDay))
            .add(booleanOption("celeritasextra.option.show_session_time",
                (opts, value) -> opts.extraSettings.showSessionTime = value,
                opts -> opts.extraSettings.showSessionTime))
            .build());

        groups.add(group("groups/overlay/world")
            .add(booleanOption("celeritasextra.option.show_entity_count",
                (opts, value) -> opts.extraSettings.showEntityCount = value,
                opts -> opts.extraSettings.showEntityCount))
            .add(booleanOption("celeritasextra.option.show_rendered_entities",
                (opts, value) -> opts.extraSettings.showRenderedEntities = value,
                opts -> opts.extraSettings.showRenderedEntities))
            .add(booleanOption("celeritasextra.option.show_biome",
                (opts, value) -> opts.extraSettings.showBiome = value, opts -> opts.extraSettings.showBiome))
            .build());

        groups.add(group("groups/overlay/2")
            .add(OptionDefaults.register(OptionImpl
                .createBuilder(CeleritasExtraGameOptions.OverlayCorner.class, celeritasExtraOpts)
                .setId(optionId("overlay_corner", CeleritasExtraGameOptions.OverlayCorner.class, OptionContext.NONE))
                .setName(TextComponent.literal(Translations.format("sodium-extra.option.overlay_corner")))
                .setTooltip(TextComponent.literal(Translations.format("sodium-extra.option.overlay_corner.tooltip")))
                .setControl(option -> new CyclingControl<>(option, CeleritasExtraGameOptions.OverlayCorner.class,
                    new TextComponent[]{
                        TextComponent.literal(CeleritasExtraGameOptions.OverlayCorner.TOP_LEFT.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.OverlayCorner.TOP_RIGHT.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.OverlayCorner.BOTTOM_LEFT.getLocalizedName()),
                        TextComponent.literal(CeleritasExtraGameOptions.OverlayCorner.BOTTOM_RIGHT.getLocalizedName())
                    }))
                .setBinding((opts, value) -> opts.extraSettings.overlayCorner = value,
                    opts -> opts.extraSettings.overlayCorner)
                .build(), CeleritasExtraGameOptions.OverlayCorner.TOP_LEFT))
            .add(OptionDefaults
                .register(OptionImpl.createBuilder(CeleritasExtraGameOptions.TextContrast.class, celeritasExtraOpts)
                    .setId(optionId("text_contrast", CeleritasExtraGameOptions.TextContrast.class, OptionContext.NONE))
                    .setName(TextComponent.literal(Translations.format("sodium-extra.option.text_contrast")))
                    .setTooltip(TextComponent.literal(Translations.format("sodium-extra.option.text_contrast.tooltip")))
                    .setControl(option -> new CyclingControl<>(option, CeleritasExtraGameOptions.TextContrast.class,
                        new TextComponent[]{
                            TextComponent.literal(CeleritasExtraGameOptions.TextContrast.NONE.getLocalizedName()),
                            TextComponent.literal(CeleritasExtraGameOptions.TextContrast.BACKGROUND.getLocalizedName()),
                            TextComponent.literal(CeleritasExtraGameOptions.TextContrast.SHADOW.getLocalizedName())
                        }))
                    .setBinding((opts, value) -> opts.extraSettings.textContrast = value,
                        opts -> opts.extraSettings.textContrast)
                    .build(), CeleritasExtraGameOptions.TextContrast.SHADOW))
            .build());

        for (var line : CeleritasExtraGameOptions.HudLine.values()) {
            var colors = group("groups/overlay/colors/" + line.name().toLowerCase(Locale.ROOT));
            var context = new OptionContext("", line.category() + "/");
            for (int channel = 0; channel < 3; channel++) {
                int component = channel;
                colors.add(sliderOption(
                    CeleritasExtraGameOptions.HudLine.CHANNEL_LABELS[channel],
                    0, 255, 1, ControlValueFormatter.number(),
                    (opts, value) -> opts.extraSettings.setHudColor(line, component, value),
                    opts -> opts.extraSettings.hudColor(line, component), null, null, null, context));
            }
            groups.add(colors.build());
        }
        groups.add(group("groups/overlay/3")
            .add(steadyHudOption)
            .add(sliderOption("sodium-extra.option.steady_debug_hud_refresh_interval",
                CeleritasExtraGameOptions.ExtraSettings.STEADY_DEBUG_HUD_REFRESH_MIN,
                CeleritasExtraGameOptions.ExtraSettings.STEADY_DEBUG_HUD_REFRESH_MAX,
                1, v -> TextComponent.literal(Translations.format("sodium-extra.units.ticks", v)),
                (opts, v) -> opts.extraSettings.steadyDebugHudRefreshInterval = v,
                opts -> opts.extraSettings.steadyDebugHudRefreshInterval,
                steadyHudOn))
            .build());

        return groups;
    }

    public static OptionPage misc() {
        var groups = miscGroups();
        return new OptionPage(CeleritasExtraOptionPages.MISC,
            TextComponent.literal(Translations.format("sodium-extra.option.extras")), ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> miscGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> toastsOption = booleanOption("sodium-extra.option.toasts",
            (opts, v) -> opts.extraSettings.toasts = v,
            opts -> opts.extraSettings.toasts);
        BooleanSupplier toastsOn = () -> toastsOption.getValue();

        groups.add(group("groups/misc/0")
            .add(sliderOption("celeritasextra.option.menu_fps_limit", 0, 240, 1,
                quantityOrDefault("sodium-extra.overlay.fps", "celeritasextra.option.menu_fps_limit.default"),
                (opts, value) -> opts.extraSettings.menuFpsLimit = value,
                opts -> opts.extraSettings.menuFpsLimit))
            .add(sliderOption("celeritasextra.option.inactive_fps_limit", 0, 120, 1,
                quantityOrDefault("sodium-extra.overlay.fps", "options.off"),
                (opts, value) -> opts.extraSettings.inactiveFpsLimit = value,
                opts -> opts.extraSettings.inactiveFpsLimit))
            .add(sliderOption("celeritasextra.option.minimized_fps_limit", 0, 120, 1,
                quantityOrDefault("sodium-extra.overlay.fps", "options.off"),
                (opts, value) -> opts.extraSettings.minimizedFpsLimit = value,
                opts -> opts.extraSettings.minimizedFpsLimit))
            .build());

        groups.add(group("groups/misc/1")
            .add(toastsOption)
            .add(booleanOption("sodium-extra.option.advancement_toast",
                (opts, v) -> opts.extraSettings.toastAdvancement = v,
                opts -> opts.extraSettings.toastAdvancement,
                toastsOn))
            .add(booleanOption("sodium-extra.option.recipe_toast",
                (opts, v) -> opts.extraSettings.toastRecipe = v,
                opts -> opts.extraSettings.toastRecipe,
                toastsOn))
            .add(booleanOption("sodium-extra.option.tutorial_toast",
                (opts, v) -> opts.extraSettings.toastTutorial = v,
                opts -> opts.extraSettings.toastTutorial,
                toastsOn))
            .add(booleanOption("sodium-extra.option.system_toast",
                (opts, v) -> opts.extraSettings.toastSystem = v,
                opts -> opts.extraSettings.toastSystem,
                toastsOn))
            .build());

        groups.add(group("groups/misc/2")
            .add(booleanOption("celeritasextra.option.show_undo_button",
                (opts, value) -> opts.extraSettings.showUndoButton = value,
                opts -> opts.extraSettings.showUndoButton))
            .add(booleanOption("celeritasextra.option.show_reset_button",
                (opts, value) -> opts.extraSettings.showResetButton = value,
                opts -> opts.extraSettings.showResetButton))
            .addConditionally(com.sumirelabs.celeritasextra.compat.CeleritasGuiCompatibility.hasControllerGui(),
                () -> booleanOption("celeritasextra.option.use_new_gui",
                    (opts, value) -> opts.extraSettings.useNewGui = value,
                    opts -> opts.extraSettings.useNewGui))
            .addConditionally(com.sumirelabs.celeritasextra.compat.CeleritasGuiCompatibility.hasControllerGui(),
                () -> OptionDefaults.register(OptionImpl
                    .createBuilder(CeleritasExtraGameOptions.TabGroupCollapse.class, celeritasExtraOpts)
                    .setId(optionId("tab_group_collapse", CeleritasExtraGameOptions.TabGroupCollapse.class,
                        OptionContext.NONE))
                    .setName(TextComponent.literal(Translations.format("celeritasextra.option.tab_group_collapse")))
                    .setTooltip(
                        TextComponent.literal(Translations.format("celeritasextra.option.tab_group_collapse.tooltip")))
                    .setControl(option -> new CyclingControl<>(option, CeleritasExtraGameOptions.TabGroupCollapse.class,
                        Arrays.stream(CeleritasExtraGameOptions.TabGroupCollapse.values())
                            .map(value -> TextComponent.literal(value.getLocalizedName()))
                            .toArray(TextComponent[]::new)))
                    .setBinding((opts, value) -> opts.extraSettings.tabGroupCollapse = value,
                        opts -> opts.extraSettings.tabGroupCollapse)
                    .build(), CeleritasExtraGameOptions.TabGroupCollapse.MANUAL))
            .addConditionally(com.sumirelabs.celeritasextra.compat.CeleritasGuiCompatibility.hasNativeSearch(),
                () -> booleanOption("celeritasextra.option.replace_search_with_rso",
                    (opts, value) -> opts.extraSettings.replaceSearchWithRso = value,
                    opts -> opts.extraSettings.replaceSearchWithRso))
            .add(booleanOption("celeritasextra.option.mod_name_tooltip",
                (opts, v) -> opts.extraSettings.modNameTooltip = v,
                opts -> opts.extraSettings.modNameTooltip))
            .add(booleanOption("sodium-extra.option.prevent_shaders",
                (opts, v) -> opts.renderSettings.preventShaders = v,
                opts -> opts.renderSettings.preventShaders))
            .build());

        return groups;
    }

    /**
     * Builds the Zoom page: the zoom key's behavior and level, how it eases in and out, and how the camera behaves
     * while zoomed. Every setting greys out while zooming is off, and each curve while its time is instant.
     */
    private static List<OptionGroup> zoomGroups() {
        List<OptionGroup> groups = new ArrayList<>();

        OptionImpl<CeleritasExtraGameOptions, Boolean> zoomOption = booleanOption("celeritasextra.option.zoom",
            (opts, v) -> opts.zoomSettings.zoom = v,
            opts -> opts.zoomSettings.zoom);
        BooleanSupplier zoomOn = () -> zoomOption.getValue();

        groups.add(group("groups/zoom/0")
            .add(zoomOption)
            .add(cyclingOption("celeritasextra.option.zoom_key_mode", CeleritasExtraGameOptions.ZoomKeyMode.class,
                CeleritasExtraGameOptions.ZoomKeyMode::getLocalizedName,
                (opts, v) -> opts.zoomSettings.keyMode = v,
                opts -> opts.zoomSettings.keyMode,
                zoomOn))
            .add(sliderOption("celeritasextra.option.zoom_level",
                CeleritasExtraGameOptions.ZoomSettings.LEVEL_MIN, CeleritasExtraGameOptions.ZoomSettings.LEVEL_MAX, 1,
                v -> TextComponent.literal(v + "x"),
                (opts, v) -> opts.zoomSettings.level = v,
                opts -> opts.zoomSettings.level,
                zoomOn))
            .add(booleanOption("celeritasextra.option.scroll_zoom",
                (opts, v) -> opts.zoomSettings.scrollZoom = v,
                opts -> opts.zoomSettings.scrollZoom,
                zoomOn))
            .build());

        OptionImpl<CeleritasExtraGameOptions, Integer> zoomInTime = sliderOption("celeritasextra.option.zoom_in_time",
            0, CeleritasExtraGameOptions.ZoomSettings.TIME_MAX, CeleritasExtraGameOptions.ZoomSettings.TIME_STEP,
            zoomTime(),
            (opts, v) -> opts.zoomSettings.zoomInTime = v,
            opts -> opts.zoomSettings.zoomInTime,
            zoomOn);
        OptionImpl<CeleritasExtraGameOptions, Integer> zoomOutTime = sliderOption(
            "celeritasextra.option.zoom_out_time",
            0, CeleritasExtraGameOptions.ZoomSettings.TIME_MAX, CeleritasExtraGameOptions.ZoomSettings.TIME_STEP,
            zoomTime(),
            (opts, v) -> opts.zoomSettings.zoomOutTime = v,
            opts -> opts.zoomSettings.zoomOutTime,
            zoomOn);
        groups.add(group("groups/zoom/1")
            .add(zoomInTime)
            .add(cyclingOption("celeritasextra.option.zoom_in_curve", ZoomCurve.class, ZoomCurve::getLocalizedName,
                (opts, v) -> opts.zoomSettings.zoomInCurve = v,
                opts -> opts.zoomSettings.zoomInCurve,
                () -> zoomOn.getAsBoolean() && zoomInTime.getValue() > 0))
            .add(zoomOutTime)
            .add(cyclingOption("celeritasextra.option.zoom_out_curve", ZoomCurve.class, ZoomCurve::getLocalizedName,
                (opts, v) -> opts.zoomSettings.zoomOutCurve = v,
                opts -> opts.zoomSettings.zoomOutCurve,
                () -> zoomOn.getAsBoolean() && zoomOutTime.getValue() > 0))
            .build());

        groups.add(group("groups/zoom/2")
            .add(sliderOption("celeritasextra.option.zoom_sensitivity", 0, 100, 10, ControlValueFormatter.percentage(),
                (opts, v) -> opts.zoomSettings.relativeSensitivity = v,
                opts -> opts.zoomSettings.relativeSensitivity,
                zoomOn))
            .add(booleanOption("celeritasextra.option.zoom_view_bobbing",
                (opts, v) -> opts.zoomSettings.relativeViewBobbing = v,
                opts -> opts.zoomSettings.relativeViewBobbing,
                zoomOn))
            .add(booleanOption("celeritasextra.option.zoom_cinematic_camera",
                (opts, v) -> opts.zoomSettings.cinematicCamera = v,
                opts -> opts.zoomSettings.cinematicCamera,
                zoomOn))
            .add(booleanOption("celeritasextra.option.zoom_hand",
                (opts, v) -> opts.zoomSettings.zoomHand = v,
                opts -> opts.zoomSettings.zoomHand,
                zoomOn))
            .add(booleanOption("celeritasextra.option.zoom_hide_hud",
                (opts, v) -> opts.zoomSettings.hideHud = v,
                opts -> opts.zoomSettings.hideHud,
                zoomOn))
            .build());

        return groups;
    }

    /** Shows a zoom time in seconds, or as instant at zero. */
    private static ControlValueFormatter zoomTime() {
        return value -> TextComponent.literal(value == 0
            ? Translations.format("celeritasextra.option.zoom_time.instant")
            : Translations.format("celeritasextra.units.seconds", String.format(Locale.ROOT, "%.2f", value / 1000.0)));
    }

    /**
     * Enum choice cycling through every constant of {@code type}, named and described by {@code translationKey}
     * and its {@code .tooltip} suffix.
     */
    private static <E extends Enum<E>> OptionImpl<CeleritasExtraGameOptions, E> cyclingOption(String translationKey,
        Class<E> type, Function<E, String> label,
        BiConsumer<CeleritasExtraGameOptions, E> setter,
        Function<CeleritasExtraGameOptions, E> getter,
        BooleanSupplier enabled) {
        TextComponent[] names = Arrays.stream(type.getEnumConstants())
            .map(value -> TextComponent.literal(label.apply(value)))
            .toArray(TextComponent[]::new);
        return OptionDefaults.register(OptionImpl.createBuilder(type, celeritasExtraOpts)
            .setId(optionId(translationKey, type, OptionContext.NONE))
            .setName(TextComponent.literal(Translations.format(translationKey)))
            .setTooltip(TextComponent.literal(Translations.format(Translations.tooltipKey(translationKey))))
            .setControl(option -> new CyclingControl<>(option, type, names))
            .setBinding(setter, getter)
            .setEnabledPredicate(enabled)
            .build(), getter.apply(new CeleritasExtraGameOptions()));
    }

}
