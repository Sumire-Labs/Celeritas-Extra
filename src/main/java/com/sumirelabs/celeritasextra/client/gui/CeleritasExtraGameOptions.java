/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.io.File;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.lwjgl.opengl.Display;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.client.VisibilityRules.ExemptionCache;
import com.sumirelabs.celeritasextra.client.particle.ParticleClassRegistry;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.zoom.ZoomCurve;
import com.sumirelabs.celeritasextra.compat.window.WindowCompat;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.config.Configuration;

/**
 * Central store for all Celeritas Extra configuration values.
 * <p>
 * Settings are grouped into typed holder classes ({@link AnimationSettings}, {@link ParticleSettings},
 * {@link DetailSettings}, {@link RenderSettings}, {@link ExtraSettings}, {@link ZoomSettings}) and persisted to a Forge
 * {@code .cfg} file via {@link Configuration}. Simple boolean and integer options are declared through
 * the {@link BooleanProperty} and {@link IntProperty} tables, while enum-valued and list-valued options
 * are handled explicitly in {@link #loadFromConfig()} and {@link #writeChanges()}.
 * <p>
 * Enum options are stored by their ordinal, so the declaration order of the enum constants is part of
 * the on-disk format and must not be reordered.
 */
public class CeleritasExtraGameOptions {

    private static final String CAT_ANIMATION = "animation";
    private static final String CAT_PARTICLE = "particle";
    private static final String CAT_PARTICLE_CLASSES = "particle_classes";
    private static final String CAT_DETAIL = "detail";
    private static final String CAT_RENDER = "render";
    private static final String CAT_EXTRA = "extra";
    private static final String CAT_ZOOM = "zoom";

