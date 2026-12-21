/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.item.EntityPainting;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketEntityStatus;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;

/**
 * Builds the test scene on the server. The camera stands at the origin of a superflat plains world (surface y=4) and
 * looks east (+X), slightly up, so the sky, clouds, sun or moon, and the scene objects are all in view. South (+Z) is
 * on the right of the screen.
 */
final class Scenes {

    static final double CAMERA_X = 0.5, CAMERA_Y = 4.0, CAMERA_Z = 0.5;
    static final float CAMERA_YAW = -90.0F, CAMERA_PITCH = -12.0F;
    static final int FAKE_PLAYER_ID = -48151;
    static final BlockPos PISTON = new BlockPos(8, 4, -5);
    static final BlockPos PISTON_POWER = new BlockPos(8, 4, -6);
    static final BlockPos LAMP = new BlockPos(3, 4, -4);

    private Scenes() {}

    static EntityPlayerMP player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    static void rules(MinecraftServer server) {
        server.setDifficultyForAllWorlds(EnumDifficulty.PEACEFUL);
        for (WorldServer world : server.worlds) {
            world.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
            world.getGameRules().setOrCreateGameRule("doWeatherCycle", "false");
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
            world.getGameRules().setOrCreateGameRule("randomTickSpeed", "0");
            world.getGameRules().setOrCreateGameRule("doFireTick", "false");
        }
    }

    static void buildOverworld(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        // Item frame under the crosshair, with a renamed item so that its name tag shows.
        BlockPos crosshairWall = new BlockPos(5, 6, 0);
        world.setBlockState(crosshairWall, Blocks.STONE.getDefaultState());
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setStackDisplayName("Smoke Tag");
        frame(world, crosshairWall.west(), EnumFacing.WEST, sword);

        world.spawnEntity(new EntityArmorStand(world, 5.5, 4.0, 3.5));
        world.spawnEntity(new EntityArmorStand(world, 24.5, 4.0, 6.5));
        world.spawnEntity(new EntityArmorStand(world, 48.5, 4.0, 10.5));

        BlockPos paintingWall = new BlockPos(8, 5, -3);
        world.setBlockState(paintingWall, Blocks.STONE.getDefaultState());
        world.spawnEntity(new EntityPainting(world, paintingWall.west(), EnumFacing.WEST));

        for (int x = 9; x <= 11; x++) {
            for (int z = 3; z <= 5; z++) {
                world.setBlockState(new BlockPos(x, 3, z), Blocks.IRON_BLOCK.getDefaultState());
            }
        }
        world.setBlockState(new BlockPos(10, 4, 4), Blocks.BEACON.getDefaultState());

        world.setBlockState(new BlockPos(4, 4, -2), Blocks.ENCHANTING_TABLE.getDefaultState());
        sign(world, new BlockPos(7, 4, 1), 4, "Smoke");
        sign(world, new BlockPos(7, 4, 2), 12, "Back");
        world.setBlockState(PISTON, Blocks.STICKY_PISTON.getDefaultState().withProperty(BlockDirectional.FACING,
            EnumFacing.UP));
        world.setBlockState(new BlockPos(6, 4, -1), Blocks.CHEST.getDefaultState());
        world.setBlockState(new BlockPos(24, 4, -4), Blocks.CHEST.getDefaultState());
        world.setBlockState(new BlockPos(48, 4, -6), Blocks.CHEST.getDefaultState());

        // Item frames at increasing distances for the LOD range.
        for (int x : new int[]{16, 28, 44, 64}) {
            BlockPos wall = new BlockPos(x, 4, -2);
            world.setBlockState(wall, Blocks.STONE.getDefaultState());
            frame(world, wall.west(), EnumFacing.WEST, new ItemStack(Items.GOLDEN_APPLE));
        }
        // Frames facing away from the camera, one of them with a map, for the culling options.
        BlockPos backWall = new BlockPos(12, 4, 2);
        world.setBlockState(backWall, Blocks.STONE.getDefaultState());
        frame(world, backWall.east(), EnumFacing.EAST, ItemMap.setupNewMap(world, 0, 0, (byte) 0, true, true));
        BlockPos sideWall = new BlockPos(13, 5, -1);
        world.setBlockState(sideWall, Blocks.STONE.getDefaultState());
        frame(world, sideWall.north(), EnumFacing.NORTH, ItemMap.setupNewMap(world, 0, 0, (byte) 0, true, true));
    }

