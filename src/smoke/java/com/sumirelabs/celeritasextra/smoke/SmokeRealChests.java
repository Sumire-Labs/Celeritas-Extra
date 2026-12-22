/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.lang.reflect.InvocationTargetException;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * Real modded chests for the chest meshing check, placed when the run loads Iron Chests and Lootr
 * ({@code -PsmokeMods}). The harness reaches them by registry name and reflection, so it compiles without them.
 */
final class SmokeRealChests {

    static final double CAMERA_Z = 64.5;

    /** Every Iron Chests type, in the order of {@link #IRON}. */
    static final String[] IRON_TYPES = {"iron", "gold", "diamond", "copper", "silver", "crystal", "obsidian",
        "dirtchest9000"};
    static final BlockPos[] IRON = {new BlockPos(9, 4, 61), new BlockPos(9, 4, 63), new BlockPos(9, 4, 65),
        new BlockPos(9, 4, 67), new BlockPos(12, 4, 61), new BlockPos(12, 4, 63), new BlockPos(12, 4, 65),
        new BlockPos(12, 4, 67)};
    /** The crystal chest draws its items and turns face culling off, so it must stay with its renderer. */
    static final BlockPos CRYSTAL = IRON[5];

    static final String[] LOOTR_BLOCKS = {"lootr_chest", "lootr_trapped_chest", "lootr_chest", "lootr_chest"};
    static final BlockPos[] LOOTR = {new BlockPos(6, 4, 61), new BlockPos(6, 4, 63), new BlockPos(6, 4, 65),
        new BlockPos(6, 4, 67)};
    /** The Lootr chest the check marks as looted by the player, which Lootr then draws with another texture. */
    static final BlockPos LOOTED = LOOTR[2];

    /** The chests the check opens. */
    static final BlockPos[] OPENED = {IRON[0], LOOTR[0]};
    static final BlockPos[] ALL = {IRON[0], IRON[1], IRON[2], IRON[3], IRON[4], IRON[5], IRON[6], IRON[7], LOOTR[0],
        LOOTR[1], LOOTR[2], LOOTR[3]};

    private static final EnumFacing[] FACINGS = {EnumFacing.SOUTH, EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.WEST};

    private SmokeRealChests() {}

    static boolean present() {
        return Loader.isModLoaded("ironchest") && Loader.isModLoaded("lootr");
    }

    static void build(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        Block iron = block("ironchest:iron_chest");
        for (int i = 0; i < IRON.length; i++) {
            world.setBlockState(IRON[i], withValue(iron.getDefaultState(), "variant", IRON_TYPES[i]));
            // Iron Chests keeps the facing in its block entity, which sends it with the block change.
            invoke(world.getTileEntity(IRON[i]), "setFacing", EnumFacing.class, FACINGS[i % FACINGS.length]);
        }
        for (int i = 0; i < LOOTR.length; i++)
            world.setBlockState(LOOTR[i], block("lootr:" + LOOTR_BLOCKS[i]).getDefaultState()
                .withProperty(BlockChest.FACING, FACINGS[(i + 3) % FACINGS.length]));
    }

    static void camera(MinecraftServer server) {
        Scenes.camera(server, Scenes.CHEST_CAMERA_X, Scenes.CHEST_CAMERA_Y, CAMERA_Z, Scenes.CAMERA_YAW,
            Scenes.CHEST_CAMERA_PITCH);
    }

    /**
     * Opens the chests in {@link #OPENED}. Iron Chests opens the lid only on the client of the player who opens the
     * inventory: its block entity never passes the lid event on from the server. So the player opens that chest's
     * inventory, while Lootr gets the lid event its server sends to every client.
     */
    static void open(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        IBlockState iron = world.getBlockState(IRON[0]);
        iron.getBlock().onBlockActivated(world, IRON[0], iron, Scenes.player(server), EnumHand.MAIN_HAND,
            EnumFacing.UP, 0.5F, 1.0F, 0.5F);
        world.addBlockEvent(LOOTR[0], world.getBlockState(LOOTR[0]).getBlock(), 1, 1);
    }

    /** Closes the inventory {@link #open} opened on the client and the Lootr chest's lid on the server. */
    static void closeOnClient() {
        Minecraft.getMinecraft().player.closeScreen();
    }

    static void closeOnServer(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        world.addBlockEvent(LOOTR[0], world.getBlockState(LOOTR[0]).getBlock(), 1, 0);
    }

    /** Marks {@link #LOOTED} as looted by the player, the way Lootr does when the player closes its inventory. */
    static void loot(MinecraftServer server) {
        TileEntity tile = server.getWorld(0).getTileEntity(LOOTED);
        UUID player = server.getPlayerList().getPlayers().get(0).getUniqueID();
        try {
            @SuppressWarnings("unchecked")
            Set<UUID> openers = (Set<UUID>) tile.getClass().getField("openers").get(tile);
            openers.add(player);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Lootr's chest has no openers", exception);
        }
        tile.markDirty();
        invoke(tile, "updatePacketViaState", null, null);
    }

    private static Block block(String name) {
        ResourceLocation id = new ResourceLocation(name);
        if (!ForgeRegistries.BLOCKS.containsKey(id))
            throw new IllegalStateException("No block " + name);
        return ForgeRegistries.BLOCKS.getValue(id);
    }

    private static IBlockState withValue(IBlockState state, String name, String value) {
        for (IProperty<?> property : state.getPropertyKeys())
            if (property.getName().equals(name))
                return withValue(state, property, value);
        throw new IllegalStateException("No property " + name + " on " + state);
    }

    private static <T extends Comparable<T>> IBlockState withValue(IBlockState state, IProperty<T> property,
        String value) {
        for (T allowed : property.getAllowedValues())
            if (property.getName(allowed).equals(value))
                return state.withProperty(property, allowed);
        throw new IllegalStateException("No value " + value + " of " + property);
    }

    private static void invoke(TileEntity tile, String method, Class<?> parameter, Object argument) {
        try {
            if (parameter == null)
                tile.getClass().getMethod(method).invoke(tile);
            else
                tile.getClass().getMethod(method, parameter).invoke(tile, argument);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException exception) {
            throw new IllegalStateException("Cannot call " + method + " on " + tile, exception);
        }
    }
}