    public final AnimationSettings animationSettings = new AnimationSettings();
    public final ParticleSettings particleSettings = new ParticleSettings();
    public final DetailSettings detailSettings = new DetailSettings();
    public final RenderSettings renderSettings = new RenderSettings();
    public final ExtraSettings extraSettings = new ExtraSettings();
    public final ZoomSettings zoomSettings = new ZoomSettings();
    private final List<BooleanProperty> booleanProperties = Arrays.asList(
        // Animation settings
        new BooleanProperty(CAT_ANIMATION, "animation", true, "Enable/disable all animations",
            v -> animationSettings.animation = v, () -> animationSettings.animation),
        new BooleanProperty(CAT_ANIMATION, "water", true, "Enable/disable water animations",
            v -> animationSettings.water = v, () -> animationSettings.water),
        new BooleanProperty(CAT_ANIMATION, "lava", true, "Enable/disable lava animations",
            v -> animationSettings.lava = v, () -> animationSettings.lava),
        new BooleanProperty(CAT_ANIMATION, "fire", true, "Enable/disable fire animations",
            v -> animationSettings.fire = v, () -> animationSettings.fire),
        new BooleanProperty(CAT_ANIMATION, "portal", true, "Enable/disable portal animations",
            v -> animationSettings.portal = v, () -> animationSettings.portal),
        new BooleanProperty(CAT_ANIMATION, "blockAnimations", true, "Enable/disable block animations",
            v -> animationSettings.blockAnimations = v, () -> animationSettings.blockAnimations),
        // Particle settings
        new BooleanProperty(CAT_PARTICLE, "particles", true, "Enable/disable all particles",
            v -> particleSettings.particles = v, () -> particleSettings.particles),
        new BooleanProperty(CAT_PARTICLE, "rainSplash", true, "Enable/disable rain splash particles",
            v -> particleSettings.rainSplash = v, () -> particleSettings.rainSplash),
        new BooleanProperty(CAT_PARTICLE, "blockBreak", true, "Enable/disable block break particles",
            v -> particleSettings.blockBreak = v, () -> particleSettings.blockBreak),
        new BooleanProperty(CAT_PARTICLE, "blockBreaking", true, "Enable/disable block breaking particles",
            v -> particleSettings.blockBreaking = v, () -> particleSettings.blockBreaking),
        new BooleanProperty(CAT_EXTRA, "useNewGui", true, "Use the new RSO-style Celeritas GUI",
            v -> extraSettings.useNewGui = v, () -> extraSettings.useNewGui),
        new BooleanProperty(CAT_EXTRA, "replaceSearchWithRso", true,
            "Replace Celeritas's built-in search with Reese's Sodium Options search",
            v -> extraSettings.replaceSearchWithRso = v, () -> extraSettings.replaceSearchWithRso),
        // Detail settings
        new BooleanProperty(CAT_DETAIL, "sky", true, "Enable/disable sky rendering",
            v -> detailSettings.sky = v, () -> detailSettings.sky),
        new BooleanProperty(CAT_DETAIL, "stars", true, "Enable/disable star rendering",
            v -> detailSettings.stars = v, () -> detailSettings.stars),
        new BooleanProperty(CAT_DETAIL, "rainSnow", true, "Enable/disable rain and snow rendering",
            v -> detailSettings.rainSnow = v, () -> detailSettings.rainSnow),
        new BooleanProperty(CAT_DETAIL, "rainSnowCulling", true, "Cull rain and snow columns outside the view frustum",
            v -> detailSettings.rainSnowCulling = v, () -> detailSettings.rainSnowCulling),
        new BooleanProperty(CAT_DETAIL, "biomeColors", true, "Enable/disable biome-specific colors",
            v -> detailSettings.biomeColors = v, () -> detailSettings.biomeColors),
        new BooleanProperty(CAT_DETAIL, "skyColors", true, "Enable/disable biome-based sky colors",
            v -> detailSettings.skyColors = v, () -> detailSettings.skyColors),
        new BooleanProperty(CAT_DETAIL, "voidFog", true, "Enable/disable void fog",
            v -> detailSettings.voidFog = v, () -> detailSettings.voidFog),
        // Render settings
        new BooleanProperty(CAT_RENDER, "fog", true, "Enable/disable fog rendering",
            v -> renderSettings.fog = v, () -> renderSettings.fog),
        new BooleanProperty(CAT_RENDER, "clouds", true, "Enable/disable cloud rendering",
            v -> renderSettings.clouds = v, () -> renderSettings.clouds),
        new BooleanProperty(CAT_RENDER, "modernClouds", false,
            "Use the Minecraft 1.21.6 cloud texture (downloaded by AssetMover 2.5)",
            v -> renderSettings.modernClouds = v, () -> renderSettings.modernClouds),
        new BooleanProperty(CAT_RENDER, "lightUpdates", true, "Enable/disable light updates",
            v -> renderSettings.lightUpdates = v, () -> renderSettings.lightUpdates),
        new BooleanProperty(CAT_RENDER, "itemFrames", true, "Enable/disable item frame rendering",
            v -> renderSettings.itemFrames = v, () -> renderSettings.itemFrames),
        new BooleanProperty(CAT_RENDER, "itemFrameThreeFaceCulling", true,
            "Cull hidden exterior faces of supported blocks in distant item frames",
            v -> renderSettings.itemFrameThreeFaceCulling = v, () -> renderSettings.itemFrameThreeFaceCulling),
        new BooleanProperty(CAT_RENDER, "signTextCulling", true, "Skip sign text when viewed from behind",
            v -> renderSettings.signTextCulling = v, () -> renderSettings.signTextCulling),
        new BooleanProperty(CAT_RENDER, "mapBackFaceCulling", true, "Skip framed maps when viewed from behind",
            v -> renderSettings.mapBackFaceCulling = v, () -> renderSettings.mapBackFaceCulling),
        new BooleanProperty(CAT_RENDER, "chestMeshing", true,
            "Draw closed vanilla chests as part of the terrain while their lids are still (Celeritas only)",
            v -> renderSettings.chestMeshing = v, () -> renderSettings.chestMeshing),
        new BooleanProperty(CAT_RENDER, "moddedChestMeshing", true,
            "Also draw modded chests as part of the terrain, learning each kind as it is first seen (Celeritas only)",
            v -> renderSettings.moddedChestMeshing = v, () -> renderSettings.moddedChestMeshing),
        new BooleanProperty(CAT_RENDER, "itemVertexCache", true,
            "Reuse static item vertices, drawing from GPU buffers when supported (bypassed for native caches, Iris and dynamic/tinted geometry)",
            v -> renderSettings.itemVertexCache = v, () -> renderSettings.itemVertexCache),
        new BooleanProperty(CAT_RENDER, "armorStands", true, "Enable/disable armor stand rendering",
            v -> renderSettings.armorStands = v, () -> renderSettings.armorStands),
        new BooleanProperty(CAT_RENDER, "paintings", true, "Enable/disable painting rendering",
            v -> renderSettings.paintings = v, () -> renderSettings.paintings),
        new BooleanProperty(CAT_RENDER, "pistons", true, "Enable/disable piston animation rendering",
            v -> renderSettings.pistons = v, () -> renderSettings.pistons),
        new BooleanProperty(CAT_RENDER, "beacons", true, "Enable/disable beacon beam rendering",
            v -> renderSettings.beacons = v, () -> renderSettings.beacons),
        new BooleanProperty(CAT_RENDER, "limitBeaconBeamHeight", false, "Limit beacon beam to world height",
            v -> renderSettings.limitBeaconBeamHeight = v, () -> renderSettings.limitBeaconBeamHeight),
        new BooleanProperty(CAT_RENDER, "enchantingTableBooks", true, "Enable/disable enchanting table book rendering",
            v -> renderSettings.enchantingTableBooks = v, () -> renderSettings.enchantingTableBooks),
        new BooleanProperty(CAT_RENDER, "playerNameTag", true, "Enable/disable player name tag rendering",
            v -> renderSettings.playerNameTag = v, () -> renderSettings.playerNameTag),
        new BooleanProperty(CAT_RENDER, "itemFrameNameTag", true, "Enable/disable item frame name tag rendering",
            v -> renderSettings.itemFrameNameTag = v, () -> renderSettings.itemFrameNameTag),
        new BooleanProperty(CAT_RENDER, "preventShaders", false, "Prevent accidental shader activation",
            v -> renderSettings.preventShaders = v, () -> renderSettings.preventShaders),
        // Extra settings
        new BooleanProperty(CAT_EXTRA, "showUndoButton", true, "Show per-option Undo buttons",
            v -> extraSettings.showUndoButton = v, () -> extraSettings.showUndoButton),
        new BooleanProperty(CAT_EXTRA, "showResetButton", true, "Show per-option Reset to Default buttons",
            v -> extraSettings.showResetButton = v, () -> extraSettings.showResetButton),
        new BooleanProperty(CAT_EXTRA, "showFps", false, "Show FPS overlay",
            v -> extraSettings.showFps = v, () -> extraSettings.showFps),
        new BooleanProperty(CAT_EXTRA, "showFPSExtended", true, "Show extended FPS info (average/1% low/0.1% low)",
            v -> extraSettings.showFPSExtended = v, () -> extraSettings.showFPSExtended),
        new BooleanProperty(CAT_EXTRA, "showCoords", false, "Show coordinates overlay",
            v -> extraSettings.showCoords = v, () -> extraSettings.showCoords),
        new BooleanProperty(CAT_EXTRA, "showMemory", false, "Show JVM heap usage overlay (used/max MiB)",
            v -> extraSettings.showMemory = v, () -> extraSettings.showMemory),
        new BooleanProperty(CAT_EXTRA, "showMemoryExtended", true,
            "Show used and maximum heap alongside its percentage",
            v -> extraSettings.showMemoryExtended = v, () -> extraSettings.showMemoryExtended),
        new BooleanProperty(CAT_EXTRA, "showLocalTime", false, "Show local clock time",
            v -> extraSettings.showLocalTime = v, () -> extraSettings.showLocalTime),
        new BooleanProperty(CAT_EXTRA, "use12HourClock", false, "Use a 12-hour local clock",
            v -> extraSettings.use12HourClock = v, () -> extraSettings.use12HourClock),
        new BooleanProperty(CAT_EXTRA, "showWorldDay", false, "Show world age in days",
            v -> extraSettings.showWorldDay = v, () -> extraSettings.showWorldDay),
        new BooleanProperty(CAT_EXTRA, "showSessionTime", false,
            "Show time in the current world session, excluding pauses",
            v -> extraSettings.showSessionTime = v, () -> extraSettings.showSessionTime),
        new BooleanProperty(CAT_EXTRA, "showEntityCount", false, "Show the loaded entity count",
            v -> extraSettings.showEntityCount = v, () -> extraSettings.showEntityCount),
        new BooleanProperty(CAT_EXTRA, "showRenderedEntities", false, "Show unique entity render submissions per frame",
            v -> extraSettings.showRenderedEntities = v, () -> extraSettings.showRenderedEntities),
        new BooleanProperty(CAT_EXTRA, "showBiome", false, "Show the current biome",
            v -> extraSettings.showBiome = v, () -> extraSettings.showBiome),
        new BooleanProperty(CAT_EXTRA, "ignoreReducedDebugInfo", false, "Ignore reduced debug info gamerule",
            v -> extraSettings.ignoreReducedDebugInfo = v, () -> extraSettings.ignoreReducedDebugInfo),
        new BooleanProperty(CAT_EXTRA, "steadyDebugHud", ExtraSettings.STEADY_DEBUG_HUD_DEFAULT,
            "Reduce F3 debug screen update frequency",
            v -> extraSettings.steadyDebugHud = v, () -> extraSettings.steadyDebugHud),
        new BooleanProperty(CAT_EXTRA, "useAdaptiveSync", false, "Enable adaptive VSync (swap interval -1)",
            v -> extraSettings.useAdaptiveSync = v, () -> extraSettings.useAdaptiveSync),
        new BooleanProperty(CAT_EXTRA, "toasts", true, "Master toggle for toast pop-ups",
            v -> extraSettings.toasts = v, () -> extraSettings.toasts),
        new BooleanProperty(CAT_EXTRA, "toastAdvancement", true, "Show advancement toasts",
            v -> extraSettings.toastAdvancement = v, () -> extraSettings.toastAdvancement),
        new BooleanProperty(CAT_EXTRA, "toastRecipe", true, "Show recipe toasts",
            v -> extraSettings.toastRecipe = v, () -> extraSettings.toastRecipe),
        new BooleanProperty(CAT_EXTRA, "toastTutorial", true, "Show tutorial toasts",
            v -> extraSettings.toastTutorial = v, () -> extraSettings.toastTutorial),
        new BooleanProperty(CAT_EXTRA, "toastSystem", true, "Show system toasts",
            v -> extraSettings.toastSystem = v, () -> extraSettings.toastSystem),
        new BooleanProperty(CAT_EXTRA, "modNameTooltip", false,
            "Show the source mod's name at the bottom of item tooltips",
            v -> extraSettings.modNameTooltip = v, () -> extraSettings.modNameTooltip),
        // Zoom settings
        new BooleanProperty(CAT_ZOOM, "zoom", true, "Zoom in while the zoom key (C by default) is held or toggled on",
            v -> zoomSettings.zoom = v, () -> zoomSettings.zoom),
        new BooleanProperty(CAT_ZOOM, "scrollZoom", true, "Zoom further in and out with the mouse wheel while zoomed",
            v -> zoomSettings.scrollZoom = v, () -> zoomSettings.scrollZoom),
        new BooleanProperty(CAT_ZOOM, "relativeViewBobbing", true, "Shrink view bobbing as the view zooms in",
            v -> zoomSettings.relativeViewBobbing = v, () -> zoomSettings.relativeViewBobbing),
        new BooleanProperty(CAT_ZOOM, "cinematicCamera", false, "Move the camera smoothly while zoomed",
            v -> zoomSettings.cinematicCamera = v, () -> zoomSettings.cinematicCamera),
        new BooleanProperty(CAT_ZOOM, "zoomHand", false, "Zoom the held item along with the view",
            v -> zoomSettings.zoomHand = v, () -> zoomSettings.zoomHand),
        new BooleanProperty(CAT_ZOOM, "hideHud", false, "Hide the HUD while zoomed",
            v -> zoomSettings.hideHud = v, () -> zoomSettings.hideHud));
    private final List<IntProperty> intProperties = Arrays.asList(
        new IntProperty(CAT_RENDER, "fogStart", 100, 0, 200, "Fog start distance percentage (100 = default)",
            v -> renderSettings.fogStart = v, () -> renderSettings.fogStart),
        new IntProperty(CAT_RENDER, "fogDistance", 0, 0, 32, "Fog distance in chunks (0 = use render distance)",
            v -> renderSettings.fogDistance = v, () -> renderSettings.fogDistance),
        new IntProperty(CAT_RENDER, "cloudHeight", RenderSettings.USE_WORLD_CLOUD_HEIGHT,
            RenderSettings.USE_WORLD_CLOUD_HEIGHT, 384,
            "Cloud height (-16 = use the current dimension's default)",
            v -> renderSettings.cloudHeight = v, () -> renderSettings.cloudHeight),
        new IntProperty(CAT_RENDER, "cloudDistance", 0, 0, 128,
            "Cloud render distance in chunks (0 = use render distance)",
            v -> renderSettings.cloudDistance = v, () -> renderSettings.cloudDistance),
        new IntProperty(CAT_RENDER, "cloudScale", RenderSettings.CLOUD_SCALE_VANILLA,
            RenderSettings.CLOUD_SCALE_MIN, RenderSettings.CLOUD_SCALE_MAX,
            "Cloud scale (1 = 0.25x, 4 = vanilla, 16 = 4.00x)",
            v -> renderSettings.cloudScale = v, () -> renderSettings.cloudScale),
        new IntProperty(CAT_RENDER, "itemFrameLodDistance", 3, 0, 256,
            "Item frame LOD distance in blocks (0 = off; default 3)",
            v -> renderSettings.itemFrameLodDistance = v, () -> renderSettings.itemFrameLodDistance),
        new IntProperty(CAT_RENDER, "itemFrameThreeFaceDistance", 4, 2, 16,
            "Minimum distance for item-frame block face culling",
            v -> renderSettings.itemFrameThreeFaceDistance = v, () -> renderSettings.itemFrameThreeFaceDistance),
        new IntProperty(CAT_RENDER, "entityRenderDistance", 0, 0, 256, "Entity render distance in blocks (0 = vanilla)",
            v -> renderSettings.entityRenderDistance = v, () -> renderSettings.entityRenderDistance),
        new IntProperty(CAT_RENDER, "tileEntityRenderDistance", 0, 0, 256,
            "Tile entity render distance in blocks (0 = vanilla)",
            v -> renderSettings.tileEntityRenderDistance = v, () -> renderSettings.tileEntityRenderDistance),
        new IntProperty(CAT_EXTRA, "menuFpsLimit", 0, 0, 240, "FPS limit outside a world (0 = vanilla)",
            v -> extraSettings.menuFpsLimit = v, () -> extraSettings.menuFpsLimit),
        new IntProperty(CAT_EXTRA, "inactiveFpsLimit", 0, 0, 120, "Unfocused FPS limit (0 = off)",
            v -> extraSettings.inactiveFpsLimit = v, () -> extraSettings.inactiveFpsLimit),
        new IntProperty(CAT_EXTRA, "minimizedFpsLimit", 0, 0, 120, "Minimized FPS limit (0 = off)",
            v -> extraSettings.minimizedFpsLimit = v, () -> extraSettings.minimizedFpsLimit),
        new IntProperty(CAT_DETAIL, "totalStars", 1500, 500, 32000, "Number of stars to render",
            v -> detailSettings.totalStars = v, () -> detailSettings.totalStars),
        new IntProperty(CAT_EXTRA, "steadyDebugHudRefreshInterval",
            ExtraSettings.STEADY_DEBUG_HUD_REFRESH_DEFAULT,
            ExtraSettings.STEADY_DEBUG_HUD_REFRESH_MIN,
            ExtraSettings.STEADY_DEBUG_HUD_REFRESH_MAX,
            "F3 debug screen refresh interval in ticks",
            v -> extraSettings.steadyDebugHudRefreshInterval = v, () -> extraSettings.steadyDebugHudRefreshInterval),
        new IntProperty(CAT_ZOOM, "level", ZoomSettings.LEVEL_DEFAULT, ZoomSettings.LEVEL_MIN, ZoomSettings.LEVEL_MAX,
            "How many times the view is magnified when zooming",
            v -> zoomSettings.level = v, () -> zoomSettings.level),
        new IntProperty(CAT_ZOOM, "zoomInTime", ZoomSettings.ZOOM_IN_TIME_DEFAULT, 0, ZoomSettings.TIME_MAX,
            "Time to zoom in, in milliseconds (0 = instant)",
            v -> zoomSettings.zoomInTime = v, () -> zoomSettings.zoomInTime),
        new IntProperty(CAT_ZOOM, "zoomOutTime", ZoomSettings.ZOOM_OUT_TIME_DEFAULT, 0, ZoomSettings.TIME_MAX,
            "Time to zoom back out, in milliseconds (0 = instant)",
            v -> zoomSettings.zoomOutTime = v, () -> zoomSettings.zoomOutTime),
        new IntProperty(CAT_ZOOM, "relativeSensitivity", 100, 0, 100,
            "How far mouse sensitivity follows the zoom, in percent (100 = the view moves on screen as unzoomed)",
            v -> zoomSettings.relativeSensitivity = v, () -> zoomSettings.relativeSensitivity));
    private Configuration config;

