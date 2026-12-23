/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat;

import java.net.URLClassLoader;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NothiriumIntegrationTest {

    @Test
    void versionRangeAcceptsTheCurrentBetaRelease() {
        String dependencies = com.sumirelabs.celeritasextra.CeleritasExtraMod.class
            .getAnnotation(net.minecraftforge.fml.common.Mod.class).dependencies();
        String rangeText = dependencies.substring(dependencies.indexOf("nothirium@") + "nothirium@".length())
            .split(";")[0];
        var range = net.minecraftforge.fml.common.versioning.VersionParser.parseRange(rangeText);
        assertTrue(
            range.containsVersion(new net.minecraftforge.fml.common.versioning.DefaultArtifactVersion("0.4.9-beta")));
        assertFalse(
            range.containsVersion(new net.minecraftforge.fml.common.versioning.DefaultArtifactVersion("0.4.8-beta")));
    }

    @Test
    void nothiriumSelectsCommonHooksAndRenderLibWithoutSodiumGuiTargets() {
        assertFalse(RendererMixinPlugin.supportsMixin(true, false, true, "extra.mixin.options_search.MixinOptionsScreen"));
        assertTrue(
            RendererMixinPlugin.supportsMixin(true, false, true, "extra.mixin.nothirium.MixinRenderLibEntityDistance"));
        assertFalse(
            RendererMixinPlugin.supportsMixin(false, false, true, "extra.mixin.nothirium.MixinRenderLibEntityDistance"));
        assertTrue(RendererMixinPlugin.supportsMixin(true, false, true, "extra.mixin.render.sky.MixinRenderGlobalClouds"));
        assertTrue(RendererMixinPlugin.supportsMixin(true, false, true,
            "extra.mixin.render.block_entity.MixinTileEntityRenderDistance"));
        // Celeritas's section meshing is absent under Nothirium.
        assertFalse(RendererMixinPlugin.supportsMixin(true, false, true, "extra.mixin.celeritas.MixinChunkBuilderMeshingTask"));
        assertTrue(RendererMixinPlugin.supportsMixin(false, false, true, "extra.mixin.celeritas.MixinChunkBuilderMeshingTask"));
        assertTrue(RendererMixinPlugin.supportsMixin(false, false, false,
            "com.sumirelabs.celeritasextra.mixin.chest_meshing.MixinBlockRendererDispatcher"));
        assertTrue(RendererMixinPlugin.supportsMixin(true, false, true,
            "com.sumirelabs.celeritasextra.mixin.chest_meshing.MixinTileEntityChest"));
    }

    @Test
    void forgeAdapterLinksWithoutPrivateRendererApis() throws Exception {
        var classes = RendererMixinPlugin.class.getProtectionDomain().getCodeSource().getLocation();
        try (var isolated = new URLClassLoader(new java.net.URL[]{classes}, getClass().getClassLoader()) {

            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("org.taumc.") || name.startsWith("org.embeddedt.")
                    || name.startsWith("meldexun.")) {
                    throw new ClassNotFoundException("Optional renderer API unavailable: " + name);
                }
                if (name.startsWith("com.sumirelabs.celeritasextra.compat.nothirium.")) {
                    synchronized (getClassLoadingLock(name)) {
                        Class<?> type = findLoadedClass(name);
                        if (type == null)
                            type = findClass(name);
                        if (resolve)
                            resolveClass(type);
                        return type;
                    }
                }
                return super.loadClass(name, resolve);
            }

        }) {
            for (String name : List.of("NothiriumOptionsAdapter", "VanillaExtraOptionsScreen", "VanillaExtraTextScreen",
                "ForgeExtraConfigElements")) {
                Class<?> type = isolated.loadClass("com.sumirelabs.celeritasextra.compat.nothirium." + name);
                assertTrue(type.getDeclaredMethods().length > 0);
                assertTrue(type.getDeclaredConstructors().length > 0);
            }
        }
    }

}
