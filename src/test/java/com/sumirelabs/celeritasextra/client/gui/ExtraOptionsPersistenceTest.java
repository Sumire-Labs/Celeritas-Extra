/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.client.particle.ParticleClassRegistry;
import com.sumirelabs.celeritasextra.client.zoom.ZoomCurve;

import net.minecraftforge.fml.relauncher.FMLInjectionData;

import static org.junit.jupiter.api.Assertions.*;

class ExtraOptionsPersistenceTest {

    @Test
    void guiAndSearchPreferencesDefaultOnAndPersistIndependently() {
        var file = directory.resolve("gui.cfg").toFile();
        var options = CeleritasExtraGameOptions.load(file);
        assertTrue(options.extraSettings.useNewGui);
        assertTrue(options.extraSettings.replaceSearchWithRso);
        for (boolean gui : new boolean[]{false, true}) {
            for (boolean search : new boolean[]{false, true}) {
                options.extraSettings.useNewGui = gui;
                options.extraSettings.replaceSearchWithRso = search;
                options.writeChanges();
                options = CeleritasExtraGameOptions.load(file);
                assertEquals(gui, options.extraSettings.useNewGui);
                assertEquals(search, options.extraSettings.replaceSearchWithRso);
            }
        }
    }

    @Test
    void tabGroupsDefaultToManualAndCollapsedGroupsSaveOnTheirOwn() {
        var file = directory.resolve("tab-groups.cfg").toFile();
        var options = CeleritasExtraGameOptions.load(file);
        assertEquals(CeleritasExtraGameOptions.TabGroupCollapse.MANUAL, options.extraSettings.tabGroupCollapse);
        assertTrue(options.extraSettings.collapsedTabGroups.isEmpty());

        options.extraSettings.collapsedTabGroups.add("celeritas");
        options.extraSettings.collapsedTabGroups.add("celeritasextra");
        options.extraSettings.useNewGui = false;
        options.saveCollapsedTabGroups();
        var reloaded = CeleritasExtraGameOptions.load(file);
        assertEquals(Set.of("celeritas", "celeritasextra"), reloaded.extraSettings.collapsedTabGroups);
        assertTrue(reloaded.extraSettings.useNewGui, "only the collapsed groups are written");

        reloaded.extraSettings.tabGroupCollapse = CeleritasExtraGameOptions.TabGroupCollapse.SELECTED_GROUP;
        reloaded.writeChanges();
        var applied = CeleritasExtraGameOptions.load(file);
        assertEquals(CeleritasExtraGameOptions.TabGroupCollapse.SELECTED_GROUP, applied.extraSettings.tabGroupCollapse);
        assertEquals(Set.of("celeritas", "celeritasextra"), applied.extraSettings.collapsedTabGroups);
    }

    @Test
    void itemCacheAndFrameLodDefaultsChangeWithoutOverwritingSavedChoices() {
        var file = directory.resolve("item-defaults.cfg").toFile();
        var options = CeleritasExtraGameOptions.load(file);
        assertTrue(options.renderSettings.itemVertexCache);
        assertEquals(3, options.renderSettings.itemFrameLodDistance);
        options.renderSettings.itemVertexCache = false;
        options.renderSettings.itemFrameLodDistance = 0;
        options.writeChanges();
        var reloaded = CeleritasExtraGameOptions.load(file);
        assertFalse(reloaded.renderSettings.itemVertexCache);
        assertEquals(0, reloaded.renderSettings.itemFrameLodDistance);
    }

    @Test
    void perOptionButtonPreferencesDefaultOnAndPersistIndependently() {
        var file = directory.resolve("action-buttons.cfg").toFile();
        var options = CeleritasExtraGameOptions.load(file);
        assertTrue(options.extraSettings.showUndoButton);
        assertTrue(options.extraSettings.showResetButton);
        options.extraSettings.showUndoButton = false;
        options.writeChanges();
        options = CeleritasExtraGameOptions.load(file);
        assertFalse(options.extraSettings.showUndoButton);
        assertTrue(options.extraSettings.showResetButton);
        options.extraSettings.showUndoButton = true;
        options.extraSettings.showResetButton = false;
        options.writeChanges();
        options = CeleritasExtraGameOptions.load(file);
        assertTrue(options.extraSettings.showUndoButton);
        assertFalse(options.extraSettings.showResetButton);
    }