    /** Shared Forge GUI backing store; callers must synchronize live options after editing it. */
    public Configuration forgeConfiguration() {
        return config;
    }

    /** Applies values edited by Forge's GuiConfig without re-reading stale values from disk. */
    public void applyForgeConfiguration() {
        loadFromConfig();
        writeChanges();
    }

    /**
     * Loads options from the given config file, falling back to defaults on any error.
     * <p>
     * A successful load is saved afterwards when Forge added missing defaults. A failed load returns
     * a fresh defaults object and deliberately does not persist a partially populated state.
     *
     * @param file the {@code .cfg} file to read
     * @return a fully populated options instance backed by {@code file}
     */
    public static CeleritasExtraGameOptions load(File file) {
        CeleritasExtraGameOptions options = new CeleritasExtraGameOptions();
        options.config = new Configuration(file);

        try {
            options.config.load();
            options.loadFromConfig();
            if (options.config.hasChanged()) {
                options.config.save();
            }
            return options;
        } catch (Exception e) {
            CeleritasExtraMod.LOGGER.error("Could not load config, falling back to defaults!", e);
            CeleritasExtraGameOptions defaults = new CeleritasExtraGameOptions();
            defaults.config = options.config;
            return defaults;
        }
    }

    /**
     * Populates every setting from the loaded {@link Configuration}, including the declarative
     * boolean/int tables, the ordinal-encoded enum options, and the particle class filter lists.
     */
    private void loadFromConfig() {
        booleanProperties.forEach(p -> p.load(config));
        intProperties.forEach(p -> p.load(config));
        for (var line : HudLine.values())
            for (int channel = 0; channel < 3; channel++)
                extraSettings.setHudColor(line, channel, config.getInt(HudLine.CHANNELS[channel], line.category(),
                    255, 0, 255, "HUD text color channel"));

        detailSettings.sun = config.getBoolean("sun", CAT_DETAIL, true, "Render the sun");
        detailSettings.moon = config.getBoolean("moon", CAT_DETAIL, true, "Render the moon");
        config.getCategory(CAT_DETAIL).remove("sunMoon");
        renderSettings.entityDistanceExemptions = config.getStringList("entityDistanceExemptions", CAT_RENDER,
            renderSettings.entityDistanceExemptions,
            "Classes exempt from entity distance culling; package.* is supported");
        renderSettings.tileEntityDistanceExemptions = config.getStringList("tileEntityDistanceExemptions", CAT_RENDER,
            renderSettings.tileEntityDistanceExemptions,
            "Classes exempt from tile entity distance culling; package.* is supported");
        renderSettings.chestMeshingExclusions = config.getStringList("chestMeshingExclusions", CAT_RENDER,
            renderSettings.chestMeshingExclusions,
            "Block entity classes never drawn as part of the terrain; package.* is supported");
        renderSettings.chestMeshingTextures = config.getStringList("chestMeshingTextures", CAT_RENDER,
            new String[0], "Textures of modded chests drawn as part of the terrain (auto-populated)");
        for (String category : config.getCategoryNames()) {
            if (!category.startsWith("dimension_fog_"))
                continue;
            try {
                int dimension = Integer.parseInt(category.substring("dimension_fog_".length()));
                DimensionFogSettings fog = renderSettings.dimensionFog(dimension);
                fog.override = config.getBoolean("override", category, false, "Override global atmospheric fog");
                fog.fog = config.getBoolean("fog", category, fog.fog, "Enable atmospheric fog");
                fog.start = config.getInt("start", category, fog.start, 0, 200, "Fog start percentage");
                fog.distance = config.getInt("distance", category, fog.distance, 0, 32,
                    "Fog distance in chunks (0 = vanilla)");
            } catch (NumberFormatException ignored) {
                CeleritasExtraMod.LOGGER.warn("Ignoring invalid dimension fog category: {}", category);
            }
        }

        // Enum properties
        renderSettings.cloudTranslucency = CloudTranslucency.values()[config.getInt("cloudTranslucency", CAT_RENDER, 0,
            0, CloudTranslucency.values().length - 1, "Cloud translucency mode (0 = Default, 1 = Always, 2 = Never)")];
        extraSettings.overlayCorner = OverlayCorner.values()[config.getInt("overlayCorner", CAT_EXTRA, 0, 0,
            OverlayCorner.values().length - 1,
            "Overlay corner position (0=TopLeft, 1=TopRight, 2=BottomLeft, 3=BottomRight)")];
        extraSettings.textContrast = TextContrast.values()[config.getInt("textContrast", CAT_EXTRA, 2, 0,
            TextContrast.values().length - 1, "Text contrast mode (0=None, 1=Background, 2=Shadow)")];
        extraSettings.tabGroupCollapse = TabGroupCollapse.values()[config.getInt("tabGroupCollapse", CAT_EXTRA, 1, 0,
            TabGroupCollapse.values().length - 1,
            "Mod tab groups in the new GUI (0=All Expanded, 1=Manual, 2=Selected Group)")];
        extraSettings.collapsedTabGroups.clear();
        extraSettings.collapsedTabGroups.addAll(Arrays.asList(config.getStringList("collapsedTabGroups", CAT_EXTRA,
            new String[0], "Mod tab groups collapsed in the new GUI")));
        zoomSettings.keyMode = ZoomKeyMode.values()[config.getInt("keyMode", CAT_ZOOM, 0, 0,
            ZoomKeyMode.values().length - 1, "Zoom key behavior (0=Hold, 1=Toggle)")];
        zoomSettings.zoomInCurve = ZoomCurve.values()[config.getInt("zoomInCurve", CAT_ZOOM,
            ZoomSettings.CURVE_DEFAULT.ordinal(), 0, ZoomCurve.values().length - 1,
            "Zoom-in curve (" + ZoomCurve.describeOrdinals() + ")")];
        zoomSettings.zoomOutCurve = ZoomCurve.values()[config.getInt("zoomOutCurve", CAT_ZOOM,
            ZoomSettings.CURVE_DEFAULT.ordinal(), 0, ZoomCurve.values().length - 1,
            "Zoom-out curve (" + ZoomCurve.describeOrdinals() + ")")];

        // Particle class filter
        String[] disabledClasses = config.getStringList("disabledClasses", CAT_PARTICLE_CLASSES,
            new String[0], "List of disabled particle class names");
        ParticleClassRegistry.getInstance().loadDisabledClasses(disabledClasses);
        ParticleClassRegistry.getInstance()
            .loadSpawnPercentages(config.getStringList("spawnPercentages", CAT_PARTICLE_CLASSES,
                new String[0], "Per-class spawn percentages: full.class.Name|percentage (0-100)"));

        String[] discoveredClasses = config.getStringList("discoveredClasses", CAT_PARTICLE_CLASSES,
            new String[0], "Cached list of discovered particle classes (auto-populated)");
        ParticleClassRegistry.getInstance().loadDiscoveredClasses(discoveredClasses);
    }

