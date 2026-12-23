/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import javax.annotation.Nullable;

import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntityChestRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityEnderChestRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;

/**
 * Draws closed vanilla chests as part of the terrain instead of with their block entity renderers.
 * <p>
 * While a section is meshed, each closed chest is claimed: it leaves the section's block entity list and its
 * block is drawn with a baked model. While the lid moves, the chest stays with its renderer. A change between
 * the two rebuilds the section, and the mesh and the block entity list change together when it is uploaded.
 */
public final class ChestMeshing {

    /** The block the current thread is about to mesh, when its chest is claimed for the terrain. */
    private static final ThreadLocal<Claim> CLAIM = ThreadLocal.withInitial(Claim::new);
    /** Re-render on the main thread, like a block change near the player. */
    private static final int RERENDER_NOW = 8;

    private ChestMeshing() {}

    /** Only Celeritas's section meshing is hooked. */
    public static boolean isSupported() {
        return Support.SUPPORTED;
    }

    public static boolean isEnabled() {
        return isSupported() && CeleritasExtraClientMod.options().renderSettings.chestMeshing;
    }

    /**
     * Decides whether the block entity goes into the terrain, and remembers the answer for the block about to
     * be meshed on this thread.
     *
     * @param renderer the block entity's renderer, or null when it has none
     * @return true when the chest is meshed and must not be listed for its renderer
     */
    public static boolean claim(TileEntity tile, IBlockState state, @Nullable TileEntitySpecialRenderer<?> renderer) {
        boolean claimed = renderer != null && isEnabled() && ChestModels.isReady()
            && isVanillaChest(tile, state.getBlock(), renderer)
            && !((ChestMeshState) tile).celeritasExtra$isLidMoving();
        Claim claim = CLAIM.get();
        claim.active = claimed;
        claim.pos = tile.getPos().toLong();
        return claimed;
    }

    /** Whether the block at {@code pos}, being meshed on this thread, is a claimed chest. */
    public static boolean isClaimed(BlockPos pos) {
        Claim claim = CLAIM.get();
        return claim.active && claim.pos == pos.toLong();
    }

    /** Only vanilla chests drawn by the vanilla renderers look like the baked models. */
    static boolean isVanillaChest(TileEntity tile, Block block, TileEntitySpecialRenderer<?> renderer) {
        Class<?> type = tile.getClass();
        if (type == TileEntityChest.class)
            return (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST)
                && renderer.getClass() == TileEntityChestRenderer.class;
        if (type == TileEntityEnderChest.class)
            return block == Blocks.ENDER_CHEST && renderer.getClass() == TileEntityEnderChestRenderer.class;
        return false;
    }

    /** Whether the renderer still draws the lid open, in this tick or the frames up to the next one. */
    public static boolean isLidMoving(int playersUsing, float lidAngle, float prevLidAngle) {
        return playersUsing > 0 || lidAngle > 0.0F || prevLidAngle > 0.0F;
    }

    /**
     * Records whether a chest's lid moves. A change rebuilds the chest's section, which moves the chest between
     * the terrain and its renderer.
     */
    public static void setLidMoving(TileEntity tile, boolean moving) {
        if (!(tile instanceof ChestMeshState state) || state.celeritasExtra$isLidMoving() == moving)
            return;
        state.celeritasExtra$setLidMoving(moving);
        World world = tile.getWorld();
        if (world == null || !isEnabled())
            return;
        BlockPos pos = tile.getPos();
        IBlockState block = world.getBlockState(pos);
        Minecraft.getMinecraft().renderGlobal.notifyBlockUpdate(world, pos, block, block, RERENDER_NOW);
    }

    /** Mods are known before any chest or texture is loaded. */
    private static final class Support {

        static final boolean SUPPORTED = !Loader.isModLoaded("nothirium") && !Loader.isModLoaded("actinium");

    }

    /** A position rather than the block entity, so a worker thread never keeps a world alive. */
    private static final class Claim {

        boolean active;
        long pos;

    }

}
