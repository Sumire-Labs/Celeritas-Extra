/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Predicate;

import org.embeddedt.embeddium.impl.render.chunk.RenderSection;
import org.embeddedt.embeddium.impl.render.chunk.RenderSectionManager;
import org.embeddedt.embeddium.impl.render.chunk.data.MinecraftBuiltRenderSectionData;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.taumc.celeritas.CeleritasVintage;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.StandardOptions;
import org.taumc.celeritas.impl.gui.CeleritasVideoOptionsScreen;
import org.taumc.celeritas.impl.gui.SodiumGameOptionPages;
import org.taumc.celeritas.impl.render.terrain.CeleritasWorldRenderer;

import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.client.chest.ModdedChests;
import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions;
import com.sumirelabs.celeritasextra.client.gui.OptionDefaults;
import com.sumirelabs.celeritasextra.client.zoom.Zoom;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.FrameType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.toasts.AdvancementToast;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;
import net.minecraft.client.gui.toasts.RecipeToast;
import net.minecraft.client.gui.toasts.SystemToast;
import net.minecraft.client.gui.toasts.TutorialToast;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Drives the smoke test: menu checks, world setup, per-scene option sweeps, and targeted checks. */
public final class SmokeRunner {

    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<Integer> glErrors = new ArrayList<>();
    private final Map<OptionDriver.Entry, Object> originals = new LinkedHashMap<>();
    private final Map<String, Object> settingsBackup = new LinkedHashMap<>();
    private List<OptionDriver.Entry> entries = new ArrayList<>();
    private File outDir;
    private File pairDir;
    private Report report;
    private Script script;
    private Shots.Sheets sheets;
    private boolean started;
    private int frames;
    private int testIndex;
    private String scene = "menu";
    private Field cloudTicks;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!started) {
            if (mc.currentScreen instanceof GuiMainMenu) {
                started = true;
                try {
                    begin();
                } catch (IOException exception) {
                    SmokeTestMod.LOGGER.error("Could not start the smoke test", exception);
                }
            }
            return;
        }
        freezeClouds();
        script.tick();
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !started) {
            return;
        }
        // Below 20 FPS the loop keeps running and only skips drawing, so count drawn frames only.
        if (com.sumirelabs.celeritasextra.client.BackgroundFrameLimiter.shouldRender()) {
            frames++;
        }
        for (int i = 0; i < 16; i++) {
            int error = GL11.glGetError();
            if (error == GL11.GL_NO_ERROR) {
                break;
            }
            if (glErrors.size() < 64) {
                glErrors.add(error);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Plan
    // ---------------------------------------------------------------------------------------------

    private void begin() throws IOException {
        outDir = new File(mc.gameDir, "celx-smoke");
        deleteRecursively(outDir);
        pairDir = new File(outDir, "pairs");
        pairDir.mkdirs();
        report = new Report(new File(outDir, "results.tsv"));
        script = new Script(report);
        sheets = new Shots.Sheets(outDir);
        report.info("environment", "java=" + System.getProperty("java.version") + " gl="
            + GL11.glGetString(GL11.GL_VERSION) + " renderer=" + GL11.glGetString(GL11.GL_RENDERER) + " window="
            + mc.displayWidth + "x" + mc.displayHeight);

        script.run(this::collectOptions);
        script.run(this::prepareSettings);
        menuFpsChecks();
        script.run(this::launchWorld);
        script.waitUntil("world join", () -> mc.world != null && mc.player != null && mc.currentScreen == null, 2400);
        script.waitTicks(40);
        script.server("game rules", Scenes::rules);
        script.server("scene", Scenes::buildOverworld);
        script.server("camera", Scenes::overworldCamera);
        script.server("daytime", server -> {
            Scenes.time(server, 2000);
            Scenes.rain(server, false);
        });
        script.run(Scenes::addFakePlayer);
        script.waitTicks(160);
        setScene("setup");
        script.run(this::environmentChecks);
        if ("zoom".equals(System.getProperty("celeritasextra.smoke.only"))) {
            setScene("zoom");
            zoomCheck();
            zoomSweep();
            setScene("finish");
            script.run(this::finish);
            return;
        }
        if ("void".equals(System.getProperty("celeritasextra.smoke.only"))) {
            setScene("void");
            script.server("void camera", server -> Scenes.camera(server, 0.5, -3.0, 0.5, Scenes.CAMERA_YAW, 0.0F));
            script.waitTicks(40);
            voidFogCheck();
            setScene("finish");
            script.run(this::finish);
            return;
        }
        if ("video".equals(System.getProperty("celeritasextra.smoke.only"))) {
            setScene("video-screen");
            videoScreenCheck();
            setScene("finish");
            script.run(this::finish);
            return;
        }
        if ("guiscale".equals(System.getProperty("celeritasextra.smoke.only"))) {
            setScene("gui-scale");
            guiScaleCheck();
            setScene("finish");
            script.run(this::finish);
            return;
        }
        if ("chest".equals(System.getProperty("celeritasextra.smoke.only"))) {
            setScene("chests");
            chestMeshingCheck();
            moddedChestCheck();
            realChestCheck();
            setScene("finish");
            script.run(this::finish);
            return;
        }

        setScene("day");
        sweep(entry -> isSweepable(entry) && !entry.page.equals("hud") && !entry.id.contains("dimension/"));
        dimensionFogSweep(0);
        tooltipCheck();
        toastChecks();
        shaderCheck();
        particleChecks();
        animationChecks();
        pistonCheck();
        debugHudChecks();
        vsyncChecks();
        videoScreenCheck();
        guiScaleCheck();

        setScene("zoom");
        zoomCheck();
        zoomSweep();

        setScene("chests");
        chestMeshingCheck();
        moddedChestCheck();
        realChestCheck();
        script.waitTicks(40);

        setScene("day-forge-clouds");
        script.run(() -> CeleritasVintage.options().performance.useFasterClouds = false);
        script.waitTicks(10);
        sweep(SmokeRunner::isCloudOption);
        script.run(() -> CeleritasVintage.options().performance.useFasterClouds = true);
        script.waitTicks(10);

        setScene("day-modern-clouds");
        withPresets(entry -> entry.id.endsWith("modern_clouds"), true,
            () -> sweep(entry -> isCloudOption(entry) && !entry.id.endsWith("modern_clouds")));

        setScene("hud");
        withPresets(entry -> entry.page.equals("hud") && entry.option.getControl() instanceof TickBoxControl, true,
            () -> sweep(entry -> entry.page.equals("hud")));

        setScene("reduced-debug");
        script.server("reduced debug on", server -> Scenes.reducedDebugInfo(server, true));
        withPresets(entry -> entry.id.endsWith("show_coordinates"), true,
            () -> sweep(entry -> entry.id.contains("ignore_reduced_debug_info")));
        script.server("reduced debug off", server -> Scenes.reducedDebugInfo(server, false));

        setScene("night");
        script.server("night", server -> Scenes.time(server, 14500));
        script.waitTicks(20);
        sweep(entry -> matches(entry, "stars", "moon", "option.sky", "option.sun"));
        lightUpdateCheck();

        setScene("rain");
        script.server("rain", server -> Scenes.rain(server, true));
        script.server("daytime", server -> Scenes.time(server, 2000));
        script.waitTicks(150);
        sweep(entry -> matches(entry, "weather", "rain_snow"));
        rainSplashCheck();
        script.server("clear", server -> Scenes.rain(server, false));
        script.waitTicks(150);

        setScene("void");
        script.server("void camera", server -> Scenes.camera(server, 0.5, -3.0, 0.5, Scenes.CAMERA_YAW, 0.0F));
        script.waitTicks(40);
        sweep(entry -> entry.id.contains("void"));
        voidFogCheck();
        script.server("camera", Scenes::overworldCamera);
        script.waitTicks(40);

        setScene("nether");
        script.server("nether", server -> Scenes.travel(server, -1, 0.5, 64.0, 0.5));
        script.waitUntil("nether", () -> mc.world != null && mc.world.provider.getDimension() == -1
            && mc.currentScreen == null, 1200);
        script.waitTicks(120);
        sweep(entry -> entry.id.contains("fog") && !entry.id.contains("dimension/"));
        dimensionFogSweep(-1);

        setScene("end");
        script.server("end", server -> Scenes.travel(server, 1, 0.5, 80.0, 0.5));
        script.waitUntil("end", () -> mc.world != null && mc.world.provider.getDimension() == 1
            && mc.currentScreen == null, 1200);
        script.waitTicks(120);
        sweep(entry -> entry.id.contains("fog") && !entry.id.contains("dimension/"));
        dimensionFogSweep(1);

        setScene("finish");
        script.server("overworld", server -> Scenes.travel(server, 0, Scenes.CAMERA_X, Scenes.CAMERA_Y,
            Scenes.CAMERA_Z));
        script.waitUntil("overworld", () -> mc.world != null && mc.world.provider.getDimension() == 0
            && mc.currentScreen == null, 1200);
        script.waitTicks(20);
        script.run(this::finish);
    }

    private static boolean isSweepable(OptionDriver.Entry entry) {
        // Animations and particles get numeric checks; frame limits would slow the run down and get their own check.
        // The zoom options only show while zoomed, so they are swept with the zoom key held.
        return !entry.page.equals("animation") && !entry.page.equals("particle") && !entry.id.contains("fps_limit")
            && !entry.page.equals("zoom");
    }

    private static boolean isCloudOption(OptionDriver.Entry entry) {
        return !entry.page.equals("particle") && entry.id.toLowerCase(Locale.ROOT).contains("cloud");
    }

    /** Turns on the fog override of one dimension and tests its settings. */
    private void dimensionFogSweep(int dimension) {
        String prefix = "dimension/" + dimension + "/";
        withPresets(entry -> entry.id.endsWith(prefix + "fog_override"), true,
            () -> sweep(entry -> entry.id.contains(prefix) && !entry.id.endsWith("fog_override")));
    }

    private static boolean matches(OptionDriver.Entry entry, String... parts) {
        for (String part : parts) {
            if (entry.id.contains(part)) {
                return true;
            }
        }
        return false;
    }

    private void setScene(String name) {
        script.run(() -> {
            scene = name;
            SmokeTestMod.LOGGER.info("=== scene {} ===", name);
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Setup and teardown
    // ---------------------------------------------------------------------------------------------

    private void collectOptions() {
        entries = OptionDriver.collect();
        StringJoiner pages = new StringJoiner(", ");
        for (OptionDriver.Entry entry : entries) {
            originals.put(entry, entry.option.getValue());
            report.info("option", entry + " control=" + OptionDriver.describeControl(entry.option) + " value="
                + entry.option.getValue() + " flags=" + entry.option.getFlags() + " available="
                + entry.option.isAvailable());
            pages.add(entry.page);
        }
        // Start every option from its default so the run does not depend on the developer's settings.
        int reset = 0;
        for (OptionDriver.Entry entry : entries) {
            Object before = entry.option.getValue();
            OptionDefaults.reset(entry.option);
            Object target = entry.option.getValue();
            setPending(entry, before);
            if (!java.util.Objects.equals(before, target)) {
                OptionDriver.apply(entry.option, target);
                reset++;
            }
        }
        report.info("options", entries.size() + " options, " + reset + " reset to defaults");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setPending(OptionDriver.Entry entry, Object value) {
        ((org.taumc.celeritas.api.options.structure.Option) entry.option).setValue(value);
    }

    private void prepareSettings() {
        settingsBackup.put("viewBobbing", mc.gameSettings.viewBobbing);
        settingsBackup.put("fovSetting", mc.gameSettings.fovSetting);
        settingsBackup.put("renderDistanceChunks", mc.gameSettings.renderDistanceChunks);
        settingsBackup.put("pauseOnLostFocus", mc.gameSettings.pauseOnLostFocus);
        settingsBackup.put("particleSetting", mc.gameSettings.particleSetting);
        settingsBackup.put("clouds", mc.gameSettings.clouds);
        settingsBackup.put("fancyGraphics", mc.gameSettings.fancyGraphics);
        settingsBackup.put("limitFramerate", mc.gameSettings.limitFramerate);
        settingsBackup.put("enableVsync", mc.gameSettings.enableVsync);
        settingsBackup.put("tutorialStep", mc.gameSettings.tutorialStep);
        mc.gameSettings.viewBobbing = false;
        mc.gameSettings.fovSetting = 70.0F;
        mc.gameSettings.renderDistanceChunks = 8;
        mc.gameSettings.pauseOnLostFocus = false;
        mc.gameSettings.particleSetting = 0;
        mc.gameSettings.clouds = 2;
        mc.gameSettings.fancyGraphics = true;
        mc.gameSettings.tutorialStep = TutorialSteps.NONE;
        mc.gameSettings.showDebugInfo = false;
        mc.gameSettings.hideGUI = false;
    }

    private void restoreSettings() {
        mc.gameSettings.viewBobbing = (Boolean) settingsBackup.get("viewBobbing");
        mc.gameSettings.fovSetting = (Float) settingsBackup.get("fovSetting");
        mc.gameSettings.renderDistanceChunks = (Integer) settingsBackup.get("renderDistanceChunks");
        mc.gameSettings.pauseOnLostFocus = (Boolean) settingsBackup.get("pauseOnLostFocus");
        mc.gameSettings.particleSetting = (Integer) settingsBackup.get("particleSetting");
        mc.gameSettings.clouds = (Integer) settingsBackup.get("clouds");
        mc.gameSettings.fancyGraphics = (Boolean) settingsBackup.get("fancyGraphics");
        mc.gameSettings.limitFramerate = (Integer) settingsBackup.get("limitFramerate");
        setVsync((Boolean) settingsBackup.get("enableVsync"));
        mc.gameSettings.tutorialStep = (TutorialSteps) settingsBackup.get("tutorialStep");
        mc.gameSettings.saveOptions();
    }

    private void launchWorld() {
        deleteRecursively(new File(mc.gameDir, "saves/celx-smoke"));
        WorldSettings settings = new WorldSettings(20261217L, GameType.CREATIVE, false, false, WorldType.FLAT);
        settings.setGeneratorOptions("3;minecraft:bedrock,2*minecraft:dirt,minecraft:grass;1;");
        settings.enableCommands();
        mc.launchIntegratedServer("celx-smoke", "celx-smoke", settings);
    }

    private void environmentChecks() {
        boolean frame = mc.objectMouseOver != null && mc.objectMouseOver.entityHit instanceof EntityItemFrame;
        report.check(scene, "crosshair on item frame", frame ? "OK" : "WARN", String.valueOf(mc.objectMouseOver));
        report.info("display active", String.valueOf(Display.isActive()));
        report.info("celeritas faster clouds", String.valueOf(CeleritasVintage.options().performance.useFasterClouds));
        report.info("static item vbo client arrays", String.valueOf(invokeStatic(
            "com.sumirelabs.celeritasextra.client.StaticItemVbo", "supportsClientArrays")));
        report.info("borderless support", String.valueOf(invokeStatic(
            "com.sumirelabs.celeritasextra.compat.window.WindowCompat", "supportsBorderless")));
        report.info("adaptive vsync support", String.valueOf(invokeStatic(
            "com.sumirelabs.celeritasextra.compat.window.WindowCompat", "supportsAdaptiveVsync")));
    }

    private void finish() {
        for (Map.Entry<OptionDriver.Entry, Object> original : originals.entrySet()) {
            try {
                OptionDriver.apply(original.getKey().option, original.getValue());
            } catch (RuntimeException exception) {
                report.problem("Could not restore " + original.getKey() + ": " + exception);
            }
        }
        restoreSettings();
        sheets.flush();
        report.info("summary", testIndex + " option tests, " + report.problems() + " problems");
        report.close();
        SmokeTestMod.LOGGER.info("Smoke test finished: {} option tests, {} problems. Results in {}", testIndex,
            report.problems(), outDir);
        mc.shutdown();
    }

    // ---------------------------------------------------------------------------------------------
    // Option sweep
    // ---------------------------------------------------------------------------------------------

    /** Tests every value of every matching option against a screenshot taken just before. */
    private void sweep(Predicate<OptionDriver.Entry> filter) {
        script.run(() -> {
            for (OptionDriver.Entry entry : entries) {
                if (!filter.test(entry)) {
                    continue;
                }
                List<Object> values;
                try {
                    values = OptionDriver.candidates(entry.option);
                } catch (RuntimeException exception) {
                    report.problem(entry + ": " + exception);
                    continue;
                }
                if (values.isEmpty()) {
                    report.problem(entry + ": no values to test for control " + entry.control());
                }
                for (Object value : values) {
                    optionTest(entry, value);
                }
            }
        });
    }

    private void optionTest(OptionDriver.Entry entry, Object value) {
        int index = ++testIndex;
        String testScene = scene;
        Object[] original = {null};
        BufferedImage[] shots = new BufferedImage[2];
        @SuppressWarnings("unchecked")
        Set<OptionFlag>[] flags = new Set[2];
        script.run(() -> {
            original[0] = entry.option.getValue();
            SmokeTestMod.LOGGER.info("[test {}] {} {}: {} -> {}", index, testScene, entry, original[0], value);
        });
        script.waitTicks(3);
        script.run(() -> shots[0] = Shots.capture());
        script.waitTicks(2);
        script.run(() -> {
            shots[1] = Shots.capture();
            glErrors.clear();
            flags[0] = OptionDriver.apply(entry.option, value);
        });
        script.waitTicks(() -> OptionDriver.settleTicks(flags[0]));
        script.run(() -> {
            BufferedImage after = Shots.capture();
            String errors = glErrorText();
            boolean available = entry.option.isAvailable();
            Shots.Diff effect = Shots.diff(shots[1], after);
            Shots.Diff noise = Shots.diff(shots[0], shots[1]);
            String name = String.format(Locale.ROOT, "%03d-%s-%s=%s.png", index, testScene, sanitize(entry.id),
                sanitize(String.valueOf(value)));
            BufferedImage pair = Shots.pair(shots[1], after, String.format(Locale.ROOT, "#%d %s %s: %s -> %s  (%.2f%%)",
                index, testScene, entry.id.replace("celeritasextra:", ""), original[0], value, effect.changed * 100));
            Shots.write(pair, new File(pairDir, name));
            sheets.add(pair);
            report.test(index, testScene, entry.id, original[0], value, String.valueOf(flags[0]), available, effect,
                noise, errors, "", name);
            flags[1] = OptionDriver.apply(entry.option, original[0]);
        });
        script.waitTicks(() -> OptionDriver.settleTicks(flags[1]));
    }

    /** Sets matching boolean options to a value for the duration of {@code body}, then restores them. */
    private void withPresets(Predicate<OptionDriver.Entry> filter, Object value, Runnable body) {
        Map<OptionDriver.Entry, Object> saved = new LinkedHashMap<>();
        script.run(() -> {
            for (OptionDriver.Entry entry : entries) {
                if (filter.test(entry)) {
                    saved.put(entry, entry.option.getValue());
                    OptionDriver.apply(entry.option, value);
                }
            }
            report.info("preset " + scene, saved.size() + " options set to " + value);
        });
        script.waitTicks(10);
        body.run();
        script.run(() -> saved.forEach((entry, original) -> OptionDriver.apply(entry.option, original)));
        script.waitTicks(10);
    }

    // ---------------------------------------------------------------------------------------------
    // Targeted checks
    // ---------------------------------------------------------------------------------------------

    private void menuFpsChecks() {
        script.run(() -> {
            OptionDriver.Entry menu = find("menu_fps_limit");
            if (menu == null) {
                report.problem("menu_fps_limit option not found");
                return;
            }
            setVsync(false);
            Object original = menu.option.getValue();
            int min = (Integer) OptionDriver.read(menu.option.getControl(), SliderControl.class, "min");
            int max = (Integer) OptionDriver.read(menu.option.getControl(), SliderControl.class, "max");
            List<Integer> values = new ArrayList<>();
            for (int value : new int[]{min, 15, 60, max}) {
                if (value >= min && value <= max && !values.contains(value)) {
                    values.add(value);
                }
            }
            for (int value : values) {
                script.run(() -> OptionDriver.apply(menu.option, value));
                script.waitTicks(10);
                measureFps(fps -> {
                    double expected = value == 0 ? 30 : value;
                    boolean ok = Math.abs(fps - expected) <= Math.max(4, expected * 0.2);
                    report.check("menu", "menu_fps_limit=" + value, ok ? "OK" : "CHECK", String.format(Locale.ROOT,
                        "%.1f fps (expected about %.0f; window active=%s)", fps, expected, Display.isActive()));
                });
            }
            script.run(() -> OptionDriver.apply(menu.option, original));
        });
    }

    private void vsyncChecks() {
        script.run(() -> {
            CeleritasExtraGameOptions options = CeleritasExtraClientMod.options();
            CeleritasExtraGameOptions.VerticalSyncOption original = CeleritasExtraGameOptions.VerticalSyncOption
                .getCurrent(options);
            int framerate = mc.gameSettings.limitFramerate;
            mc.gameSettings.limitFramerate = 260;
            for (CeleritasExtraGameOptions.VerticalSyncOption mode : CeleritasExtraGameOptions.VerticalSyncOption
                .values()) {
                script.run(() -> CeleritasExtraGameOptions.VerticalSyncOption.apply(options, mode));
                script.waitTicks(10);
                measureFps(fps -> report.check(scene, "vsync=" + mode, "INFO", String.format(Locale.ROOT,
                    "%.1f fps, now %s, Display vsync flag=%s, window active=%s", fps,
                    CeleritasExtraGameOptions.VerticalSyncOption.getCurrent(options), mc.gameSettings.enableVsync,
                    Display.isActive())));
            }
            script.run(() -> {
                CeleritasExtraGameOptions.VerticalSyncOption.apply(options, original);
                mc.gameSettings.limitFramerate = framerate;
            });
        });
    }

    private void measureFps(java.util.function.DoubleConsumer sink) {
        long[] start = {0};
        int[] startFrames = {0};
        int[] left = {60};
        script.add(() -> {
            if (start[0] == 0) {
                start[0] = System.nanoTime();
                startFrames[0] = frames;
                return false;
            }
            if (--left[0] > 0) {
                return false;
            }
            double seconds = (System.nanoTime() - start[0]) / 1.0e9;
            sink.accept((frames - startFrames[0]) / seconds);
            return true;
        });
    }

    private void tooltipCheck() {
        script.run(() -> {
            OptionDriver.Entry entry = find("mod_name_tooltip");
            if (entry == null) {
                report.problem("mod_name_tooltip option not found");
                return;
            }
            Object original = entry.option.getValue();
            StringBuilder detail = new StringBuilder();
            boolean ok = true;
            for (boolean value : new boolean[]{true, false}) {
                OptionDriver.apply(entry.option, value);
                List<String> lines = new ItemStack(Items.DIAMOND).getTooltip(mc.player,
                    ITooltipFlag.TooltipFlags.NORMAL);
                boolean shown = String.join("|", lines).contains("Minecraft");
                ok &= shown == value;
                detail.append(value).append("->").append(lines).append(' ');
            }
            OptionDriver.apply(entry.option, original);
            report.check(scene, "mod name tooltip", ok ? "OK" : "FAIL", detail.toString());
        });
    }

    /**
     * Changes the GUI Scale option on the video settings screen and checks that the scale stays with the screen open
     * and for the HUD. With -PscalingGuis it also checks what ScalingGUIs saved. The last line records what a change
     * to the vanilla setting alone does: ScalingGUIs undoes it, which is why the option needs the bridge.
     */
    private void guiScaleCheck() {
        boolean scalingGuis = Loader.isModLoaded("scalingguis");
        script.run(() -> report.info("gui scale", "ScalingGUIs loaded=" + scalingGuis));
        File saved = new File(mc.gameDir, "config/ScalingGUIs/ScalingGUIsCustomScales.json");
        int[] original = {0};
        script.run(() -> original[0] = guiScaleOption().getValue());
        for (int target : new int[]{1, 2, 1}) {
            script.run(() -> mc.displayGuiScreen(new CeleritasVideoOptionsScreen(null)));
            script.waitTicks(5);
            script.run(() -> OptionDriver.apply(guiScaleOption(), target));
            script.waitTicks(5);
            script.run(() -> reportGuiScale("video settings open", target));
            script.run(() -> mc.displayGuiScreen(null));
            script.waitTicks(10);
            script.run(() -> {
                reportGuiScale("HUD", target);
                if (!scalingGuis) {
                    return;
                }
                String json;
                try {
                    json = new String(Files.readAllBytes(saved.toPath()), StandardCharsets.UTF_8)
                        .replaceAll("\\s", "");
                } catch (IOException exception) {
                    json = exception.toString();
                }
                boolean ok = json.contains("\"guiScale\":" + target + ",\"hudScale\":" + target
                    + ",\"tooltipScale\":" + target + ",");
                report.check(scene, "saved scales, target " + target, ok ? "OK" : "FAIL",
                    json.substring(0, Math.min(60, json.length())));
            });
        }
        script.run(() -> mc.displayGuiScreen(new CeleritasVideoOptionsScreen(null)));
        script.waitTicks(5);
        script.run(() -> {
            mc.gameSettings.guiScale = 2;
            mc.resize(mc.displayWidth, mc.displayHeight);
        });
        script.waitTicks(5);
        script.run(() -> {
            report.check(scene, "vanilla setting alone, 1 to 2", "INFO", "now " + mc.gameSettings.guiScale);
            OptionDriver.apply(guiScaleOption(), original[0]);
            mc.displayGuiScreen(null);
        });
        // Closing the screen grabs the mouse again, which can turn the view a little.
        script.server("camera", Scenes::overworldCamera);
        script.waitTicks(10);
    }

    private void reportGuiScale(String where, int target) {
        int factor = new ScaledResolution(mc).getScaleFactor();
        report.check(scene, "GUI scale " + target + ", " + where,
            mc.gameSettings.guiScale == target && factor == target ? "OK" : "FAIL",
            "setting " + mc.gameSettings.guiScale + ", drawn at " + factor + ", option " + guiScaleOption().getValue()
                + ", screen " + (mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName()));
    }

    /** The option as the settings screen gets it, after every construction event. */
    @SuppressWarnings("unchecked")
    private static Option<Integer> guiScaleOption() {
        return (Option<Integer>) SodiumGameOptionPages.general().getGroups().stream()
            .flatMap(group -> group.getOptions().stream())
            .filter(option -> option.getId() != null && option.getId().matches(StandardOptions.Option.GUI_SCALE))
            .findFirst().orElseThrow(() -> new IllegalStateException("No GUI Scale option"));
    }

    /**
     * Opens the vanilla video screen that Nothirium players get, once as vanilla lays out its Done row and once
     * crowded by other mods' buttons, and checks that the Extra Settings button covers neither an option nor a button.
     */
    private void videoScreenCheck() {
        String[] rows = {"vanilla Done row", "Done row crowded by other mods"};
        BufferedImage[] shots = new BufferedImage[rows.length];
        script.run(SmokeVideoScreen::register);
        for (int i = 0; i < rows.length; i++) {
            int index = i;
            script.run(() -> {
                SmokeVideoScreen.crowd = index == 1;
                SmokeVideoScreen.open();
            });
            script.waitTicks(10);
            script.run(() -> {
                shots[index] = Shots.capture();
                String problems = SmokeVideoScreen.problems();
                report.check(scene, "Extra Settings button, " + rows[index], problems.isEmpty() ? "OK" : "FAIL",
                    SmokeVideoScreen.layout() + problems);
            });
        }
        script.run(() -> {
            SmokeVideoScreen.crowd = false;
            mc.displayGuiScreen(null);
            Shots.write(Shots.pair(shots[0], shots[1], "vanilla video screen: Done row | crowded Done row"),
                new File(pairDir, "check-video-screen.png"));
        });
        // Closing the screen grabs the mouse again, which can turn the view a little.
        script.server("camera", Scenes::overworldCamera);
        script.waitTicks(10);
    }

    private void toastChecks() {
        String[][] types = {{"system_toast", "system"}, {"tutorial_toast", "tutorial"}, {"recipe_toast", "recipe"},
            {"advancement_toast", "advancement"}};
        script.run(() -> {
            OptionDriver.Entry master = find("option.toasts");
            for (String[] type : types) {
                OptionDriver.Entry entry = find(type[0]);
                if (entry == null || master == null) {
                    report.problem("toast option not found: " + type[0]);
                    continue;
                }
                int on = toastCount(type[1]);
                OptionDriver.apply(entry.option, false);
                int typeOff = toastCount(type[1]);
                OptionDriver.apply(entry.option, true);
                OptionDriver.apply(master.option, false);
                int masterOff = toastCount(type[1]);
                OptionDriver.apply(master.option, true);
                boolean ok = on == 1 && typeOff == 0 && masterOff == 0;
                report.check(scene, type[1] + " toast", ok ? "OK" : "FAIL", "queued with all on=" + on + ", type off="
                    + typeOff + ", all toasts off=" + masterOff);
            }
            mc.getToastGui().clear();
        });
        // A visible system toast, for the screenshots.
        script.run(() -> mc.getToastGui().add(toast("system")));
        script.waitTicks(20);
        BufferedImage[] shown = {null};
        script.run(() -> {
            shown[0] = Shots.capture();
            mc.getToastGui().clear();
        });
        script.waitTicks(3);
        script.run(() -> {
            BufferedImage cleared = Shots.capture();
            Shots.Diff corner = Shots.diff(shown[0], cleared, 0.6, 0, 1, 0.25);
            Shots.write(Shots.pair(shown[0], cleared, "system toast shown | cleared"), new File(pairDir,
                "check-toast.png"));
            report.check(scene, "toast drawn", corner.changed > 0.05 ? "OK" : "CHECK", String.format(Locale.ROOT,
                "top-right change %.2f%%", corner.changed * 100));
        });
    }

    private int toastCount(String type) {
        GuiToast gui = mc.getToastGui();
        gui.clear();
        gui.add(toast(type));
        int count = 0;
        for (Field field : GuiToast.class.getDeclaredFields()) {
            try {
                field.setAccessible(true);
                Object value = field.get(gui);
                if (value instanceof Collection) {
                    count += ((Collection<?>) value).size();
                } else if (value instanceof Object[]) {
                    for (Object instance : (Object[]) value) {
                        count += instance == null ? 0 : 1;
                    }
                }
            } catch (ReflectiveOperationException exception) {
                report.problem("Cannot read GuiToast." + field.getName());
            }
        }
        gui.clear();
        return count;
    }

    private IToast toast(String type) {
        switch (type) {
            case "tutorial" :
                return new TutorialToast(TutorialToast.Icons.MOVEMENT_KEYS, new TextComponentString("Smoke"),
                    new TextComponentString("Tutorial"), false);
            case "recipe" :
                return new RecipeToast(new ItemStack(Blocks.CRAFTING_TABLE));
            case "advancement" : {
                // A local advancement: the server only sends the ones the player can already see.
                DisplayInfo display = new DisplayInfo(new ItemStack(Blocks.GRASS), new TextComponentString("Smoke"),
                    new TextComponentString("Advancement"), null, FrameType.TASK, true, false, false);
                return new AdvancementToast(new Advancement(new ResourceLocation(SmokeTestMod.MOD_ID, "toast"), null,
                    display, AdvancementRewards.EMPTY, java.util.Collections.emptyMap(), new String[0][]));
            }
            default :
                return new SystemToast(SystemToast.Type.NARRATOR_TOGGLE, new TextComponentString("Smoke"),
                    new TextComponentString("System toast"));
        }
    }

    private void shaderCheck() {
        script.run(() -> {
            OptionDriver.Entry entry = find("prevent_shaders");
            if (entry == null) {
                report.problem("prevent_shaders option not found");
                return;
            }
            Object original = entry.option.getValue();
            StringBuilder detail = new StringBuilder();
            boolean ok = true;
            for (boolean prevent : new boolean[]{false, true}) {
                OptionDriver.apply(entry.option, prevent);
                mc.entityRenderer.loadEntityShader(new EntityCreeper(mc.world));
                boolean active = mc.entityRenderer.isShaderActive();
                mc.entityRenderer.stopUseShader();
                ok &= active == !prevent;
                detail.append("prevent=").append(prevent).append(" shaderActive=").append(active).append(' ');
            }
            OptionDriver.apply(entry.option, original);
            report.check(scene, "prevent screen shaders", ok ? "OK" : "FAIL", detail.toString());
        });
    }

    private void particleChecks() {
        BlockPos ground = new BlockPos(2, 3, 0);
        Runnable flames = () -> {
            for (int i = 0; i < 40; i++) {
                mc.world.spawnParticle(EnumParticleTypes.FLAME, 3.0 + i % 5 * 0.2, 5.0, 0.5 + i / 5 * 0.1, 0, 0, 0);
            }
        };
        particleCheck("all particles (flame)", "gui.all", false, flames);
        particleCheck("block break", "block.generic.break", false,
            () -> mc.effectRenderer.addBlockDestroyEffects(ground, Blocks.STONE.getDefaultState()));
        particleCheck("block hit", "block.generic.hit", false, () -> {
            for (int i = 0; i < 20; i++) {
                mc.effectRenderer.addBlockHitEffects(ground, EnumFacing.UP);
            }
        });
        // Per-class spawn rates. The class list can grow once particles have been seen, so collect again.
        script.run(() -> {
            mc.effectRenderer.clearEffects(mc.world);
            flames.run();
        });
        script.waitTicks(2);
        script.run(() -> {
            List<OptionDriver.Entry> classes = new ArrayList<>();
            for (OptionDriver.Entry entry : OptionDriver.collect()) {
                if (entry.page.equals("particle") && entry.id.toLowerCase(Locale.ROOT).contains("flame")) {
                    classes.add(entry);
                }
            }
            report.info("flame particle class options", classes.toString());
            for (OptionDriver.Entry entry : classes) {
                Object off = entry.option.getControl() instanceof SliderControl
                    ? OptionDriver.read(entry.option.getControl(), SliderControl.class, "min")
                    : Boolean.FALSE;
                particleCheck(entry, "class " + entry.id, off, flames);
            }
        });
    }

    private void particleCheck(String label, String idPart, Object off, Runnable spawn) {
        script.run(() -> {
            OptionDriver.Entry entry = findOn("particle", idPart);
            if (entry == null) {
                report.problem("particle option not found: " + idPart);
                return;
            }
            particleCheck(entry, label, off, spawn);
        });
    }

    private void particleCheck(OptionDriver.Entry entry, String label, Object off, Runnable spawn) {
        int[] counts = new int[2];
        Object[] original = {null};
        script.run(() -> {
            original[0] = entry.option.getValue();
            mc.effectRenderer.clearEffects(mc.world);
            spawn.run();
        });
        script.waitTicks(1);
        script.run(() -> {
            counts[0] = particleCount();
            OptionDriver.apply(entry.option, off);
            mc.effectRenderer.clearEffects(mc.world);
            spawn.run();
        });
        script.waitTicks(1);
        script.run(() -> {
            counts[1] = particleCount();
            OptionDriver.apply(entry.option, original[0]);
            mc.effectRenderer.clearEffects(mc.world);
            boolean ok = counts[0] > 0 && counts[1] == 0;
            report.check(scene, label, ok ? "OK" : "FAIL", "particles with " + original[0] + "=" + counts[0]
                + ", with " + off + "=" + counts[1]);
        });
    }

    private void rainSplashCheck() {
        script.run(() -> {
            OptionDriver.Entry entry = findOn("particle", "weather.rain");
            if (entry == null) {
                report.problem("rain particle option not found");
                return;
            }
            Object original = entry.option.getValue();
            int[] counts = new int[2];
            script.run(() -> mc.effectRenderer.clearEffects(mc.world));
            script.waitTicks(20);
            script.run(() -> {
                counts[0] = particleCount();
                OptionDriver.apply(entry.option, false);
                mc.effectRenderer.clearEffects(mc.world);
            });
            script.waitTicks(20);
            script.run(() -> {
                counts[1] = particleCount();
                OptionDriver.apply(entry.option, original);
                report.check(scene, "rain splash particles", counts[0] > 0 && counts[1] == 0 ? "OK" : "FAIL",
                    "particles after 1s with " + original + "=" + counts[0] + ", with false=" + counts[1]);
            });
        });
    }

    private int particleCount() {
        try {
            return Integer.parseInt(mc.effectRenderer.getStatistics().trim());
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private void animationChecks() {
        String[] sprites = {"minecraft:blocks/water_still", "minecraft:blocks/lava_still",
            "minecraft:blocks/fire_layer_0",
            "minecraft:blocks/portal", "minecraft:blocks/sea_lantern"};
        boolean[] visibleOnly = {false};
        script.run(() -> {
            visibleOnly[0] = CeleritasVintage.options().performance.animateOnlyVisibleTextures;
            CeleritasVintage.options().performance.animateOnlyVisibleTextures = false;
        });
        animationSample("animations: all on", null, sprites);
        script.run(() -> {
            for (OptionDriver.Entry entry : entries) {
                if (entry.page.equals("animation") && entry.option.getControl() instanceof TickBoxControl) {
                    animationSample("animations: " + entry.id + "=false", entry, sprites);
                }
            }
        });
        script.run(() -> CeleritasVintage.options().performance.animateOnlyVisibleTextures = visibleOnly[0]);
    }

    private void animationSample(String label, OptionDriver.Entry entry, String[] sprites) {
        int[] before = new int[sprites.length];
        Object[] original = {null};
        script.run(() -> {
            if (entry != null) {
                original[0] = entry.option.getValue();
                OptionDriver.apply(entry.option, false);
            }
        });
        script.waitTicks(10);
        script.run(() -> {
            for (int i = 0; i < sprites.length; i++) {
                before[i] = frameCounter(sprites[i]);
            }
        });
        script.waitTicks(40);
        script.run(() -> {
            StringJoiner detail = new StringJoiner(" ");
            for (int i = 0; i < sprites.length; i++) {
                int after = frameCounter(sprites[i]);
                String name = sprites[i].substring(sprites[i].lastIndexOf('/') + 1);
                detail.add(name + "=" + (before[i] < 0 ? "missing" : after != before[i] ? "animating" : "still"));
            }
            report.check(scene, label, "INFO", detail.toString());
            if (entry != null) {
                OptionDriver.apply(entry.option, original[0]);
            }
        });
        script.waitTicks(10);
    }

    private int frameCounter(String sprite) {
        TextureAtlasSprite atlasSprite = mc.getTextureMapBlocks().getAtlasSprite(sprite);
        if (atlasSprite == null || atlasSprite == mc.getTextureMapBlocks().getMissingSprite()) {
            return -1;
        }
        Object counter = OptionDriver.read(atlasSprite, TextureAtlasSprite.class, "frameCounter");
        return (Integer) counter;
    }

    private void pistonCheck() {
        script.run(() -> {
            OptionDriver.Entry entry = find("tile.pistonbase.name");
            if (entry == null) {
                report.problem("piston option not found");
                return;
            }
            Object original = entry.option.getValue();
            BufferedImage[][] captured = new BufferedImage[2][4];
            boolean[] values = {true, false};
            for (int run = 0; run < 2; run++) {
                int current = run;
                script.run(() -> OptionDriver.apply(entry.option, values[current]));
                script.waitTicks(5);
                script.server("piston on", server -> Scenes.block(server, Scenes.PISTON_POWER,
                    Blocks.REDSTONE_BLOCK.getDefaultState()));
                for (int tick = 0; tick < 4; tick++) {
                    int index = tick;
                    script.waitTicks(1);
                    script.run(() -> captured[current][index] = Shots.capture());
                }
                script.waitTicks(10);
                script.server("piston off", server -> Scenes.block(server, Scenes.PISTON_POWER,
                    Blocks.AIR.getDefaultState()));
                script.waitTicks(15);
            }
            script.run(() -> {
                OptionDriver.apply(entry.option, original);
                StringJoiner detail = new StringJoiner(" ");
                for (int tick = 0; tick < 4; tick++) {
                    Shots.Diff diff = Shots.diff(captured[0][tick], captured[1][tick]);
                    detail.add(String.format(Locale.ROOT, "t%d=%.2f%%", tick + 1, diff.changed * 100));
                    Shots.write(Shots.pair(captured[0][tick], captured[1][tick], "piston animation on | off, tick "
                        + (tick + 1)), new File(pairDir, "check-piston-t" + (tick + 1) + ".png"));
                }
                report.check(scene, "piston animation on vs off", "INFO", detail.toString());
            });
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Chest meshing
    // ---------------------------------------------------------------------------------------------

    /**
     * Checks that closed chests leave Celeritas's block entity lists for the terrain mesh, that opening one brings it
     * back to its renderer and closing it returns it to the mesh, and compares the frame rate over a field of chests.
     */
    private void chestMeshingCheck() {
        script.run(() -> {
            OptionDriver.Entry entry = find("option.chest_meshing");
            if (entry == null) {
                report.problem("chest_meshing option not found");
                return;
            }
            Object original = entry.option.getValue();
            BufferedImage[] shots = new BufferedImage[4];
            String[] listed = new String[4];
            double[] fps = new double[2];
            script.server("chest showcase", Scenes::buildChests);
            script.server("chest camera", Scenes::chestCamera);
            script.waitTicks(100);
            script.run(() -> {
                report.info("chest showcase", describeChests());
                OptionDriver.apply(entry.option, true);
            });
            script.waitTicks(40);
            script.run(() -> {
                shots[0] = Shots.capture();
                listed[0] = listedChests(Scenes.SHOWCASE_CHESTS);
            });
            script.server("open lids", server -> Scenes.chestLids(server, 1));
            script.waitTicks(4);
            script.run(() -> {
                shots[1] = Shots.capture();
                listed[1] = listedChests(Scenes.SHOWCASE_CHESTS);
            });
            script.server("close lids", server -> Scenes.chestLids(server, 0));
            script.waitTicks(30);
            script.run(() -> {
                shots[2] = Shots.capture();
                listed[2] = listedChests(Scenes.SHOWCASE_CHESTS);
                OptionDriver.apply(entry.option, false);
            });
            script.waitTicks(40);
            script.run(() -> {
                shots[3] = Shots.capture();
                listed[3] = listedChests(Scenes.SHOWCASE_CHESTS);
            });

            // Frame rate over the field, renderer first, without frame limits.
            int[] limits = new int[3];
            script.server("chest field", Scenes::buildChestField);
            script.server("chest field camera", Scenes::chestFieldCamera);
            script.run(() -> {
                limits[0] = mc.gameSettings.limitFramerate;
                limits[1] = CeleritasExtraClientMod.options().extraSettings.inactiveFpsLimit;
                limits[2] = CeleritasExtraClientMod.options().extraSettings.minimizedFpsLimit;
                mc.gameSettings.limitFramerate = 260;
                CeleritasExtraClientMod.options().extraSettings.inactiveFpsLimit = 0;
                CeleritasExtraClientMod.options().extraSettings.minimizedFpsLimit = 0;
                setVsync(false);
            });
            script.waitTicks(160);
            measureFps(value -> fps[0] = value);
            script.run(() -> OptionDriver.apply(entry.option, true));
            script.waitTicks(80);
            measureFps(value -> fps[1] = value);
            script.run(() -> {
                Shots.write(Shots.capture(), new File(pairDir, "check-chest-field-meshed.png"));
                mc.gameSettings.limitFramerate = limits[0];
                CeleritasExtraClientMod.options().extraSettings.inactiveFpsLimit = limits[1];
                CeleritasExtraClientMod.options().extraSettings.minimizedFpsLimit = limits[2];
            });

            script.server("camera", Scenes::overworldCamera);
            script.run(() -> {
                OptionDriver.apply(entry.option, original);
                Shots.write(Shots.pair(shots[3], shots[0], "closed chests: renderer | terrain mesh"),
                    new File(pairDir, "check-chest-meshing.png"));
                Shots.write(shots[3], new File(pairDir, "check-chest-renderer-full.png"));
                Shots.write(shots[0], new File(pairDir, "check-chest-mesh-full.png"));
                Shots.write(Shots.pair(shots[0], shots[1], "terrain mesh: closed | 4 ticks after opening"),
                    new File(pairDir, "check-chest-opening.png"));
                Shots.write(Shots.pair(shots[0], shots[2], "terrain mesh: before opening | after closing"),
                    new File(pairDir, "check-chest-closing.png"));
                int all = Scenes.SHOWCASE_CHESTS.length;
                int opened = Scenes.OPENED_CHESTS.length;
                String expectedOpen = opened + "/" + all + " (" + openedText() + ")";
                report.check(scene, "closed chests leave the block entity lists", listed[0].startsWith("0/") ? "OK"
                    : "FAIL", "listed " + listed[0]);
                report.check(scene, "opening chests return to their renderer", listed[1].equals(expectedOpen) ? "OK"
                    : "FAIL", "listed " + listed[1] + ", expected the " + opened + " opened");
                report.check(scene, "closed again: back in the mesh", listed[2].startsWith("0/") ? "OK" : "FAIL",
                    "listed " + listed[2] + String.format(Locale.ROOT, ", image change %.2f%%",
                        Shots.diff(shots[0], shots[2]).changed * 100));
                report.check(scene, "option off: every chest with its renderer", listed[3].startsWith(all + "/")
                    ? "OK" : "FAIL", "listed " + listed[3]);
                report.check(scene, "chest meshing frame rate", "INFO", String.format(Locale.ROOT,
                    "%d chests: renderer %.1f fps, terrain mesh %.1f fps; window active=%s",
                    Scenes.chestFieldCount(), fps[0], fps[1], Display.isActive()));
            });
        });
    }

    /**
     * Modded chests, from the stand-ins: their textures are learned, they join the terrain once a resource reload
     * puts the textures in the atlas, they go back to their renderers while their lids move, and the labelled chest
     * never leaves its renderer.
     */
    private void moddedChestCheck() {
        script.run(() -> {
            OptionDriver.Entry chests = find("option.chest_meshing");
            OptionDriver.Entry modded = find("modded_chest_meshing");
            if (chests == null || modded == null) {
                report.problem("modded_chest_meshing option not found");
                return;
            }
            Object originalChests = chests.option.getValue();
            Object originalModded = modded.option.getValue();
            CeleritasExtraGameOptions options = CeleritasExtraClientMod.options();
            String[] originalTextures = options.renderSettings.chestMeshingTextures;
            BufferedImage[] shots = new BufferedImage[3];
            String[] listed = new String[5];
            String[] learned = new String[1];
            script.run(() -> {
                OptionDriver.apply(chests.option, true);
                OptionDriver.apply(modded.option, true);
                // Nothing learned yet, so the check sees a texture learned and then taken in by the atlas.
                options.renderSettings.chestMeshingTextures = new String[0];
                options.saveChestMeshingTextures();
                mc.refreshResources();
            });
            script.server("modded chests", SmokeChests::build);
            script.server("chest camera", Scenes::chestCamera);
            script.waitTicks(100);
            script.run(() -> {
                listed[0] = listedChests(SmokeChests.CHESTS);
                learned[0] = String.join(" ", options.renderSettings.chestMeshingTextures);
                mc.refreshResources();
            });
            script.waitTicks(100);
            script.run(() -> {
                shots[0] = Shots.capture();
                listed[1] = listedChests(SmokeChests.CHESTS);
            });
            script.server("open modded lids", server -> SmokeChests.lids(server, 1));
            script.waitTicks(4);
            script.run(() -> listed[2] = listedChests(SmokeChests.CHESTS));
            script.server("close modded lids", server -> SmokeChests.lids(server, 0));
            script.waitTicks(50);
            script.run(() -> {
                shots[1] = Shots.capture();
                listed[3] = listedChests(SmokeChests.CHESTS);
                OptionDriver.apply(modded.option, false);
            });
            script.waitTicks(40);
            script.run(() -> {
                shots[2] = Shots.capture();
                listed[4] = listedChests(SmokeChests.CHESTS);
                String probes = ModdedChests.describe();
                OptionDriver.apply(modded.option, originalModded);
                OptionDriver.apply(chests.option, originalChests);
                options.renderSettings.chestMeshingTextures = originalTextures;
                options.saveChestMeshingTextures();
                Shots.write(Shots.pair(shots[2], shots[0], "modded chests: renderer | terrain mesh"),
                    new File(pairDir, "check-modded-chest-meshing.png"));
                Shots.write(Shots.pair(shots[0], shots[1], "modded terrain mesh: before opening | after closing"),
                    new File(pairDir, "check-modded-chest-closing.png"));
                Shots.write(shots[2], new File(pairDir, "check-modded-chest-renderer-full.png"));
                Shots.write(shots[0], new File(pairDir, "check-modded-chest-mesh-full.png"));
                int all = SmokeChests.CHESTS.length;
                String onlyLabelled = "1/" + all + " (" + SmokeChests.LABELLED.getX() + ","
                    + SmokeChests.LABELLED.getZ() + ")";
                boolean bothLearned = learned[0].contains("christmas.png") && learned[0].contains("normal_double.png")
                    && !learned[0].contains("trapped.png");
                report.check(scene, "modded chest textures are learned", bothLearned ? "OK" : "FAIL",
                    "learned " + learned[0]);
                // The half of the double chest that draws nothing can leave at once: the other half still draws it.
                String secondHalf = SmokeChests.SECOND_HALF.getX() + "," + SmokeChests.SECOND_HALF.getZ();
                boolean waiting = listed[0].startsWith((all - 1) + "/") && !listed[0].contains(secondHalf);
                report.check(scene, "modded chests wait for the atlas", waiting ? "OK" : "FAIL", "listed "
                    + listed[0] + ", expected all but the second half " + secondHalf);
                report.check(scene, "modded chests leave the block entity lists", listed[1].equals(onlyLabelled)
                    ? "OK" : "FAIL", "listed " + listed[1] + ", expected only the labelled chest");
                boolean reopened = listed[2].contains(SmokeChests.OPENED[0].getX() + "," + SmokeChests.OPENED[0]
                    .getZ()) && listed[2].contains(SmokeChests.OPENED[1].getX() + "," + SmokeChests.OPENED[1].getZ());
                report.check(scene, "opening modded chests return to their renderer", reopened ? "OK" : "FAIL",
                    "listed " + listed[2]);
                report.check(scene, "modded chests closed again: back in the mesh", listed[3].equals(onlyLabelled)
                    ? "OK" : "FAIL", "listed " + listed[3] + String.format(Locale.ROOT, ", image change %.2f%%",
                        Shots.diff(shots[0], shots[1]).changed * 100));
                report.check(scene, "modded option off: every modded chest with its renderer",
                    listed[4].startsWith(all + "/") ? "OK" : "FAIL", "listed " + listed[4]);
                report.check(scene, "meshed chests drawn unseen still match", probes.contains(", 0 of ")
                    && !probes.endsWith(" of 0 probes found a change") ? "OK" : "FAIL", probes);
                report.check(scene, "modded chests: renderer against mesh", "INFO", String.format(Locale.ROOT,
                    "image change %.2f%%", Shots.diff(shots[2], shots[0]).changed * 100));
            });
        });
    }

    /** The modded chest checks again with real chests, when the run loads Iron Chests and Lootr (-PsmokeMods). */
    private void realChestCheck() {
        if (!SmokeRealChests.present()) {
            script.run(() -> report.check(scene, "real modded chests", "INFO",
                "skipped: run with -PsmokeMods to load Iron Chests and Lootr"));
            return;
        }
        script.run(() -> {
            OptionDriver.Entry chests = find("option.chest_meshing");
            OptionDriver.Entry modded = find("modded_chest_meshing");
            if (chests == null || modded == null) {
                report.problem("modded_chest_meshing option not found");
                return;
            }
            Object originalChests = chests.option.getValue();
            Object originalModded = modded.option.getValue();
            CeleritasExtraGameOptions options = CeleritasExtraClientMod.options();
            String[] originalTextures = options.renderSettings.chestMeshingTextures;
            BufferedImage[] shots = new BufferedImage[5];
            String[] listed = new String[7];
            String[] learned = new String[2];
            BlockPos[] all = SmokeRealChests.ALL;
            script.run(() -> {
                OptionDriver.apply(chests.option, true);
                OptionDriver.apply(modded.option, true);
                options.renderSettings.chestMeshingTextures = new String[0];
                options.saveChestMeshingTextures();
                mc.refreshResources();
            });
            script.server("real chests", SmokeRealChests::build);
            script.server("real chest camera", SmokeRealChests::camera);
            script.waitTicks(100);
            script.run(() -> {
                listed[0] = listedChests(all);
                learned[0] = String.join(" ", options.renderSettings.chestMeshingTextures);
                mc.refreshResources();
            });
            script.waitTicks(100);
            script.run(() -> {
                shots[0] = Shots.capture();
                listed[1] = listedChests(all);
            });
            script.server("open real chests", SmokeRealChests::open);
            script.waitTicks(4);
            script.run(() -> {
                listed[2] = listedChests(all);
                SmokeRealChests.closeOnClient();
            });
            script.server("close real lids", SmokeRealChests::closeOnServer);
            // Closing the inventory grabs the mouse again, which can turn the view a little.
            script.server("real chest camera", SmokeRealChests::camera);
            script.waitTicks(50);
            script.run(() -> {
                shots[1] = Shots.capture();
                listed[3] = listedChests(all);
            });
            script.server("loot a Lootr chest", SmokeRealChests::loot);
            script.waitTicks(40);
            script.run(() -> {
                shots[2] = Shots.capture();
                listed[4] = listedChests(all);
                learned[1] = String.join(" ", options.renderSettings.chestMeshingTextures);
                mc.refreshResources();
            });
            script.waitTicks(100);
            script.run(() -> {
                shots[3] = Shots.capture();
                listed[5] = listedChests(all);
                OptionDriver.apply(modded.option, false);
            });
            script.waitTicks(40);
            script.run(() -> {
                shots[4] = Shots.capture();
                listed[6] = listedChests(all);
                String probes = ModdedChests.describe();
                OptionDriver.apply(modded.option, originalModded);
                OptionDriver.apply(chests.option, originalChests);
                options.renderSettings.chestMeshingTextures = originalTextures;
                options.saveChestMeshingTextures();
                Shots.write(Shots.pair(shots[4], shots[3], "real chests: renderer | terrain mesh"),
                    new File(pairDir, "check-real-chest-meshing.png"));
                Shots.write(Shots.pair(shots[0], shots[2], "terrain mesh: before | after looting a Lootr chest"),
                    new File(pairDir, "check-real-chest-looting.png"));
                Shots.write(shots[4], new File(pairDir, "check-real-chest-renderer-full.png"));
                Shots.write(shots[3], new File(pairDir, "check-real-chest-mesh-full.png"));

                String onlyCrystal = "1/" + all.length + " (" + at(SmokeRealChests.CRYSTAL) + ")";
                StringJoiner missing = new StringJoiner(" ");
                for (String type : new String[] {"iron", "gold", "diamond", "copper", "silver", "obsidian", "dirt"})
                    if (!learned[0].contains("ironchest:textures/model/chest/" + type + "_chest.png"))
                        missing.add(type);
                if (!learned[0].contains("lootr:textures/chest.png"))
                    missing.add("lootr");
                boolean crystalLearned = learned[0].contains("crystal_chest.png");
                report.check(scene, "real chest textures are learned", missing.length() == 0 && !crystalLearned
                    ? "OK" : "FAIL", "learned " + learned[0] + (missing.length() == 0 ? "" : "; missing " + missing)
                    + (crystalLearned ? "; the crystal chest must not be learned" : ""));
                report.check(scene, "real chests wait for the atlas", listed[0].startsWith(all.length + "/") ? "OK"
                    : "FAIL", "listed " + listed[0]);
                report.check(scene, "real chests leave the block entity lists", listed[1].equals(onlyCrystal)
                    ? "OK" : "FAIL", "listed " + listed[1] + ", expected only the crystal chest");
                boolean reopened = listed[2].contains(at(SmokeRealChests.OPENED[0]))
                    && listed[2].contains(at(SmokeRealChests.OPENED[1]));
                report.check(scene, "opening real chests return to their renderer", reopened ? "OK" : "FAIL",
                    "listed " + listed[2]);
                report.check(scene, "real chests closed again: back in the mesh", listed[3].equals(onlyCrystal)
                    ? "OK" : "FAIL", "listed " + listed[3] + String.format(Locale.ROOT, ", image change %.2f%%",
                        Shots.diff(shots[0], shots[1]).changed * 100));
                boolean lootedBack = listed[4].contains(at(SmokeRealChests.LOOTED))
                    && learned[1].contains("lootr:textures/chest_opened.png");
                report.check(scene, "a looted Lootr chest returns to its renderer", lootedBack ? "OK" : "FAIL",
                    "listed " + listed[4] + "; learned " + learned[1]);
                report.check(scene, "the looted Lootr chest is meshed after a reload", listed[5].equals(onlyCrystal)
                    ? "OK" : "FAIL", "listed " + listed[5]);
                report.check(scene, "real chests, option off: every chest with its renderer",
                    listed[6].startsWith(all.length + "/") ? "OK" : "FAIL", "listed " + listed[6]);
                report.check(scene, "real meshed chests drawn unseen still match", probes.contains(", 0 of ")
                    && !probes.endsWith(" of 0 probes found a change") ? "OK" : "FAIL", probes);
                report.check(scene, "real chests: renderer against mesh", "INFO", String.format(Locale.ROOT,
                    "image change %.2f%%; looted chest with its renderer against all with theirs %.2f%%",
                    Shots.diff(shots[4], shots[3]).changed * 100, Shots.diff(shots[4], shots[2]).changed * 100));
            });
        });
    }

    private static String at(BlockPos pos) {
        return pos.getX() + "," + pos.getZ();
    }

    /** Counts the chests at the positions that Celeritas's built sections hand to the block entity renderer. */
    private String listedChests(BlockPos[] positions) {
        int listed = 0;
        StringJoiner which = new StringJoiner(" ");
        for (BlockPos pos : positions) {
            Collection<?> entities = sectionBlockEntities(pos);
            if (entities == null) {
                return "section not built at " + pos;
            }
            for (Object entity : entities) {
                if (entity instanceof TileEntity && ((TileEntity) entity).getPos().equals(pos)) {
                    listed++;
                    which.add(pos.getX() + "," + pos.getZ());
                    break;
                }
            }
        }
        return listed == 0 ? "0/" + positions.length : listed + "/" + positions.length + " (" + which + ")";
    }

    private static Collection<?> sectionBlockEntities(BlockPos pos) {
        try {
            Object manager = CeleritasWorldRenderer.instance().getRenderSectionManager();
            Method lookup = RenderSectionManager.class.getDeclaredMethod("getRenderSection", int.class, int.class,
                int.class);
            lookup.setAccessible(true);
            RenderSection section = (RenderSection) lookup.invoke(manager, pos.getX() >> 4, pos.getY() >> 4,
                pos.getZ() >> 4);
            if (section == null || !(section.getBuiltContext() instanceof MinecraftBuiltRenderSectionData)) {
                return null;
            }
            MinecraftBuiltRenderSectionData<?, ?> data = (MinecraftBuiltRenderSectionData<?, ?>) section
                .getBuiltContext();
            List<Object> entities = new ArrayList<>();
            if (data.culledBlockEntities != null) {
                entities.addAll(data.culledBlockEntities);
            }
            if (data.globalBlockEntities != null) {
                entities.addAll(data.globalBlockEntities);
            }
            return entities;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String openedText() {
        StringJoiner joiner = new StringJoiner(" ");
        for (BlockPos pos : Scenes.OPENED_CHESTS) {
            joiner.add(pos.getX() + "," + pos.getZ());
        }
        return joiner.toString();
    }

    private String describeChests() {
        StringJoiner joiner = new StringJoiner("; ");
        for (BlockPos pos : Scenes.SHOWCASE_CHESTS) {
            joiner.add(pos.getX() + "," + pos.getZ() + " " + mc.world.getBlockState(pos));
        }
        return joiner.toString();
    }

    private void lightUpdateCheck() {
        script.run(() -> {
            OptionDriver.Entry entry = find("light_updates");
            if (entry == null) {
                report.problem("light_updates option not found");
                return;
            }
            Object original = entry.option.getValue();
            int[] light = new int[4];
            BufferedImage[] shots = new BufferedImage[2];
            boolean[] values = {true, false};
            for (int run = 0; run < 2; run++) {
                int current = run;
                script.run(() -> OptionDriver.apply(entry.option, values[current]));
                script.waitTicks(5);
                script.server("lamp on",
                    server -> Scenes.block(server, Scenes.LAMP, Blocks.GLOWSTONE.getDefaultState()));
                script.waitTicks(15);
                script.run(() -> {
                    light[current * 2] = mc.world.getLightFor(EnumSkyBlock.BLOCK, Scenes.LAMP.up());
                    shots[current] = Shots.capture();
                });
                script.server("lamp off", server -> Scenes.block(server, Scenes.LAMP, Blocks.AIR.getDefaultState()));
                script.waitTicks(15);
                script.run(() -> light[current * 2 + 1] = mc.world.getLightFor(EnumSkyBlock.BLOCK, Scenes.LAMP.up()));
            }
            script.run(() -> {
                OptionDriver.apply(entry.option, original);
                Shots.write(Shots.pair(shots[0], shots[1], "glowstone placed: light updates on | off"), new File(
                    pairDir, "check-light-updates.png"));
                boolean ok = light[0] > 0 && light[1] == 0 && light[2] == 0;
                report.check(scene, "light updates", ok ? "OK" : "CHECK", "on: lit=" + light[0] + " removed="
                    + light[1] + "; off: lit=" + light[2] + " removed=" + light[3]);
            });
        });
    }

    /** Reads the fog color below the world bottom with void fog on and off. */
    private void voidFogCheck() {
        script.run(() -> {
            OptionDriver.Entry entry = find("void_fog");
            if (entry == null) {
                report.problem("void_fog option not found");
                return;
            }
            Object original = entry.option.getValue();
            float[] brightness = new float[2];
            BufferedImage[] shots = new BufferedImage[2];
            boolean[] values = {true, false};
            for (int run = 0; run < 2; run++) {
                int current = run;
                script.run(() -> OptionDriver.apply(entry.option, values[current]));
                script.waitTicks(5);
                script.run(() -> {
                    brightness[current] = fogBrightness();
                    shots[current] = Shots.capture();
                });
            }
            script.run(() -> {
                OptionDriver.apply(entry.option, original);
                Shots.write(Shots.pair(shots[0], shots[1], "below y=0: void fog on | off"), new File(pairDir,
                    "check-void-fog.png"));
                boolean ok = brightness[0] < 0.01F && brightness[1] > 0.1F;
                report.check(scene, "void fog below the world", ok ? "OK" : "FAIL", String.format(Locale.ROOT,
                    "fog color sum on=%.3f off=%.3f", brightness[0], brightness[1]));
            });
        });
    }

    private float fogBrightness() {
        float sum = 0.0F;
        for (String channel : new String[]{"fogColorRed", "fogColorGreen", "fogColorBlue"}) {
            sum += (Float) OptionDriver.read(mc.entityRenderer, EntityRenderer.class, channel);
        }
        return sum;
    }

    private void debugHudChecks() {
        script.run(() -> {
            OptionDriver.Entry entry = find("steady_debug_hud_refresh_interval");
            if (entry == null) {
                report.problem("debug HUD refresh option not found");
                return;
            }
            Object original = entry.option.getValue();
            mc.gameSettings.showDebugInfo = true;
            for (Object value : OptionDriver.candidates(entry.option)) {
                int[] changes = {0};
                BufferedImage[] last = {null};
                script.run(() -> OptionDriver.apply(entry.option, value));
                script.waitTicks(5);
                for (int i = 0; i < 40; i++) {
                    script.waitTicks(1);
                    script.run(() -> {
                        BufferedImage shot = Shots.capture();
                        if (last[0] != null && Shots.diff(last[0], shot, 0, 0, 0.5, 0.45).changed > 0.0005) {
                            changes[0]++;
                        }
                        last[0] = shot;
                    });
                }
                script.run(() -> report.check(scene, "F3 refresh interval=" + value, "INFO", changes[0]
                    + " text changes in 40 ticks"));
            }
            script.run(() -> {
                OptionDriver.apply(entry.option, original);
                mc.gameSettings.showDebugProfilerChart = true;
            });
            script.waitTicks(40);
            script.run(() -> {
                BufferedImage shot = Shots.capture();
                Shots.write(shot, new File(pairDir, "check-f3-profiler.png"));
                mc.gameSettings.showDebugProfilerChart = false;
                mc.gameSettings.showDebugInfo = false;
            });
            script.waitTicks(3);
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Zoom
    // ---------------------------------------------------------------------------------------------

    /**
     * Holds the zoom key and checks that the field of view eases down to the zoom level and back, that the held item
     * keeps its own unless asked, that the mouse wheel zooms further and back out no further than no zoom, that the
     * mouse and the view bobbing slow down to match, that the HUD hides when asked, that the toggle mode latches even
     * though C is also the toolbar activator's key, and that the key does nothing with zooming off.
     */
    private void zoomCheck() {
        script.run(() -> {
            KeyBinding key = Zoom.key();
            OptionDriver.Entry zoom = zoomOption("zoom");
            OptionDriver.Entry mode = zoomOption("zoom_key_mode");
            OptionDriver.Entry hand = zoomOption("zoom_hand");
            OptionDriver.Entry hud = zoomOption("zoom_hide_hud");
            if (key == null || zoom == null || mode == null || hand == null || hud == null) {
                report.problem("zoom key or options not found");
                return;
            }
            int code = key.getKeyCode();
            CeleritasExtraGameOptions.ZoomSettings settings = CeleritasExtraClientMod.options().zoomSettings;
            double level = settings.level;
            report.info("zoom", "key " + Keyboard.getKeyName(code) + ", " + settings.level + "x, in "
                + settings.zoomInTime + " ms " + settings.zoomInCurve + ", out " + settings.zoomOutTime + " ms "
                + settings.zoomOutCurve);
            float[] normal = {fovOf(true), fovOf(false)};
            BufferedImage[] shots = new BufferedImage[3];
            double[] easing = new double[14];
            script.run(() -> {
                shots[0] = Shots.capture();
                KeyBinding.setKeyBindState(code, true);
            });
            for (int i = 0; i < easing.length; i++) {
                int index = i;
                script.waitTicks(1);
                script.run(() -> easing[index] = Zoom.level());
            }
            script.waitTicks(10);
            script.run(() -> {
                shots[1] = Shots.capture();
                expectZoom("zoom key held: view zoomed", normal[0] / fovOf(true), level);
                expectZoom("zoom key held: held item unchanged", normal[1] / fovOf(false), 1.0);
                // The first sample may come before the key is seen, so ask only for a few frames on the way.
                StringJoiner levels = new StringJoiner(" ");
                boolean rising = true;
                int between = 0;
                for (int i = 0; i < easing.length; i++) {
                    levels.add(String.format(Locale.ROOT, "%.2f", easing[i]));
                    rising &= i == 0 || easing[i] >= easing[i - 1];
                    if (easing[i] > 1.01 && easing[i] < level - 0.01) {
                        between++;
                    }
                }
                boolean eased = rising && between >= 3 && Math.abs(easing[easing.length - 1] - level) < 1.0E-6;
                report.check(scene, "zoom eases in and arrives", eased ? "OK" : "FAIL", "level per tick " + levels);
                report.check(scene, "zoomed mouse speed", Math.abs(Zoom.sensitivity() - 1.0 / level) < 1.0E-4
                    ? "OK" : "FAIL", String.format(Locale.ROOT, "%.4f, expected %.4f", Zoom.sensitivity(), 1.0 / level));
                report.check(scene, "zoomed view bobbing", Math.abs(Zoom.bobbing() - 1.0 / level) < 1.0E-4
                    ? "OK" : "FAIL", String.format(Locale.ROOT, "%.4f, expected %.4f", Zoom.bobbing(), 1.0 / level));
                report.check(scene, "smooth camera off by default", !mc.gameSettings.smoothCamera
                    && !Zoom.cinematicCamera() ? "OK" : "FAIL", "vanilla " + mc.gameSettings.smoothCamera + ", zoom "
                        + Zoom.cinematicCamera());
                distantHorizonsZoomCheck("Distant Horizons sees the zoom", true);
                OptionDriver.apply(hand.option, true);
                OptionDriver.apply(hud.option, true);
            });
            script.waitTicks(5);
            script.run(() -> {
                shots[2] = Shots.capture();
                expectZoom("held item zoomed when asked", normal[1] / fovOf(false), level);
                Shots.Diff hotbar = Shots.diff(shots[1], shots[2], 0.25, 0.85, 0.75, 1.0);
                report.check(scene, "HUD hidden while zoomed", hotbar.changed > 0.05 ? "OK" : "FAIL",
                    String.format(Locale.ROOT, "hotbar area change %.2f%%", hotbar.changed * 100));
                OptionDriver.apply(hand.option, false);
                OptionDriver.apply(hud.option, false);
                boolean first = Zoom.scroll(1);
                boolean second = Zoom.scroll(1);
                report.check(scene, "mouse wheel belongs to the zoom", first && second ? "OK" : "FAIL",
                    first + " " + second);
            });
            script.waitTicks(20);
            script.run(() -> {
                expectZoom("mouse wheel zooms further in", normal[0] / fovOf(true), level * 1.25 * 1.25);
                for (int i = 0; i < 20; i++) {
                    Zoom.scroll(-1);
                }
            });
            script.waitTicks(20);
            script.run(() -> {
                double ratio = normal[0] / fovOf(true);
                report.check(scene, "mouse wheel zooms out no further than no zoom", ratio > 0.999 && ratio < 1.25
                    ? "OK" : "FAIL", String.format(Locale.ROOT, "%.3fx", ratio));
                KeyBinding.setKeyBindState(code, false);
            });
            script.waitTicks(20);
            script.run(() -> {
                expectZoom("zoom key released: view back", normal[0] / fovOf(true), 1.0);
                report.check(scene, "zoom key released: mouse and bobbing back", Zoom.sensitivity() == 1.0F
                    && Zoom.bobbing() == 1.0F && !Zoom.engaged() ? "OK" : "FAIL", "");
                distantHorizonsZoomCheck("Distant Horizons sees the zoom end", false);
                report.check(scene, "zoomed view", "INFO", String.format(Locale.ROOT, "image change %.2f%%",
                    Shots.diff(shots[0], shots[1]).changed * 100));
                Shots.write(Shots.pair(shots[0], shots[1], "zoom: off | held"), new File(pairDir, "check-zoom.png"));
                Shots.write(Shots.pair(shots[1], shots[2], "zoomed: as set | hidden HUD and zoomed hand"),
                    new File(pairDir, "check-zoom-hud-hand.png"));
                // Toggle mode, pressed as a player does: down for a few ticks, then up.
                OptionDriver.apply(mode.option, CeleritasExtraGameOptions.ZoomKeyMode.TOGGLE);
                KeyBinding.setKeyBindState(code, true);
            });
            script.waitTicks(3);
            script.run(() -> KeyBinding.setKeyBindState(code, false));
            script.waitTicks(20);
            script.run(() -> {
                expectZoom("toggle: stays zoomed after the key is let go", normal[0] / fovOf(true), level);
                KeyBinding.setKeyBindState(code, true);
            });
            script.waitTicks(3);
            script.run(() -> KeyBinding.setKeyBindState(code, false));
            script.waitTicks(20);
            script.run(() -> {
                expectZoom("toggle: the next press zooms back out", normal[0] / fovOf(true), 1.0);
                OptionDriver.apply(mode.option, CeleritasExtraGameOptions.ZoomKeyMode.HOLD);
                OptionDriver.apply(zoom.option, false);
                KeyBinding.setKeyBindState(code, true);
            });
            script.waitTicks(20);
            script.run(() -> {
                expectZoom("zoom off: the key does nothing", normal[0] / fovOf(true), 1.0);
                KeyBinding.setKeyBindState(code, false);
                OptionDriver.apply(zoom.option, true);
            });
            script.waitTicks(10);
        });
    }

    /** Sweeps the zoom options with the key held and instant zooms, so each screenshot shows the setting's effect. */
    private void zoomSweep() {
        KeyBinding key = Zoom.key();
        if (key == null) {
            return;
        }
        withPresets(entry -> entry.id.endsWith("zoom_in_time") || entry.id.endsWith("zoom_out_time"), 0, () -> {
            script.run(() -> KeyBinding.setKeyBindState(key.getKeyCode(), true));
            script.waitTicks(10);
            sweep(entry -> entry.page.equals("zoom") && !entry.id.endsWith("_curve") && !entry.id.endsWith("_time"));
            script.run(() -> KeyBinding.setKeyBindState(key.getKeyCode(), false));
            script.waitTicks(10);
        });
    }

    private OptionDriver.Entry zoomOption(String name) {
        for (OptionDriver.Entry entry : entries) {
            if (entry.id.endsWith(".option." + name)) {
                return entry;
            }
        }
        return null;
    }

    /** The field of view the game projects with: the world's, or the held item's. */
    private float fovOf(boolean world) {
        try {
            Method method = EntityRenderer.class.getDeclaredMethod("getFOVModifier", float.class, boolean.class);
            method.setAccessible(true);
            return (Float) method.invoke(mc.entityRenderer, 1.0F, world);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Distant Horizons loads the LODs in view at a finer detail while the camera is zoomed in. It finds the
     * magnification each frame by comparing the projection the game drew with against the field of view setting, so
     * this zoom should reach it untouched, provided its renderer runs under Celeritas.
     */
    private void distantHorizonsZoomCheck(String subject, boolean zoomed) {
        double magnification;
        try {
            Class<?> cameraZoom = Class.forName("com.seibel.distanthorizons.core.render.CameraZoom");
            magnification = cameraZoom.getField("magnification").getDouble(cameraZoom.getField("INSTANCE").get(null));
        } catch (ReflectiveOperationException | LinkageError exception) {
            report.check(scene, subject, "INFO", "skipped: run with -PdistantHorizons to load Distant Horizons");
            return;
        }
        // Distant Horizons compares the tangents of the half angles and ignores anything under 1.5 times.
        double expected = Math.tan(Math.toRadians(mc.gameSettings.fovSetting) / 2)
            / Math.tan(Math.toRadians(fovOf(true)) / 2);
        boolean seen = zoomed ? magnification >= 1.5 && Math.abs(magnification / expected - 1.0) < 0.05
            : magnification == 1.0;
        report.check(scene, subject, seen ? "OK" : "FAIL", String.format(Locale.ROOT,
            "magnification %.3f, expected %.3f", magnification, zoomed ? expected : 1.0));
    }

    private void expectZoom(String subject, double zoom, double expected) {
        report.check(scene, subject, Math.abs(zoom / expected - 1.0) < 0.01 ? "OK" : "FAIL",
            String.format(Locale.ROOT, "%.3fx, expected %.3fx", zoom, expected));
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private OptionDriver.Entry find(String idPart) {
        return findOn(null, idPart);
    }

    private OptionDriver.Entry findOn(String page, String idPart) {
        for (OptionDriver.Entry entry : entries) {
            if ((page == null || entry.page.equals(page)) && entry.id.contains(idPart)) {
                return entry;
            }
        }
        return null;
    }

    private void setVsync(boolean enabled) {
        mc.gameSettings.enableVsync = enabled;
        Display.setVSyncEnabled(enabled);
    }

    private String glErrorText() {
        if (glErrors.isEmpty()) {
            return "";
        }
        StringJoiner joiner = new StringJoiner(",");
        for (int error : glErrors) {
            joiner.add("0x" + Integer.toHexString(error));
        }
        glErrors.clear();
        return joiner.toString();
    }

    private void freezeClouds() {
        if (mc.renderGlobal == null) {
            return;
        }
        try {
            if (cloudTicks == null) {
                cloudTicks = RenderGlobal.class.getDeclaredField("cloudTickCounter");
                cloudTicks.setAccessible(true);
            }
            cloudTicks.setInt(mc.renderGlobal, 0);
        } catch (ReflectiveOperationException exception) {
            cloudTicks = null;
        }
    }

    private static Object invokeStatic(String className, String methodName) {
        try {
            Method method = Class.forName(className).getDeclaredMethod(methodName);
            method.setAccessible(true);
            return method.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return "unavailable (" + exception + ")";
        }
    }

    private static String sanitize(String text) {
        String name = text.replace("celeritasextra:", "").replaceAll("[^A-Za-z0-9._-]+", "_");
        return name.length() > 60 ? name.substring(0, 60) : name;
    }

    private static void deleteRecursively(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        if (file.exists() && !file.delete()) {
            SmokeTestMod.LOGGER.warn("Could not delete {}", file);
        }
    }

}
