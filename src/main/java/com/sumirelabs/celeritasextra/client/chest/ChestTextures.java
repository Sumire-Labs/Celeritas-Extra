/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.annotation.Nullable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sumirelabs.celeritasextra.Reference;
import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;

/**
 * The textures modded chest renderers draw with, learned as they are seen and kept in the settings. Each goes into
 * the block atlas under a name of this mod's, so it never takes the place of a sprite another mod registers.
 */
final class ChestTextures {

    private static final Logger LOGGER = LogManager.getLogger("Celeritas Extra");
    private static final String PNG = ".png";
    /** Textures that are not image files, such as dynamic textures, which the atlas cannot take. */
    private static final Set<ResourceLocation> UNUSABLE = new HashSet<>();

    private ChestTextures() {}

    /** The atlas sprite a texture goes into. */
    static ResourceLocation spriteName(ResourceLocation texture) {
        String path = texture.getPath();
        if (path.endsWith(PNG))
            path = path.substring(0, path.length() - PNG.length());
        return new ResourceLocation(Reference.MOD_ID, "chest/" + texture.getNamespace() + "/" + path);
    }

    /** Puts the learned textures in the atlas, and forgets those no longer in the resources. */
    static void register(TextureMap atlas) {
        CeleritasExtraGameOptions options = CeleritasExtraClientMod.options();
        String[] learned = options.renderSettings.chestMeshingTextures;
        List<String> kept = new ArrayList<>(learned.length);
        for (String entry : learned) {
            ResourceLocation texture = parse(entry);
            if (texture == null || !exists(texture))
                continue;
            kept.add(texture.toString());
            atlas.setTextureEntry(new ChestSprite(spriteName(texture), texture));
        }
        if (kept.size() != learned.length) {
            options.renderSettings.chestMeshingTextures = kept.toArray(new String[0]);
            options.saveChestMeshingTextures();
        }
    }

    /** The texture's sprite, or null when the atlas does not hold it. */
    @Nullable
    static ChestSprite sprite(ResourceLocation texture) {
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
            .getAtlasSprite(spriteName(texture).toString());
        return sprite instanceof ChestSprite chest ? chest : null;
    }

    /**
     * Keeps the texture in the settings, so the atlas takes it in at the next reload.
     *
     * @return whether the atlas can take the texture
     */
    static boolean learn(ResourceLocation texture) {
        if (UNUSABLE.contains(texture))
            return false;
        CeleritasExtraGameOptions options = CeleritasExtraClientMod.options();
        String[] learned = options.renderSettings.chestMeshingTextures;
        String entry = texture.toString();
        if (Arrays.asList(learned).contains(entry))
            return true;
        if (!exists(texture)) {
            UNUSABLE.add(texture);
            return false;
        }
        String[] grown = Arrays.copyOf(learned, learned.length + 1);
        grown[learned.length] = entry;
        options.renderSettings.chestMeshingTextures = grown;
        options.saveChestMeshingTextures();
        LOGGER.info("Learned the chest texture {}; chests drawn with it join the terrain after the next resource reload",
            texture);
        return true;
    }

    /** A texture from the settings, or null when the entry is not one. */
    @Nullable
    static ResourceLocation parse(String entry) {
        String trimmed = entry.trim().toLowerCase(Locale.ROOT);
        int colon = trimmed.indexOf(':');
        if (colon <= 0 || colon == trimmed.length() - 1 || !trimmed.endsWith(PNG))
            return null;
        return new ResourceLocation(trimmed);
    }

    private static boolean exists(ResourceLocation texture) {
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(texture)) {
            return resource != null;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

}