    /**
     * Writes all current setting values back to the config file and saves it.
     * <p>
     * Mirrors {@link #loadFromConfig()}: the boolean/int tables, ordinal-encoded enums, and the
     * particle class filter lists are all flushed, after which the {@link ParticleClassRegistry} is
     * marked clean.
     */
    public void writeChanges() {
        renderSettings.invalidateExemptions();
        booleanProperties.forEach(p -> p.save(config));
        intProperties.forEach(p -> p.save(config));
        for (var line : HudLine.values())
            for (int channel = 0; channel < 3; channel++)
                config.get(line.category(), HudLine.CHANNELS[channel], 255, "HUD text color channel", 0, 255)
                    .set(extraSettings.hudColor(line, channel));
        config.get(CAT_DETAIL, "sun", true).set(detailSettings.sun);
        config.get(CAT_DETAIL, "moon", true).set(detailSettings.moon);
        config.get(CAT_RENDER, "entityDistanceExemptions", new String[0]).set(renderSettings.entityDistanceExemptions);
        config.get(CAT_RENDER, "tileEntityDistanceExemptions", new String[0])
            .set(renderSettings.tileEntityDistanceExemptions);
        config.get(CAT_RENDER, "chestMeshingExclusions", new String[0]).set(renderSettings.chestMeshingExclusions);
        setChestMeshingTextures();
        renderSettings.dimensionFogOverrides.forEach((dimension, fog) -> {
            String category = "dimension_fog_" + dimension;
            config.get(category, "override", false).set(fog.override);
            config.get(category, "fog", true).set(fog.fog);
            config.get(category, "start", 100, "Fog start percentage", 0, 200).set(fog.start);
            config.get(category, "distance", 0, "Fog distance in chunks (0 = vanilla)", 0, 32).set(fog.distance);
        });

        // Enum properties
        config.get(CAT_RENDER, "cloudTranslucency", 0).set(renderSettings.cloudTranslucency.ordinal());
        config.get(CAT_EXTRA, "overlayCorner", 0).set(extraSettings.overlayCorner.ordinal());
        config.get(CAT_EXTRA, "textContrast", 2).set(extraSettings.textContrast.ordinal());
        config.get(CAT_EXTRA, "tabGroupCollapse", 1).set(extraSettings.tabGroupCollapse.ordinal());
        setCollapsedTabGroups();
        config.get(CAT_ZOOM, "keyMode", 0).set(zoomSettings.keyMode.ordinal());
        config.get(CAT_ZOOM, "zoomInCurve", ZoomSettings.CURVE_DEFAULT.ordinal()).set(zoomSettings.zoomInCurve.ordinal());
        config.get(CAT_ZOOM, "zoomOutCurve", ZoomSettings.CURVE_DEFAULT.ordinal())
            .set(zoomSettings.zoomOutCurve.ordinal());

        // Particle class filter
        config.get(CAT_PARTICLE_CLASSES, "disabledClasses", new String[0])
            .set(ParticleClassRegistry.getInstance().getDisabledClassesArray());
        config.get(CAT_PARTICLE_CLASSES, "discoveredClasses", new String[0])
            .set(ParticleClassRegistry.getInstance().getDiscoveredClassesArray());
        config.get(CAT_PARTICLE_CLASSES, "spawnPercentages", new String[0])
            .set(ParticleClassRegistry.getInstance().getSpawnPercentagesArray());

        config.save();
        ParticleClassRegistry.getInstance().markClean();
    }