    private static void frame(WorldServer world, BlockPos pos, EnumFacing facing, ItemStack stack) {
        EntityItemFrame frame = new EntityItemFrame(world, pos, facing);
        frame.setDisplayedItem(stack);
        world.spawnEntity(frame);
    }

    private static void sign(WorldServer world, BlockPos pos, int rotation, String text) {
        IBlockState state = Blocks.STANDING_SIGN.getDefaultState().withProperty(BlockStandingSign.ROTATION, rotation);
        world.setBlockState(pos, state);
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntitySign) {
            ((TileEntitySign) tile).signText[1] = new TextComponentString(text);
            tile.markDirty();
            world.notifyBlockUpdate(pos, state, state, 3);
        }
    }

    static void camera(MinecraftServer server, double x, double y, double z, float yaw, float pitch) {
        EntityPlayerMP player = player(server);
        player.capabilities.isFlying = true;
        player.capabilities.allowFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(x, y, z, yaw, pitch);
    }

    static void overworldCamera(MinecraftServer server) {
        camera(server, CAMERA_X, CAMERA_Y, CAMERA_Z, CAMERA_YAW, CAMERA_PITCH);
    }

    static void time(MinecraftServer server, long time) {
        for (WorldServer world : server.worlds) {
            world.setWorldTime(time);
        }
    }

    static void rain(MinecraftServer server, boolean raining) {
        WorldInfo info = server.getWorld(0).getWorldInfo();
        info.setCleanWeatherTime(raining ? 0 : 1_000_000);
        info.setRainTime(raining ? 1_000_000 : 0);
        info.setRaining(raining);
        info.setThunderTime(0);
        info.setThundering(false);
    }

    static void reducedDebugInfo(MinecraftServer server, boolean reduced) {
        server.getWorld(0).getGameRules().setOrCreateGameRule("reducedDebugInfo", String.valueOf(reduced));
        EntityPlayerMP player = player(server);
        player.connection.sendPacket(new SPacketEntityStatus(player, (byte) (reduced ? 22 : 23)));
    }

    static void block(MinecraftServer server, BlockPos pos, IBlockState state) {
        server.getWorld(player(server).dimension).setBlockState(pos, state);
    }

    /** Moves the player to another dimension without portals and clears a room around the camera. */
    static void travel(MinecraftServer server, int dimension, double x, double y, double z) {
        EntityPlayerMP player = player(server);
        if (player.dimension != dimension) {
            player.changeDimension(dimension, (world, entity, yaw) -> entity.setLocationAndAngles(x, y, z, yaw,
                entity.rotationPitch));
        }
        WorldServer world = server.getWorld(dimension);
        if (dimension == -1) {
            // A long hall that ends in a glowstone wall 40 blocks away, so the thick nether fog is measurable.
            BlockPos origin = new BlockPos(x, y, z);
            for (BlockPos pos : BlockPos.getAllInBox(origin.add(-3, -1, -12), origin.add(41, 12, 12))) {
                IBlockState state = Blocks.AIR.getDefaultState();
                if (pos.getX() - origin.getX() == 40) {
                    state = Blocks.GLOWSTONE.getDefaultState();
                } else if (pos.getY() == origin.getY() - 1) {
                    state = (pos.getX() - origin.getX()) % 8 == 0 && pos.getZ() == origin.getZ()
                        ? Blocks.GLOWSTONE.getDefaultState()
                        : Blocks.NETHERRACK.getDefaultState();
                }
                world.setBlockState(pos, state, 2);
            }
        }
        if (dimension == 1) {
            world.getEntities(EntityDragon.class, dragon -> true).forEach(dragon -> dragon.setDead());
        }
        camera(server, x, y, z, CAMERA_YAW, dimension == 0 ? CAMERA_PITCH : 0.0F);
    }

    // Chests for the chest meshing check, south of the main scene. The camera looks east and down at two rows.
    static final double CHEST_CAMERA_X = 2.5, CHEST_CAMERA_Y = 6.0, CHEST_CAMERA_Z = 41.5;
    static final float CHEST_CAMERA_PITCH = 35.0F;
    /** The chests the check opens: an ender chest, a single chest, both halves of a double chest and a trapped chest. */
    static final BlockPos[] OPENED_CHESTS = {new BlockPos(5, 4, 38), new BlockPos(5, 4, 40), new BlockPos(5, 4, 42),
        new BlockPos(5, 4, 43), new BlockPos(5, 4, 45)};
    /** Every chest of the showcase: the opened row, then one single chest per facing and a double chest along X. */
    static final BlockPos[] SHOWCASE_CHESTS = {OPENED_CHESTS[0], OPENED_CHESTS[1], OPENED_CHESTS[2],
        OPENED_CHESTS[3], OPENED_CHESTS[4], new BlockPos(8, 4, 37), new BlockPos(8, 4, 39), new BlockPos(8, 4, 41),
        new BlockPos(8, 4, 43), new BlockPos(8, 4, 46), new BlockPos(9, 4, 46)};
    // A field of single chests for the frame rate comparison, well away from both cameras.
    static final int FIELD_X = 120, FIELD_Z = 40, FIELD_SIZE = 24, FIELD_LAYERS = 3;
    static final double FIELD_CAMERA_X = 112.5, FIELD_CAMERA_Y = 16.0, FIELD_CAMERA_Z = 64.5;
    static final float FIELD_CAMERA_PITCH = 35.0F;

    static void buildChests(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        world.setBlockState(OPENED_CHESTS[0], Blocks.ENDER_CHEST.getDefaultState()
            .withProperty(BlockEnderChest.FACING, EnumFacing.WEST));
        chest(world, OPENED_CHESTS[1], Blocks.CHEST, EnumFacing.WEST);
        chest(world, OPENED_CHESTS[2], Blocks.CHEST, EnumFacing.WEST);
        chest(world, OPENED_CHESTS[3], Blocks.CHEST, EnumFacing.WEST);
        chest(world, OPENED_CHESTS[4], Blocks.TRAPPED_CHEST, EnumFacing.WEST);
        EnumFacing[] facings = {EnumFacing.SOUTH, EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.WEST};
        for (int i = 0; i < facings.length; i++)
            chest(world, SHOWCASE_CHESTS[5 + i], Blocks.CHEST, facings[i]);
        chest(world, SHOWCASE_CHESTS[9], Blocks.CHEST, EnumFacing.NORTH);
        chest(world, SHOWCASE_CHESTS[10], Blocks.CHEST, EnumFacing.NORTH);
    }

    /** Single chests two blocks apart, so that none of them pair up, stacked in layers. */
    static void buildChestField(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        for (int layer = 0; layer < FIELD_LAYERS; layer++) {
            for (int x = 0; x < FIELD_SIZE; x++) {
                for (int z = 0; z < FIELD_SIZE; z++)
                    chest(world, new BlockPos(FIELD_X + x * 2, 4 + layer, FIELD_Z + z * 2), Blocks.CHEST,
                        EnumFacing.WEST);
            }
        }
    }

    static int chestFieldCount() {
        return FIELD_SIZE * FIELD_SIZE * FIELD_LAYERS;
    }

    private static void chest(WorldServer world, BlockPos pos, Block block, EnumFacing facing) {
        world.setBlockState(pos, block.getDefaultState().withProperty(BlockChest.FACING, facing));
    }

    /** Opens or closes the lids the way the server does when a player opens the inventory. */
    static void chestLids(MinecraftServer server, int players) {
        WorldServer world = server.getWorld(0);
        for (BlockPos pos : OPENED_CHESTS)
            world.addBlockEvent(pos, world.getBlockState(pos).getBlock(), 1, players);
    }

    static void chestCamera(MinecraftServer server) {
        camera(server, CHEST_CAMERA_X, CHEST_CAMERA_Y, CHEST_CAMERA_Z, CAMERA_YAW, CHEST_CAMERA_PITCH);
    }

    static void chestFieldCamera(MinecraftServer server) {
        camera(server, FIELD_CAMERA_X, FIELD_CAMERA_Y, FIELD_CAMERA_Z, CAMERA_YAW, FIELD_CAMERA_PITCH);
    }

    /** A client-side player so that the player name tag option has something to draw. */
    static void addFakePlayer() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityOtherPlayerMP fake = new EntityOtherPlayerMP(mc.world, new GameProfile(
            UUID.nameUUIDFromBytes("celx-smoke".getBytes()), "SmokeBot"));
        fake.setPositionAndRotation(9.5, 4.0, -1.5, 90.0F, 0.0F);
        fake.rotationYawHead = 90.0F;
        mc.world.addEntityToWorld(FAKE_PLAYER_ID, fake);
    }

}
