/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.util.Collections;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.tileentity.TileEntityChestRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

/**
 * Stand-ins for modded chests, for the modded chest meshing check. One has its own block entity and renderer with a
 * single chest model, like Iron Chests; one is a double chest from subclasses of the vanilla classes, like Quark;
 * and one also draws a label, which must keep it with its renderer.
 */
@Mod.EventBusSubscriber(modid = SmokeTestMod.MOD_ID)
public final class SmokeChests {

    /** The single chests, one per facing, then both halves of the double chest, then the labelled chest. */
    static final BlockPos[] CHESTS = {new BlockPos(11, 4, 37), new BlockPos(11, 4, 39), new BlockPos(11, 4, 41),
        new BlockPos(11, 4, 43), new BlockPos(11, 4, 46), new BlockPos(12, 4, 46), new BlockPos(11, 4, 49)};
    /** The chests the check opens: the first single chest and both halves of the double chest. */
    static final BlockPos[] OPENED = {CHESTS[0], CHESTS[4], CHESTS[5]};
    static final BlockPos LABELLED = CHESTS[6];
    /** The half of the double chest that draws nothing; the other half draws the whole chest. */
    static final BlockPos SECOND_HALF = CHESTS[5];

    static LidChestBlock lidChest;
    static LidChestBlock labelledChest;
    static DoubleChestBlock doubleChest;

