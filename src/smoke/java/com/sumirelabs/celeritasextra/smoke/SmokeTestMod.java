/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

/**
 * Dev-only in-game smoke test for Celeritas Extra. It is only on the classpath of {@code runClient -Psmoke} and only
 * starts when the {@code celeritasextra.smoke} system property is set.
 */
@Mod(modid = SmokeTestMod.MOD_ID, name = "Celeritas Extra Smoke Test", version = "dev", clientSideOnly = true, dependencies = "required-after:celeritasextra")
public final class SmokeTestMod {

    public static final String MOD_ID = "celeritasextra_smoke";
    static final Logger LOGGER = LogManager.getLogger("CELX-SMOKE");

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        SmokeChests.bindRenderers();
        if (!Boolean.getBoolean("celeritasextra.smoke")) {
            return;
        }
        LOGGER.info("Celeritas Extra smoke test armed; it starts at the main menu");
        MinecraftForge.EVENT_BUS.register(new SmokeRunner());
    }

}
