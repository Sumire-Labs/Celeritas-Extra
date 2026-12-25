/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import java.io.File;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.zoom.Zoom;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.FMLInjectionData;

/**
 * Client-side entry point that owns Celeritas Extra's configuration.
 * <p>
 * Lazily loads and caches the {@link CeleritasExtraGameOptions} backing the mod's
 * options from {@code config/celeritas-extra.cfg}, creating the {@code config} directory
 * on first use. Invoked from {@link com.sumirelabs.celeritasextra.CeleritasExtraMod} during
 * initialization, on the client side only.
 */
public class CeleritasExtraClientMod {

    private static CeleritasExtraGameOptions CONFIG;
    private static File configDirectory;

    /**
     * Supplies Forge's canonical configuration directory before the options are loaded.
     */
    public static void setConfigDirectory(File directory) {
        if (directory == null)
            return;
        boolean changed = configDirectory != null && !configDirectory.toPath().toAbsolutePath().normalize()
            .equals(directory.toPath().toAbsolutePath().normalize());
        configDirectory = directory;
        // Startup VSync can access options before Forge reaches preInit. If an
        // early fallback was used, honor Forge's canonical directory now.
        if (changed && CONFIG != null)
            CONFIG = loadConfig();
    }

    /**
     * Returns the mod's client options, loading and caching them on first access.
     *
     * @return the shared {@link CeleritasExtraGameOptions} instance
     */
    public static CeleritasExtraGameOptions options() {
        if (CONFIG == null) {
            CONFIG = loadConfig();
        }
        return CONFIG;
    }

    /**
     * Loads the options from {@code config/celeritas-extra.cfg}, creating the
     * {@code config} directory first if it does not yet exist.
     *
     * @return the freshly loaded {@link CeleritasExtraGameOptions}
     */
    private static CeleritasExtraGameOptions loadConfig() {
        if (configDirectory == null) {
            Object[] launchData = FMLInjectionData.data();
            configDirectory = launchData.length > 6 && launchData[6] instanceof File gameDirectory
                ? new File(gameDirectory, "config")
                : new File("config");
        }
        if (!configDirectory.isDirectory() && !configDirectory.mkdirs()) {
            CeleritasExtraMod.LOGGER.warn("Could not create config directory: {}", configDirectory);
        }
        File configFile = new File(configDirectory, "celeritas-extra.cfg");
        return CeleritasExtraGameOptions.load(configFile);
    }

    /**
     * Initializes the client by eagerly loading the config; called during mod init.
     *
     * @param directory Forge's canonical configuration directory
     */
    public static void onClientInit(File directory) {
        if (FMLCommonHandler.instance().getEffectiveSide().isClient()) {
            setConfigDirectory(directory);
            CeleritasExtraMod.LOGGER.info("Initializing Celeritas Extra client...");
            options();
            connectNewGuiSettings();
            Zoom.registerKey();
        }
    }

    /** Makes the new GUI read its settings from the mod's options, so that applied changes show at once. */
    static void connectNewGuiSettings() {
        RsoConfig.setTabHeaderCollapseMode(() -> options().extraSettings.tabGroupCollapse.mode());
        RsoConfig.setActionButtonOverlays(() -> options().extraSettings.showResetButton,
            () -> options().extraSettings.showUndoButton);
    }

}