    /**
     * Saves only the collapsed tab groups: the player changes them by clicking the tab rail, outside Apply.
     */
    public void saveCollapsedTabGroups() {
        setCollapsedTabGroups();
        config.save();
    }

    private void setCollapsedTabGroups() {
        config.get(CAT_EXTRA, "collapsedTabGroups", new String[0])
            .set(extraSettings.collapsedTabGroups.toArray(new String[0]));
    }

    /**
     * Saves only the learned chest textures, which chest meshing adds as it sees them.
     */
    public void saveChestMeshingTextures() {
        setChestMeshingTextures();
        config.save();
    }

    private void setChestMeshingTextures() {
        config.get(CAT_RENDER, "chestMeshingTextures", new String[0]).set(renderSettings.chestMeshingTextures);
    }

    /**
     * Overlay corner positions for FPS/coordinate/memory display
     */
    public enum OverlayCorner {

        TOP_LEFT("sodium-extra.option.overlay_corner.top_left"), TOP_RIGHT(
            "sodium-extra.option.overlay_corner.top_right"), BOTTOM_LEFT(
                "sodium-extra.option.overlay_corner.bottom_left"), BOTTOM_RIGHT(
                    "sodium-extra.option.overlay_corner.bottom_right");

        private final String translationKey;

        OverlayCorner(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getLocalizedName() {
            return Translations.format(this.translationKey);
        }

    }