    @Test
    void rsoSearchDefaultsOnAndCanBePersistentlyDisabled() {
        var file = directory.resolve("search.cfg").toFile();
        var options = CeleritasExtraGameOptions.load(file);
        assertTrue(options.extraSettings.replaceSearchWithRso);
        options.extraSettings.replaceSearchWithRso = false;
        options.writeChanges();
        assertFalse(CeleritasExtraGameOptions.load(file).extraSettings.replaceSearchWithRso);
    }

    @Test
    void informationFlagsAndPerLineColorsSurviveReload() {
        var file = directory.resolve("hud.cfg").toFile();
        var options = CeleritasExtraGameOptions.load(file);
        var extra = options.extraSettings;
        extra.showLocalTime = extra.use12HourClock = extra.showWorldDay = extra.showSessionTime = true;
        extra.showEntityCount = extra.showRenderedEntities = extra.showBiome = true;
        extra.showMemoryExtended = false;
        extra.setHudColor(CeleritasExtraGameOptions.HudLine.BIOME, 0, 17);
        extra.setHudColor(CeleritasExtraGameOptions.HudLine.BIOME, 1, -10);
        extra.setHudColor(CeleritasExtraGameOptions.HudLine.BIOME, 2, 300);
        options.detailSettings.rainSnowCulling = false;
        options.writeChanges();
        var reloaded = CeleritasExtraGameOptions.load(file);
        assertTrue(reloaded.extraSettings.showLocalTime && reloaded.extraSettings.use12HourClock
            && reloaded.extraSettings.showWorldDay && reloaded.extraSettings.showSessionTime
            && reloaded.extraSettings.showEntityCount && reloaded.extraSettings.showRenderedEntities
            && reloaded.extraSettings.showBiome);
        assertFalse(reloaded.extraSettings.showMemoryExtended);
        assertFalse(reloaded.detailSettings.rainSnowCulling);
        assertEquals(0x1100FF, reloaded.extraSettings.hudColor(CeleritasExtraGameOptions.HudLine.BIOME));
        assertEquals(0xFFFFFF, reloaded.extraSettings.hudColor(CeleritasExtraGameOptions.HudLine.FPS));
        assertEquals("255", reloaded.forgeConfiguration().getCategory("hud_color_biome").get("blue").getMaxValue());
    }

    @Test
    void savingRetainsSliderBoundsAndThreeFaceSettings() {
        var file = directory.resolve("slider-ranges.cfg").toFile();
        var options = CeleritasExtraGameOptions.load(file);
        options.renderSettings.itemFrameThreeFaceCulling = true;
        options.renderSettings.itemFrameThreeFaceDistance = 12;
        options.renderSettings.dimensionFog(-1);
        options.writeChanges();
        var config = options.forgeConfiguration();
        var scale = config.getCategory("render").get("cloudScale");
        assertEquals("1", scale.getMinValue());
        assertEquals("16", scale.getMaxValue());
        assertEquals(4, scale.getInt());
        assertEquals("-16", config.getCategory("render").get("cloudHeight").getMinValue());
        assertEquals("200", config.getCategory("dimension_fog_-1").get("start").getMaxValue());
        var reloaded = CeleritasExtraGameOptions.load(file);
        assertTrue(reloaded.renderSettings.itemFrameThreeFaceCulling);
        assertEquals(12, reloaded.renderSettings.itemFrameThreeFaceDistance);
    }