    private SmokeChests() {}

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        lidChest = new LidChestBlock(false);
        lidChest.setRegistryName(SmokeTestMod.MOD_ID, "lid_chest");
        labelledChest = new LidChestBlock(true);
        labelledChest.setRegistryName(SmokeTestMod.MOD_ID, "labelled_chest");
        doubleChest = new DoubleChestBlock();
        doubleChest.setRegistryName(SmokeTestMod.MOD_ID, "double_chest");
        event.getRegistry().registerAll(lidChest, labelledChest, doubleChest);
        GameRegistry.registerTileEntity(LidChestTile.class, new ResourceLocation(SmokeTestMod.MOD_ID, "lid_chest"));
        GameRegistry.registerTileEntity(LabelledChestTile.class,
            new ResourceLocation(SmokeTestMod.MOD_ID, "labelled_chest"));
        GameRegistry.registerTileEntity(DoubleChestTile.class,
            new ResourceLocation(SmokeTestMod.MOD_ID, "double_chest"));
    }

    /** The blocks are drawn by their renderers alone, so they have no block models to load. */
    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        for (Block block : new Block[] {lidChest, labelledChest, doubleChest})
            ModelLoader.setCustomStateMapper(block,
                ignored -> Collections.<IBlockState, ModelResourceLocation>emptyMap());
    }

    static void bindRenderers() {
        ClientRegistry.bindTileEntitySpecialRenderer(LidChestTile.class,
            new LidChestRenderer<LidChestTile>(new ResourceLocation("textures/entity/chest/christmas.png"), false));
        ClientRegistry.bindTileEntitySpecialRenderer(LabelledChestTile.class,
            new LidChestRenderer<LabelledChestTile>(new ResourceLocation("textures/entity/chest/trapped.png"), true));
        // The vanilla renderer, bound to a block entity class of the mod's own.
        ClientRegistry.bindTileEntitySpecialRenderer(DoubleChestTile.class, new TileEntityChestRenderer());
    }

    static void build(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        EnumFacing[] facings = {EnumFacing.SOUTH, EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.WEST};
        for (int i = 0; i < facings.length; i++)
            world.setBlockState(CHESTS[i], lidChest.getDefaultState().withProperty(LidChestBlock.FACING, facings[i]));
        world.setBlockState(CHESTS[4], doubleChest.getDefaultState().withProperty(BlockChest.FACING,
            EnumFacing.NORTH));
        world.setBlockState(CHESTS[5], doubleChest.getDefaultState().withProperty(BlockChest.FACING,
            EnumFacing.NORTH));
        world.setBlockState(LABELLED, labelledChest.getDefaultState().withProperty(LidChestBlock.FACING,
            EnumFacing.WEST));
    }

    /** Opens or closes the lids the way the server does when a player opens the inventory. */
    static void lids(MinecraftServer server, int players) {
        WorldServer world = server.getWorld(0);
        for (BlockPos pos : OPENED)
            world.addBlockEvent(pos, world.getBlockState(pos).getBlock(), 1, players);
    }

    /** A chest block with its own block entity, drawn by a renderer. */
    static final class LidChestBlock extends BlockContainer {

        static final PropertyDirection FACING = BlockHorizontal.FACING;
        private static final AxisAlignedBB BOUNDS = new AxisAlignedBB(0.0625, 0.0, 0.0625, 0.9375, 0.875, 0.9375);

        private final boolean labelled;

        LidChestBlock(boolean labelled) {
            super(Material.WOOD);
            this.labelled = labelled;
            setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
        }

        @Override
        public TileEntity createNewTileEntity(World world, int meta) {
            return labelled ? new LabelledChestTile() : new LidChestTile();
        }

        @Override
        public EnumBlockRenderType getRenderType(IBlockState state) {
            return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public boolean isOpaqueCube(IBlockState state) {
            return false;
        }

        @Override
        public boolean isFullCube(IBlockState state) {
            return false;
        }

        @Override
        public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return BOUNDS;
        }

        @Override
        protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, FACING);
        }

        @Override
        public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta));
        }

        @Override
        public int getMetaFromState(IBlockState state) {
            return state.getValue(FACING).getHorizontalIndex();
        }

    }

    /** A block entity with a lid of its own, which opens on block event 1 like a chest's. */
    public static class LidChestTile extends TileEntity implements ITickable {

        float lidAngle;
        float prevLidAngle;
        int numPlayersUsing;

        @Override
        public boolean receiveClientEvent(int id, int type) {
            if (id == 1) {
                numPlayersUsing = type;
                return true;
            }
            return super.receiveClientEvent(id, type);
        }

        @Override
        public void update() {
            prevLidAngle = lidAngle;
            if (numPlayersUsing > 0)
                lidAngle = Math.min(1.0F, lidAngle + 0.1F);
            else
                lidAngle = Math.max(0.0F, lidAngle - 0.1F);
        }

        EnumFacing facing() {
            IBlockState state = world == null ? null : world.getBlockState(pos);
            return state != null && state.getBlock() instanceof LidChestBlock ? state.getValue(LidChestBlock.FACING)
                : EnumFacing.SOUTH;
        }

    }

    public static final class LabelledChestTile extends LidChestTile {
    }

    /** A double chest from subclasses of the vanilla chest classes. */
    static final class DoubleChestBlock extends BlockChest {

        DoubleChestBlock() {
            super(BlockChest.Type.BASIC);
        }

        @Override
        public TileEntity createNewTileEntity(World world, int meta) {
            return new DoubleChestTile();
        }

    }

    public static final class DoubleChestTile extends TileEntityChest {
    }

    /** Draws a single chest model the way chest mods do, and a label when asked to. */
    static final class LidChestRenderer<T extends LidChestTile> extends TileEntitySpecialRenderer<T> {

        private final ModelChest model = new ModelChest();
        private final ResourceLocation texture;
        private final boolean labelled;

        LidChestRenderer(ResourceLocation texture, boolean labelled) {
            this.texture = texture;
            this.labelled = labelled;
        }

        @Override
        public void render(T tile, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
            bindTexture(texture);
            GlStateManager.pushMatrix();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.translate((float) x, (float) y + 1.0F, (float) z + 1.0F);
            GlStateManager.scale(1.0F, -1.0F, -1.0F);
            GlStateManager.translate(0.5F, 0.5F, 0.5F);
            GlStateManager.rotate(yaw(tile.facing()), 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(-0.5F, -0.5F, -0.5F);
            float lid = 1.0F - (tile.prevLidAngle + (tile.lidAngle - tile.prevLidAngle) * partialTicks);
            lid = 1.0F - lid * lid * lid;
            model.chestLid.rotateAngleX = -(lid * (float) Math.PI / 2.0F);
            model.renderAll();
            GlStateManager.popMatrix();
            if (labelled) {
                GlStateManager.pushMatrix();
                GlStateManager.translate((float) x + 0.5F, (float) y + 1.3F, (float) z + 0.5F);
                GlStateManager.scale(-0.025F, -0.025F, 0.025F);
                getFontRenderer().drawString("label", -10, 0, 0xFFFFFF);
                GlStateManager.popMatrix();
            }
        }

        private static float yaw(EnumFacing facing) {
            switch (facing) {
                case NORTH:
                    return 180.0F;
                case WEST:
                    return 90.0F;
                case EAST:
                    return -90.0F;
                default:
                    return 0.0F;
            }
        }

    }

}