    /**
     * Text contrast modes controlling how overlay text is drawn for readability against the world.
     * - NONE: plain text with no backing
     * - BACKGROUND: a translucent rectangle drawn behind the text
     * - SHADOW: a drop shadow behind the glyphs
     */
    public enum TextContrast {

        NONE("sodium-extra.option.text_contrast.none"), BACKGROUND(
            "sodium-extra.option.text_contrast.background"), SHADOW("sodium-extra.option.text_contrast.shadow");

        private final String translationKey;

        TextContrast(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getLocalizedName() {
            return Translations.format(this.translationKey);
        }

    }

    /**
     * How the new GUI's tab rail shows each mod's group of tabs, as Reese's Sodium Options' collapse modes.
     */
    public enum TabGroupCollapse {

        ALL_EXPANDED("celeritasextra.option.tab_group_collapse.all_expanded", RsoConfig.TabHeaderCollapseMode.ALL_EXPANDED),
        MANUAL("celeritasextra.option.tab_group_collapse.manual", RsoConfig.TabHeaderCollapseMode.MANUAL),
        SELECTED_GROUP("celeritasextra.option.tab_group_collapse.selected_group",
            RsoConfig.TabHeaderCollapseMode.SELECTED_GROUP);

        private final String translationKey;
        private final RsoConfig.TabHeaderCollapseMode mode;

        TabGroupCollapse(String translationKey, RsoConfig.TabHeaderCollapseMode mode) {
            this.translationKey = translationKey;
            this.mode = mode;
        }

        public String getLocalizedName() {
            return Translations.format(this.translationKey);
        }

        public RsoConfig.TabHeaderCollapseMode mode() {
            return this.mode;
        }

    }

    /**
     * How the zoom key works: zoom while it is held, or press it once to zoom and again to stop.
     */
    public enum ZoomKeyMode {

        HOLD("celeritasextra.option.zoom_key_mode.hold"), TOGGLE("celeritasextra.option.zoom_key_mode.toggle");

        private final String translationKey;

        ZoomKeyMode(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getLocalizedName() {
            return Translations.format(this.translationKey);
        }

    }

    /**
     * Vertical sync (frame presentation) modes selectable from the options UI.
     * - OFF: no vsync; frames are presented as fast as they render
     * - ON: standard vsync; frames are capped to the display refresh rate
     * - ADAPTIVE: vsync that disengages below the refresh rate to reduce stutter, requiring driver
     * support for {@code GLX_EXT_swap_control_tear} / {@code WGL_EXT_swap_control_tear}
     */
    public enum VerticalSyncOption {

        OFF("options.off"), ON("options.on"), ADAPTIVE("sodium-extra.option.use_adaptive_sync.name");

        private final String translationKey;

        VerticalSyncOption(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getLocalizedName() {
            return Translations.format(this.translationKey);
        }

        /**
         * Returns only the VSync options supported by the current GPU/driver.
         * Uses SDL's swap-interval support.
         */
        public static VerticalSyncOption[] getAvailableOptions() {
            boolean adaptiveSupported = WindowCompat.supportsAdaptiveVsync();
            if (adaptiveSupported) {
                return values();
            } else {
                return new VerticalSyncOption[]{OFF, ON};
            }
        }

        /**
         * Derives the active mode from the adaptive-sync flag and the vanilla vsync setting.
         *
         * @param opts the options holding the adaptive-sync preference
         * @return the mode reflecting the game's present configuration
         */
        public static VerticalSyncOption getCurrent(CeleritasExtraGameOptions opts) {
            if (!Minecraft.getMinecraft().gameSettings.enableVsync) {
                return OFF;
            }
            return opts.extraSettings.useAdaptiveSync ? ADAPTIVE : ON;
        }

        /**
         * Applies the selected mode, updating the adaptive-sync flag, the vanilla vsync setting, and
         * the live display, then persisting the vanilla options.
         *
         * @param opts  the options whose adaptive-sync flag is updated
         * @param value the mode to apply; ADAPTIVE silently falls back to ON when the driver lacks
         *              tear-control support
         */
        public static void apply(CeleritasExtraGameOptions opts, VerticalSyncOption value) {
            var mc = Minecraft.getMinecraft();
            switch (value) {
                case OFF -> {
                    opts.extraSettings.useAdaptiveSync = false;
                    mc.gameSettings.enableVsync = false;
                }
                case ON -> {
                    opts.extraSettings.useAdaptiveSync = false;
                    mc.gameSettings.enableVsync = true;
                }
                case ADAPTIVE -> {
                    boolean supported = WindowCompat.supportsAdaptiveVsync();
                    opts.extraSettings.useAdaptiveSync = supported;
                    mc.gameSettings.enableVsync = true;
                }
            }
            Display.setVSyncEnabled(mc.gameSettings.enableVsync);
            mc.gameSettings.saveOptions();
        }

    }

    /**
     * Screen mode options: Windowed, Borderless Fullscreen, Exclusive Fullscreen.
     * Borderless uses Cleanroom's ForgeEarlyConfig preference and is only offered on Cleanroom.
     */
    public enum ScreenMode {

        WINDOWED("sodium.extras.options.screen.windowed"), BORDERLESS(
            "sodium.extras.options.screen.borderless"), FULLSCREEN("options.fullscreen");

        private final String translationKey;

        ScreenMode(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getLocalizedName() {
            return Translations.format(this.translationKey);
        }

        /**
         * Gets the current screen mode from the live display state.
         */
        public static ScreenMode getCurrent(CeleritasExtraGameOptions opts) {
            if (WindowCompat.isBorderless()) {
                return BORDERLESS;
            }
            Minecraft minecraft = Minecraft.getMinecraft();
            return Display.isFullscreen() || minecraft.isFullScreen() ? FULLSCREEN : WINDOWED;
        }

        /**
         * Sets the screen mode by updating Cleanroom's ForgeEarlyConfig and toggling fullscreen as needed.
         */
        public static void apply(CeleritasExtraGameOptions opts, ScreenMode mode) {
            var mc = Minecraft.getMinecraft();
            var previous = getCurrent(opts);
            if (previous == mode)
                return;

            if (previous != WINDOWED) {
                mc.toggleFullscreen();
            }

            saveBorderlessPreference(mode);
            if (mode != WINDOWED)
                mc.toggleFullscreen();
            mc.gameSettings.saveOptions();
        }

        /** Persist the Cleanroom preference separately from Minecraft's fullscreen flag. */
        static void saveBorderlessPreference(ScreenMode mode) {
            WindowCompat.saveBorderlessPreference(mode == BORDERLESS);
        }

    }