    @Test
    void earlyOptionsUseLaunchDirectoryAndLaterCanonicalDirectoryIsHonored() throws Exception {
        var configField = CeleritasExtraClientMod.class.getDeclaredField("CONFIG");
        var directoryField = CeleritasExtraClientMod.class.getDeclaredField("configDirectory");
        configField.setAccessible(true);
        directoryField.setAccessible(true);
        Object previousConfig = configField.get(null);
        Object previousDirectory = directoryField.get(null);
        try {
            configField.set(null, null);
            directoryField.set(null, null);
            var earlyDirectory = Files.createDirectories(directory.resolve("config"));
            Files.writeString(earlyDirectory.resolve("celeritas-extra.cfg"), "extra {\n I:inactiveFpsLimit=37\n}\n");
            var early = CeleritasExtraClientMod.options();
            assertEquals(37, early.extraSettings.inactiveFpsLimit);
            assertEquals(earlyDirectory.toFile(), directoryField.get(null));
            CeleritasExtraClientMod.setConfigDirectory(earlyDirectory.toFile());
            assertSame(early, CeleritasExtraClientMod.options(),
                "Same-directory preInit must retain the existing config");
            var canonical = Files.createDirectories(directory.resolve("canonical-config"));
            Files.writeString(canonical.resolve("celeritas-extra.cfg"), "extra {\n I:inactiveFpsLimit=91\n}\n");
            CeleritasExtraClientMod.setConfigDirectory(canonical.toFile());
            assertEquals(91, CeleritasExtraClientMod.options().extraSettings.inactiveFpsLimit);
        } finally {
            configField.set(null, previousConfig);
            directoryField.set(null, previousDirectory);
        }
    }

    @TempDir Path directory;
    private Field minecraftHome;
    private Object previousHome;

    @BeforeEach
    void initializeForgeConfigContext() throws Exception {
        // Forge's real config parser expects the launcher to have supplied a game directory.
        minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        previousHome = minecraftHome.get(null);
        minecraftHome.set(null, directory.toFile());
    }

    @AfterEach
    void restoreForgeConfigContext() throws Exception {
        minecraftHome.set(null, previousHome);
        ParticleClassRegistry.getInstance().loadDisabledClasses(new String[0]);
        ParticleClassRegistry.getInstance().loadSpawnPercentages(new String[0]);
        ParticleClassRegistry.getInstance().markClean();
    }

    @Test
    void obsoleteSunMoonIsIgnoredAndIndependentChoicesPersist() throws Exception {
        Path file = directory.resolve("extra.cfg");
        Files.writeString(file, "detail {\n B:sunMoon=false\n}\n");
        var options = CeleritasExtraGameOptions.load(file.toFile());
        assertTrue(options.detailSettings.sun);
        assertTrue(options.detailSettings.moon);
        assertFalse(options.forgeConfiguration().hasKey("detail", "sunMoon"));
        options.detailSettings.moon = false;
        options.writeChanges();
        var reloaded = CeleritasExtraGameOptions.load(file.toFile());
        assertTrue(reloaded.detailSettings.sun);
        assertFalse(reloaded.detailSettings.moon);
    }

    @Test
    void dimensionFogFallsBackToGlobalAndOverridesPersist() {
        var settings = new CeleritasExtraGameOptions.RenderSettings();
        settings.fogDistance = 12;
        settings.fogStart = 80;
        var nether = settings.dimensionFog(-1);
        nether.distance = 4;
        nether.start = 40;
        assertEquals(12, settings.resolveFog(-1).distance());
        nether.override = true;
        assertEquals(4, settings.resolveFog(-1).distance());
        assertEquals(40, settings.resolveFog(-1).start());
        assertEquals(12, settings.resolveFog(0).distance());
        nether.fog = false;
        assertFalse(settings.resolveFog(-1).enabled());
        nether.override = false;
        settings.fogDistance = 20;
        assertEquals(20, settings.resolveFog(-1).distance());
    }

