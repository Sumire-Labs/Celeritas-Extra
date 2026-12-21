/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.nio.FloatBuffer;

import javax.annotation.Nullable;

import org.lwjgl.opengl.GL11;

import net.minecraft.client.model.ModelChest;
import net.minecraft.client.model.ModelLargeChest;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/**
 * Watches a block entity renderer draw once, to learn whether its chest can be drawn as terrain.
 * <p>
 * A recording covers one call of a renderer. It notes the texture bound, where the chest model was drawn relative
 * to the block, whether the lid was shut and whether the drawing state was plain, and it notices anything drawn
 * besides the chest model. Everything here runs on the main thread, and only while a renderer is recorded.
 */
public final class ChestRecorder {

    /** A lid turned less than this, in radians, is shut. */
    private static final float CLOSED = 1.0E-6F;
    /** A colour channel at least this bright is untinted. */
    private static final float WHITE = 0.999F;
    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);

    private static boolean recording;
    @Nullable private static TileEntity tile;
    @Nullable private static Class<?> rendererType;
    private static double x;
    private static double y;
    private static double z;
    private static float[] start = new float[16];
    private static float lightX;
    private static float lightY;
    /** How deep in chest model calls the renderer is; drawing at depth 0 is not the chest. */
    private static int depth;
    private static int models;
    private static boolean tainted;
    @Nullable private static String problem;
    @Nullable private static ResourceLocation texture;
    @Nullable private static ModelChest model;
    @Nullable private static ResourceLocation modelTexture;
    @Nullable private static float[] pose;
    private static boolean closed;

    /** The block entity drawn unseen to check its mesh, and what it drew. */
    @Nullable private static TileEntity probing;
    @Nullable private static ChestObservation probed;

    // The drawing state as GlStateManager last set it, which is what it skips repeated calls against.
    private static boolean blend;
    private static boolean cull;
    private static float red = 1.0F;
    private static float green = 1.0F;
    private static float blue = 1.0F;
    private static float alpha = 1.0F;

    private ChestRecorder() {}

    /**
     * Starts recording a renderer call, if the block entity is one to record.
     *
     * @return whether a recording started; if so, {@link #end()} must follow the call
     */
    public static boolean begin(TileEntity tile, TileEntitySpecialRenderer<?> renderer, double x, double y,
        double z, int destroyStage) {
        if (recording || destroyStage >= 0)
            return false;
        if (probing != null ? probing != tile : !ModdedChests.wantsRecording(tile, renderer))
            return false;
        recording = true;
        ChestRecorder.tile = tile;
        rendererType = renderer.getClass();
        ChestRecorder.x = x;
        ChestRecorder.y = y;
        ChestRecorder.z = z;
        start = modelView();
        lightX = OpenGlHelper.lastBrightnessX;
        lightY = OpenGlHelper.lastBrightnessY;
        depth = 0;
        models = 0;
        tainted = false;
        problem = null;
        texture = null;
        model = null;
        modelTexture = null;
        pose = null;
        closed = false;
        return true;
    }

    /** Ends the recording {@link #begin} started. */
    public static void end() {
        if (!recording)
            return;
        recording = false;
        ChestObservation observation = observation();
        TileEntity seen = tile;
        Class<?> type = rendererType;
        boolean drewChest = models > 0;
        tile = null;
        rendererType = null;
        model = null;
        if (probing != null) {
            probed = observation;
            return;
        }
        if (seen != null && type != null)
            ModdedChests.observed(seen, type, observation, drewChest);
    }

    private static ChestObservation observation() {
        if (tainted)
            return ChestObservation.rejected("draws more than a chest model");
        if (problem != null)
            return ChestObservation.rejected(problem);
        if (models == 0 || model == null || modelTexture == null || pose == null)
            return ChestObservation.empty();
        return ChestObservation.chest(model, modelTexture, pose, closed);
    }

    /** {@code TextureManager#bindTexture}. */
    public static void onBindTexture(ResourceLocation location) {
        if (recording && depth == 0)
            texture = location;
    }

    /** The start of {@code ModelChest#renderAll}. */
    public static void onModelStart(ModelChest chest) {
        if (!recording || depth++ > 0)
            return;
        if (++models > 1) {
            fail("draws more than one chest model");
            return;
        }
        Class<?> type = chest.getClass();
        if (type != ModelChest.class && type != ModelLargeChest.class) {
            fail("draws a chest model of its own, " + type.getName());
            return;
        }
        if (texture == null) {
            fail("binds no texture");
            return;
        }
        if (blend) {
            fail("blends the chest");
            return;
        }
        if (!cull) {
            fail("draws the chest without face culling");
            return;
        }
        if (red < WHITE || green < WHITE || blue < WHITE) {
            fail("tints the chest");
            return;
        }
        if (OpenGlHelper.lastBrightnessX != lightX || OpenGlHelper.lastBrightnessY != lightY) {
            fail("lights the chest itself");
            return;
        }
        float[] posed = ChestPoses.relative(start, modelView(), x, y, z);
        if (posed == null || !ChestPoses.isGridAligned(posed)) {
            fail("turns the chest off the block grid");
            return;
        }
        model = chest;
        modelTexture = texture;
        pose = posed;
        closed = Math.abs(chest.chestLid.rotateAngleX) < CLOSED;
    }

    /** The end of {@code ModelChest#renderAll}. */
    public static void onModelEnd() {
        if (recording && depth > 0)
            depth--;
    }

    /** Anything drawn through GlStateManager. */
    public static void onDraw() {
        if (recording && depth == 0)
            tainted = true;
    }

    public static void onBlend(boolean enabled) {
        blend = enabled;
    }

    public static void onCull(boolean enabled) {
        cull = enabled;
    }

    public static void onColour(float r, float g, float b, float a) {
        red = r;
        green = g;
        blue = b;
        alpha = a;
    }

    private static void fail(String reason) {
        if (problem == null)
            problem = reason;
    }

    /**
     * Has the block entity's renderer draw it where nothing shows, and returns what it drew. The renderer is given
     * the drawing state of the block entity pass, so it draws as it would there.
     *
     * @return the recording, or null when the renderer did not draw
     */
    @Nullable
    static ChestObservation probe(TileEntity tile, float partialTicks) {
        TileEntityRendererDispatcher dispatcher = TileEntityRendererDispatcher.instance;
        if (recording || dispatcher.getRenderer(tile) == null)
            return null;
        BlockPos pos = tile.getPos();
        double px = pos.getX() - TileEntityRendererDispatcher.staticPlayerX;
        double py = pos.getY() - TileEntityRendererDispatcher.staticPlayerY;
        double pz = pos.getZ() - TileEntityRendererDispatcher.staticPlayerZ;
        boolean blendWas = blend;
        boolean cullWas = cull;
        float r = red;
        float g = green;
        float b = blue;
        float a = alpha;
        GlStateManager.colorMask(false, false, false, false);
        GlStateManager.depthMask(false);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        probing = tile;
        probed = null;
        try {
            dispatcher.render(tile, px, py, pz, partialTicks, -1, 1.0F);
        } finally {
            probing = null;
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.depthMask(true);
            if (blendWas)
                GlStateManager.enableBlend();
            else
                GlStateManager.disableBlend();
            if (cullWas)
                GlStateManager.enableCull();
            else
                GlStateManager.disableCull();
            GlStateManager.color(r, g, b, a);
        }
        ChestObservation seen = probed;
        probed = null;
        return seen;
    }

    private static float[] modelView() {
        MATRIX.clear();
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        float[] matrix = new float[16];
        MATRIX.get(matrix);
        return matrix;
    }

}