    /**
     * Cloud translucency modes controlling when clouds fade to translucent.
     * - DEFAULT: clouds turn translucent above the configured cloud height, as in vanilla
     * - ALWAYS: clouds are always translucent
     * - NEVER: clouds are never translucent
     */
    public enum CloudTranslucency {

        DEFAULT("celeritasextra.option.cloud_translucency.default"), ALWAYS(
            "celeritasextra.option.cloud_translucency.always"), NEVER("celeritasextra.option.cloud_translucency.never");

        private final String translationKey;

        CloudTranslucency(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getLocalizedName() {
            return Translations.format(this.translationKey);
        }

    }

    /**
     * Toggles for texture animations, with a master {@code animation} switch that gates the finer
     * water, lava, fire, portal, and general block-animation controls.
     */
    public static class AnimationSettings {

        public boolean animation = true;
        public boolean water = true;
        public boolean lava = true;
        public boolean fire = true;
        public boolean portal = true;
        public boolean blockAnimations = true;

    }

    /**
     * Toggles for particle effects, with a master {@code particles} switch and finer controls for
     * rain-splash, block-break, and block-breaking particles.
     */
    public static class ParticleSettings {

        public boolean particles = true;
        public boolean rainSplash = true;
        public boolean blockBreak = true;
        public boolean blockBreaking = true;

    }

    /**
     * Toggles for celestial and environmental detail rendering (sky, stars, sun/moon, weather, biome
     * and sky colors, and void fog) plus the {@code totalStars} count.
     */
    public static class DetailSettings {

        public boolean sky = true;
        public boolean stars = true;
        public boolean sun = true;
        public boolean moon = true;
        public boolean rainSnow = true;
        public boolean rainSnowCulling = true;
        public boolean biomeColors = true;
        public boolean skyColors = true;
        public boolean voidFog = true;
        public int totalStars = 1500;

    }

    /**
     * World-rendering toggles and tuning values: fog, clouds (height, distance, scale, translucency),
     * light updates, and per-entity/block-entity render switches such as item frames, armor stands,
     * paintings, pistons, and beacon beams.
     */
    public static class RenderSettings {

        /** Slider sentinel meaning "preserve WorldProvider#getCloudHeight()". */
        public static final int USE_WORLD_CLOUD_HEIGHT = -16;
        public static final int CLOUD_SCALE_MIN = 1;
        /** Internal scale value corresponding to the vanilla 1.00x cloud size. */
        public static final int CLOUD_SCALE_VANILLA = 4;
        public static final int CLOUD_SCALE_MAX = 16;

        public boolean fog = true;
        public int fogStart = 100;
        public int fogDistance = 0;
        public boolean clouds = true;
        public boolean modernClouds = false;
        public int cloudHeight = USE_WORLD_CLOUD_HEIGHT;
        public int cloudDistance = 0;
        public CloudTranslucency cloudTranslucency = CloudTranslucency.DEFAULT;
        public int cloudScale = CLOUD_SCALE_VANILLA;
        public boolean lightUpdates = true;
        public boolean itemFrames = true;
        public int itemFrameLodDistance = 3;
        public boolean itemFrameThreeFaceCulling = true;
        public int itemFrameThreeFaceDistance = 4;
        public boolean signTextCulling = true;
        public boolean mapBackFaceCulling = true;
        public boolean chestMeshing = true;
        public boolean moddedChestMeshing = true;
        public boolean itemVertexCache = true;
        public int entityRenderDistance;
        public int tileEntityRenderDistance;
        public String[] entityDistanceExemptions = {"net.minecraft.entity.boss.EntityDragon"};
        public String[] tileEntityDistanceExemptions = {"net.minecraft.tileentity.TileEntityBeacon"};
        public String[] chestMeshingExclusions = {};
        public String[] chestMeshingTextures = {};
        private final ExemptionCache entityExemptions = new ExemptionCache();
        private final ExemptionCache tileExemptions = new ExemptionCache();
        private final ExemptionCache chestExclusions = new ExemptionCache();

        public boolean isEntityDistanceExempt(Class<?> type) {
            return entityExemptions.matches(type, entityDistanceExemptions);
        }

        public boolean isTileEntityDistanceExempt(Class<?> type) {
            return tileExemptions.matches(type, tileEntityDistanceExemptions);
        }

        public boolean isChestMeshingExcluded(Class<?> type) {
            return chestExclusions.matches(type, chestMeshingExclusions);
        }

        private void invalidateExemptions() {
            entityExemptions.invalidate();
            tileExemptions.invalidate();
            chestExclusions.invalidate();
        }
        public final Map<Integer, DimensionFogSettings> dimensionFogOverrides = new TreeMap<>();

        public DimensionFogSettings dimensionFog(int dimension) {
            return dimensionFogOverrides.computeIfAbsent(dimension,
                id -> new DimensionFogSettings(fog, fogStart, fogDistance));
        }

        public ResolvedFog resolveFog(int dimension) {
            DimensionFogSettings setting = dimensionFogOverrides.get(dimension);
            return setting != null && setting.override
                ? new ResolvedFog(setting.fog, setting.start, setting.distance)
                : new ResolvedFog(fog, fogStart, fogDistance);
        }
        public boolean armorStands = true;
        public boolean paintings = true;
        public boolean pistons = true;
        public boolean beacons = true;
        public boolean limitBeaconBeamHeight = false;
        public boolean enchantingTableBooks = true;
        public boolean playerNameTag = true;
        public boolean itemFrameNameTag = true;
        public boolean preventShaders = false;

    }

    public record ResolvedFog(boolean enabled, int start, int distance) {
    }

    public static final class DimensionFogSettings {

        public boolean override;
        public boolean fog;
        public int start;
        public int distance;

        public DimensionFogSettings(boolean fog, int start, int distance) {
            this.fog = fog;
            this.start = start;
            this.distance = distance;
        }

    }

    /**
     * Miscellaneous quality-of-life settings: the FPS/coordinate/memory overlay with its placement and
     * contrast, accessibility options (adaptive vsync, steady debug HUD), toast toggles, and the
     * mod-name tooltip.
     */
    public static class ExtraSettings {

        public static final boolean STEADY_DEBUG_HUD_DEFAULT = true;
        public static final int STEADY_DEBUG_HUD_REFRESH_MIN = 1;
        public static final int STEADY_DEBUG_HUD_REFRESH_DEFAULT = 1;
        public static final int STEADY_DEBUG_HUD_REFRESH_MAX = 20;