    @Test
    void newSettingsAndRatesSurviveSaveReload() {
        Path file = directory.resolve("extra.cfg");
        var options = CeleritasExtraGameOptions.load(file.toFile());
        options.renderSettings.entityRenderDistance = 48;
        options.renderSettings.tileEntityRenderDistance = 32;
        options.renderSettings.entityDistanceExemptions = new String[]{"mod.visual.*"};
        options.extraSettings.inactiveFpsLimit = 30;
        assertEquals(0, options.extraSettings.menuFpsLimit);
        options.extraSettings.menuFpsLimit = 60;
        options.extraSettings.minimizedFpsLimit = 5;
        var fog = options.renderSettings.dimensionFog(72);
        fog.override = true;
        fog.distance = 6;
        fog.start = 50;
        ParticleClassRegistry.getInstance().setSpawnPercentage("example.Smoke", 25);
        options.writeChanges();
        var reloaded = CeleritasExtraGameOptions.load(file.toFile());
        assertEquals(48, reloaded.renderSettings.entityRenderDistance);
        assertEquals(32, reloaded.renderSettings.tileEntityRenderDistance);
        assertArrayEquals(new String[]{"mod.visual.*"}, reloaded.renderSettings.entityDistanceExemptions);
        assertEquals(30, reloaded.extraSettings.inactiveFpsLimit);
        assertEquals(60, reloaded.extraSettings.menuFpsLimit);
        assertEquals(5, reloaded.extraSettings.minimizedFpsLimit);
        assertEquals(6, reloaded.renderSettings.resolveFog(72).distance());
        assertEquals(50, reloaded.renderSettings.resolveFog(72).start());
        assertEquals(25, ParticleClassRegistry.getInstance().getSpawnPercentage("example.Smoke"));
        ParticleClassRegistry.getInstance().loadSpawnPercentages(new String[0]);
    }

    @Test
    void zoomDefaultsToAHeldFourTimesZoomAndEverySettingSurvivesReload() {
        Path file = directory.resolve("zoom.cfg");
        var options = CeleritasExtraGameOptions.load(file.toFile());
        var zoom = options.zoomSettings;
        assertTrue(zoom.zoom);
        assertEquals(CeleritasExtraGameOptions.ZoomKeyMode.HOLD, zoom.keyMode);
        assertEquals(4, zoom.level);
        assertTrue(zoom.scrollZoom);
        assertEquals(ZoomCurve.EASE_OUT_EXPO, zoom.zoomInCurve);
        assertEquals(100, zoom.relativeSensitivity);
        assertFalse(zoom.cinematicCamera);
        assertFalse(zoom.zoomHand);
        assertFalse(zoom.hideHud);
        zoom.zoom = false;
        zoom.keyMode = CeleritasExtraGameOptions.ZoomKeyMode.TOGGLE;
        zoom.level = 7;
        zoom.scrollZoom = false;
        zoom.zoomInTime = 0;
        zoom.zoomInCurve = ZoomCurve.LINEAR;
        zoom.zoomOutTime = 1250;
        zoom.zoomOutCurve = ZoomCurve.EASE_IN_OUT_CUBIC;
        zoom.relativeSensitivity = 40;
        zoom.relativeViewBobbing = false;
        zoom.cinematicCamera = true;
        zoom.zoomHand = true;
        zoom.hideHud = true;
        options.writeChanges();
        var reloaded = CeleritasExtraGameOptions.load(file.toFile()).zoomSettings;
        assertFalse(reloaded.zoom);
        assertEquals(CeleritasExtraGameOptions.ZoomKeyMode.TOGGLE, reloaded.keyMode);
        assertEquals(7, reloaded.level);
        assertFalse(reloaded.scrollZoom);
        assertEquals(0, reloaded.zoomInTime);
        assertEquals(ZoomCurve.LINEAR, reloaded.zoomInCurve);
        assertEquals(1250, reloaded.zoomOutTime);
        assertEquals(ZoomCurve.EASE_IN_OUT_CUBIC, reloaded.zoomOutCurve);
        assertEquals(40, reloaded.relativeSensitivity);
        assertFalse(reloaded.relativeViewBobbing);
        assertTrue(reloaded.cinematicCamera);
        assertTrue(reloaded.zoomHand);
        assertTrue(reloaded.hideHud);
    }

}
