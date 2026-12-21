/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.util.List;
import java.util.function.Function;

import javax.annotation.Nullable;

import com.sumirelabs.celeritasextra.mixin.chest_meshing.ModelBoxAccess;
import com.sumirelabs.celeritasextra.mixin.chest_meshing.TileEntityChestRendererAccess;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.model.ModelLargeChest;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * The baked models of closed chests, for every texture, direction and half.
 * <p>
 * The chest textures are added to the block atlas, and the models are rebuilt whenever the models are baked.
 */
@Mod.EventBusSubscriber(Side.CLIENT)
public final class ChestModels {

    /** The textures the chest renderers draw with. */
    enum Texture {

        NORMAL("normal"),
        TRAPPED("trapped"),
        CHRISTMAS("christmas"),
        ENDER("ender"),
        NORMAL_DOUBLE("normal_double"),
        TRAPPED_DOUBLE("trapped_double"),
        CHRISTMAS_DOUBLE("christmas_double");

        final ResourceLocation sprite;

        Texture(String name) {
            this.sprite = new ResourceLocation("minecraft", "entity/chest/" + name);
        }

        boolean isDouble() {
            return this.ordinal() >= NORMAL_DOUBLE.ordinal();
        }

    }

    private static final int FACINGS = EnumFacing.HORIZONTALS.length;
    private static final int PARTS = ChestGeometry.Part.values().length;

    @Nullable private static volatile Baked baked;

    private ChestModels() {}

    @SubscribeEvent
    public static void onTextureStitch(TextureStitchEvent.Pre event) {
        if (!ChestMeshing.isSupported())
            return;
        // The atlas rejects the wide double chest textures, so every chest texture loads through its own sprite.
        for (Texture texture : Texture.values())
            event.getMap().setTextureEntry(new ChestSprite(texture.sprite));
    }

    @SubscribeEvent
    public static void onModelBake(ModelBakeEvent event) {
        baked = ChestMeshing.isSupported() ? Baked.bake(Minecraft.getMinecraft().getTextureMapBlocks()) : null;
    }

    /** Whether the models are ready, which they are once the chest textures are in the atlas. */
    public static boolean isReady() {
        return baked != null;
    }

    /**
     * The model of the closed chest at {@code pos}, with the half of a double chest worked out from the blocks
     * beside it.
     */
    @Nullable
    public static IBakedModel model(IBlockState state, BlockPos pos, IBlockAccess world) {
        Baked models = baked;
        if (models == null)
            return null;
        Block block = state.getBlock();
        EnumFacing facing = state.getValue(BlockHorizontal.FACING);
        if (block == Blocks.ENDER_CHEST)
            return models.get(Texture.ENDER, facing, ChestGeometry.Part.SINGLE);
        if (!(block instanceof BlockChest chest))
            return null;
        // A double chest runs across its facing; the renderer draws it from the half at the lower X or Z.
        EnumFacing lower = facing.getAxis() == EnumFacing.Axis.Z ? EnumFacing.WEST : EnumFacing.NORTH;
        ChestGeometry.Part part = part(isSameChest(world, pos.offset(lower), chest),
            isSameChest(world, pos.offset(lower.getOpposite()), chest));
        return models.get(texture(chest.chestType, models.christmas, part != ChestGeometry.Part.SINGLE), facing,
            part);
    }

    /** The half a chest draws, from whether the same kind of chest stands beside it along its row. */
    static ChestGeometry.Part part(boolean chestAtLower, boolean chestAtHigher) {
        if (chestAtLower)
            return ChestGeometry.Part.SECOND;
        return chestAtHigher ? ChestGeometry.Part.FIRST : ChestGeometry.Part.SINGLE;
    }

    /** The texture the chest renderer picks; its Christmas textures replace both chest kinds. */
    static Texture texture(BlockChest.Type type, boolean christmas, boolean isDouble) {
        if (christmas)
            return isDouble ? Texture.CHRISTMAS_DOUBLE : Texture.CHRISTMAS;
        if (type == BlockChest.Type.TRAP)
            return isDouble ? Texture.TRAPPED_DOUBLE : Texture.TRAPPED;
        return isDouble ? Texture.NORMAL_DOUBLE : Texture.NORMAL;
    }

    /** The same test as {@link TileEntityChest#checkForAdjacentChests()} uses to join a double chest. */
    private static boolean isSameChest(IBlockAccess world, BlockPos pos, BlockChest chest) {
        Block block = world.getBlockState(pos).getBlock();
        return block instanceof BlockChest other && other.chestType == chest.chestType;
    }

    /** The quads of a model box, which the box keeps private. */
    static TexturedQuad[] quadsOf(ModelBox box) {
        return ((ModelBoxAccess) box).celeritasExtra$quadList();
    }

    private static final class Baked {

        private final IBakedModel[] models;
        private final boolean christmas;

        private Baked(IBakedModel[] models, boolean christmas) {
            this.models = models;
            this.christmas = christmas;
        }

        @Nullable
        static Baked bake(TextureMap atlas) {
            TextureAtlasSprite[] sprites = new TextureAtlasSprite[Texture.values().length];
            for (Texture texture : Texture.values()) {
                TextureAtlasSprite sprite = atlas.getAtlasSprite(texture.sprite.toString());
                if (sprite == atlas.getMissingSprite())
                    return null;
                sprites[texture.ordinal()] = sprite;
            }
            Function<ModelBox, TexturedQuad[]> boxQuads = ChestModels::quadsOf;
            ModelChest single = new ModelChest();
            ModelChest large = new ModelLargeChest();
            IBakedModel[] models = new IBakedModel[Texture.values().length * FACINGS * PARTS];
            for (EnumFacing facing : EnumFacing.HORIZONTALS) {
                for (ChestGeometry.Part part : ChestGeometry.Part.values()) {
                    boolean isDouble = part != ChestGeometry.Part.SINGLE;
                    List<ChestGeometry.Quad> quads = ChestGeometry.build(isDouble ? large : single, facing, part,
                        boxQuads);
                    for (Texture texture : Texture.values()) {
                        if (texture.isDouble() == isDouble)
                            models[index(texture, facing, part)] = new ChestBakedModel(quads,
                                sprites[texture.ordinal()]);
                    }
                }
            }
            return new Baked(models, isChristmas());
        }

        IBakedModel get(Texture texture, EnumFacing facing, ChestGeometry.Part part) {
            return models[index(texture, facing, part)];
        }

        private static int index(Texture texture, EnumFacing facing, ChestGeometry.Part part) {
            return (texture.ordinal() * FACINGS + facing.getHorizontalIndex()) * PARTS + part.ordinal();
        }

        /** The chest renderer settles on its Christmas textures once, when it is created. */
        private static boolean isChristmas() {
            return TileEntityRendererDispatcher.instance.getRenderer(TileEntityChest.class)
                instanceof TileEntityChestRendererAccess renderer && renderer.celeritasExtra$isChristmas();
        }

    }

}