        public boolean showFps = false;
        public boolean replaceSearchWithRso = true;
        public boolean useNewGui = true;
        public boolean showUndoButton = true;
        public boolean showResetButton = true;
        public boolean showFPSExtended = true;
        public boolean showCoords = false;
        public boolean showMemory = false;
        public boolean showMemoryExtended = true;
        public boolean showLocalTime = false;
        public boolean use12HourClock = false;
        public boolean showWorldDay = false;
        public boolean showSessionTime = false;
        public boolean showEntityCount = false;
        public boolean showRenderedEntities = false;
        public boolean showBiome = false;
        private final Map<HudLine, int[]> hudColors = new EnumMap<>(HudLine.class);

        public int hudColor(HudLine line, int channel) {
            var rgb = hudColors.get(line);
            return rgb == null ? 255 : rgb[channel];
        }

        public void setHudColor(HudLine line, int channel, int value) {
            hudColors.computeIfAbsent(line, key -> new int[]{255, 255, 255})[channel] = Math.clamp(value, 0, 255);
        }

        public int hudColor(HudLine line) {
            return hudColor(line, 0) << 16 | hudColor(line, 1) << 8 | hudColor(line, 2);
        }
        public boolean ignoreReducedDebugInfo = false;
        public boolean useAdaptiveSync = false;
        public int menuFpsLimit;
        public int inactiveFpsLimit;
        public int minimizedFpsLimit;
        public OverlayCorner overlayCorner = OverlayCorner.TOP_LEFT;
        public TextContrast textContrast = TextContrast.SHADOW;
        public TabGroupCollapse tabGroupCollapse = TabGroupCollapse.MANUAL;
        // Mod ids of the tab groups the player collapsed in the new GUI; changed by clicks, not by Apply.
        public final Set<String> collapsedTabGroups = new LinkedHashSet<>();
        public boolean steadyDebugHud = STEADY_DEBUG_HUD_DEFAULT;
        public int steadyDebugHudRefreshInterval = STEADY_DEBUG_HUD_REFRESH_DEFAULT;
        public boolean toasts = true;
        public boolean toastAdvancement = true;
        public boolean toastRecipe = true;
        public boolean toastTutorial = true;
        public boolean toastSystem = true;
        public boolean modNameTooltip = false;

    }

    /**
     * The zoom key: how far it zooms, how it eases in and out, and how the camera behaves while zoomed.
     */
    public static class ZoomSettings {

        public static final int LEVEL_MIN = 2;
        public static final int LEVEL_DEFAULT = 4;
        public static final int LEVEL_MAX = 10;
        public static final int TIME_MAX = 2000;
        public static final int TIME_STEP = 50;
        public static final int ZOOM_IN_TIME_DEFAULT = 500;
        public static final int ZOOM_OUT_TIME_DEFAULT = 300;
        public static final ZoomCurve CURVE_DEFAULT = ZoomCurve.EASE_OUT_EXPO;

        public boolean zoom = true;
        public ZoomKeyMode keyMode = ZoomKeyMode.HOLD;
        public int level = LEVEL_DEFAULT;
        public boolean scrollZoom = true;
        public int zoomInTime = ZOOM_IN_TIME_DEFAULT;
        public ZoomCurve zoomInCurve = CURVE_DEFAULT;
        public int zoomOutTime = ZOOM_OUT_TIME_DEFAULT;
        public ZoomCurve zoomOutCurve = CURVE_DEFAULT;
        public int relativeSensitivity = 100;
        public boolean relativeViewBobbing = true;
        public boolean cinematicCamera = false;
        public boolean zoomHand = false;
        public boolean hideHud = false;

    }

    public enum HudLine {

        FPS("sodium-extra.option.show_fps"), COORDINATES("sodium-extra.option.show_coordinates"), MEMORY(
            "celeritasextra.option.show_memory"), LOCAL_TIME("celeritasextra.option.show_local_time"), WORLD_DAY(
                "celeritasextra.option.show_world_day"), SESSION_TIME(
                    "celeritasextra.option.show_session_time"), ENTITY_COUNT(
                        "celeritasextra.option.show_entity_count"), RENDERED_ENTITIES(
                            "celeritasextra.option.show_rendered_entities"), BIOME("celeritasextra.option.show_biome");

        public static final String[] CHANNELS = {"red", "green", "blue"};
        public static final String[] CHANNEL_LABELS = {"celeritasextra.option.hud_color.red",
            "celeritasextra.option.hud_color.green", "celeritasextra.option.hud_color.blue"};
        private final String label;
        HudLine(String label) {
            this.label = label;
        }
        public String labelKey() {
            return label;
        }
        public String colorLabelKey() {
            return switch (this) {
                case FPS -> "celeritasextra.group.fps";
                case COORDINATES -> "celeritasextra.group.coordinates";
                case MEMORY -> "celeritasextra.group.memory";
                case LOCAL_TIME -> "celeritasextra.hud_line.local_time";
                case WORLD_DAY -> "celeritasextra.hud_line.world_day";
                case SESSION_TIME -> "celeritasextra.hud_line.session_time";
                case ENTITY_COUNT -> "celeritasextra.hud_line.entity_count";
                case RENDERED_ENTITIES -> "celeritasextra.hud_line.rendered_entities";
                case BIOME -> "celeritasextra.hud_line.biome";
            };
        }
        public String category() {
            return "hud_color_" + name().toLowerCase(java.util.Locale.ROOT);
        }

    }

    /**
     * Declarative binding between a boolean config entry and its in-memory field.
     * <p>
     * Couples a category, key, default, and comment with a setter and getter so an entire table of
     * boolean options can be loaded from and saved to the {@link Configuration} uniformly.
     */
    private record BooleanProperty(String category, String key, boolean defaultValue, String comment,
        Consumer<Boolean> setter, Supplier<Boolean> getter) {

        /**
         * Reads the entry from {@code config} (creating it with its default if absent) into the bound field.
         */
        void load(Configuration config) {
            setter.accept(config.getBoolean(key, category, defaultValue, comment));
        }

        /**
         * Writes the bound field's current value into {@code config}.
         */
        void save(Configuration config) {
            config.get(category, key, defaultValue).set(getter.get());
        }

    }

    /**
     * Declarative binding between a bounded integer config entry and its in-memory field.
     * <p>
     * Like {@link BooleanProperty} but carries an inclusive {@code min}/{@code max} range that
     * {@link Configuration} clamps values to on load.
     */
    private record IntProperty(String category, String key, int defaultValue, int min, int max, String comment,
        Consumer<Integer> setter, Supplier<Integer> getter) {

        /**
         * Reads and clamps the entry from {@code config} (creating it with its default if absent) into the bound field.
         */
        void load(Configuration config) {
            setter.accept(config.getInt(key, category, defaultValue, min, max, comment));
        }

        /**
         * Writes the bound field's current value into {@code config}.
         */
        void save(Configuration config) {
            config.get(category, key, defaultValue, comment, min, max).set(getter.get());
        }

    }

}
