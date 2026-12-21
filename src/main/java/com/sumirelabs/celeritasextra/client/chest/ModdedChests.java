/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Draws modded chests as part of the terrain, by watching how their renderers draw them.
 * <p>
 * A renderer that draws one vanilla chest model with one texture, in plain drawing state and on the block grid, is
 * recorded once a tick. When a few recordings in a row agree and the lid is shut, the chest is meshed with the
 * recorded texture and pose, and it leaves its section's block entity list. A block event, block entity data or a
 * change of a block beside it takes the chest back to its renderer, and a few meshed chests a frame are drawn unseen
 * to catch changes that come without either.
 * <p>
 * A texture has to be in the block atlas before a chest can be meshed with it. A texture seen for the first time is
 * learned and kept in the settings, and the atlas takes it in at the next resource reload.
 */
@Mod.EventBusSubscriber(Side.CLIENT)
public final class ModdedChests {

    private static final Logger LOGGER = LogManager.getLogger("Celeritas Extra");
    /** Matching recordings, one a tick, before a chest is meshed. */
    static final int STEADY_RECORDINGS = 3;
    /** Recordings further apart than this many ticks do not follow on. */
    private static final int MAX_GAP_TICKS = 20;
    /** A block entity the terrain cannot show is recorded again after this many ticks. */
    private static final int RETRY_TICKS = 100;
    /** Renderer calls recorded a frame; each reads OpenGL's matrices, which can wait on the driver. */
    private static final int RECORDINGS_PER_FRAME = 48;
    /** Meshed chests drawn unseen a frame. */
    private static final int PROBES_PER_FRAME = 2;
    /** Recordings without a chest model after which a renderer is no longer recorded. */
    private static final int MAX_STRIKES = 4;
    /** Re-render on the main thread, like a block change near the player. */
    private static final int RERENDER_NOW = 8;
    private static final BlockRenderLayer[] OPAQUE_LAYERS = {BlockRenderLayer.SOLID,
        BlockRenderLayer.CUTOUT_MIPPED, BlockRenderLayer.CUTOUT};

    private static volatile int generation;
    /** Block entity classes whose renderers draw chests, read by meshing threads. */
    private static final Set<Class<?>> CHEST_TYPES = ConcurrentHashMap.newKeySet();
    private static final Set<Class<?>> CHEST_RENDERERS = new HashSet<>();
    private static final Map<Class<?>, Integer> STRIKES = new HashMap<>();
    /** The meshed block entities, in the order they are probed. */
    private static final List<TileEntity> MESHED = new ArrayList<>();
    /** The block a meshing thread is about to mesh, with the mesh it claimed. */
    private static final ThreadLocal<Claim> CLAIM = ThreadLocal.withInitial(Claim::new);
    private static int probeCursor;
    private static int probes;
    private static int probeChanges;
    private static long tick;
    private static int budget;
    private static boolean wasEnabled;

    private ModdedChests() {}

    public static boolean isEnabled() {
        return ChestMeshing.isEnabled() && CeleritasExtraClientMod.options().renderSettings.moddedChestMeshing;
    }

    // Main thread: recording and meshing.

    /** Whether to record this call of the block entity's renderer. */
    static boolean wantsRecording(TileEntity tile, TileEntitySpecialRenderer<?> renderer) {
        if (budget <= 0 || !isEnabled())
            return false;
        Integer strikes = STRIKES.get(renderer.getClass());
        if (strikes != null && strikes >= MAX_STRIKES)
            return false;
        World world = tile.getWorld();
        if (world == null || world != Minecraft.getMinecraft().world || tile.isInvalid())
            return false;
        ChestRecordHolder holder = (ChestRecordHolder) tile;
        ChestMesh mesh = holder.celeritasExtra$chestMesh();
        if (mesh != null) {
            // A chest still drawn by its renderer after it was meshed waits for its section to be rebuilt.
            if (mesh.generation == generation)
                return false;
            holder.celeritasExtra$setChestMesh(null);
        }
        ChestTrack track = holder.celeritasExtra$chestTrack();
        if (track != null && (track.lastTick == tick || track.nextTick > tick))
            return false;
        if (ChestMeshing.isVanillaChest(tile, tile.getBlockType(), renderer)
            || CeleritasExtraClientMod.options().renderSettings.isChestMeshingExcluded(tile.getClass()))
            return false;
        // Item renderers and previews draw block entities that are not in the world.
        if (existingTile(world, tile.getPos()) != tile)
            return false;
        budget--;
        return true;
    }

    /** Takes in a recording of the block entity's renderer. */
    static void observed(TileEntity tile, Class<?> rendererType, ChestObservation observation, boolean drewChest) {
        if (drewChest) {
            CHEST_RENDERERS.add(rendererType);
            STRIKES.remove(rendererType);
            CHEST_TYPES.add(tile.getClass());
        } else if (observation.kind() == ChestObservation.Kind.REJECTED && !CHEST_RENDERERS.contains(rendererType)) {
            STRIKES.merge(rendererType, 1, Integer::sum);
        }
        ChestRecordHolder holder = (ChestRecordHolder) tile;
        ChestTrack track = holder.celeritasExtra$chestTrack();
        if (track == null)
            holder.celeritasExtra$setChestTrack(track = new ChestTrack());
        boolean useless = observation.kind() == ChestObservation.Kind.REJECTED
            || observation.kind() == ChestObservation.Kind.EMPTY && !CHEST_TYPES.contains(tile.getClass());
        if (useless) {
            track.restart(tick + RETRY_TICKS);
            track.lastTick = tick;
            return;
        }
        if (observation.sameAs(track.last) && tick - track.lastTick <= MAX_GAP_TICKS) {
            track.count++;
        } else {
            track.last = observation;
            track.count = 1;
        }
        track.lastTick = tick;
        if (track.count < STEADY_RECORDINGS || observation.kind() == ChestObservation.Kind.CHEST
            && !observation.closed())
            return;
        String problem = mesh(tile, observation);
        if (problem != null) {
            LOGGER.debug("Leaving {} at {} with its renderer: it {}", tile.getClass().getName(), tile.getPos(),
                problem);
            track.restart(tick + RETRY_TICKS);
        }
    }

    /**
     * Meshes the block entity as recorded.
     *
     * @return why it cannot be meshed, or null when it is
     */
    @Nullable
    private static String mesh(TileEntity tile, ChestObservation observation) {
        World world = tile.getWorld();
        BlockPos pos = tile.getPos();
        if (observation.kind() == ChestObservation.Kind.EMPTY) {
            // The other half of a double chest, which the first half draws.
            if (!hasPartner(world, pos, tile.getClass()))
                return "draws nothing and stands alone";
            accept(tile, new ChestMesh(generation, observation, null, Map.of()));
            return null;
        }
        IBlockState state = world.getBlockState(pos);
        if (state.getRenderType() == EnumBlockRenderType.LIQUID)
            return "is drawn as a liquid";
        BlockRenderLayer layer = opaqueLayer(state);
        if (layer == null)
            return "is never drawn in an opaque layer";
        ChestSprite sprite = ChestTextures.sprite(observation.texture());
        if (sprite == null) {
            return ChestTextures.learn(observation.texture()) ? "has a texture the block atlas takes in next reload"
                : "has a texture the block atlas cannot take";
        }
        List<ChestGeometry.Quad> quads = closedQuads(observation.model(), observation.pose());
        for (ChestGeometry.Quad quad : quads) {
            if (!isOpaque(sprite, quad))
                return "has see-through parts";
        }
        Map<ChestGeometry.Cell, List<ChestGeometry.Quad>> cells = ChestGeometry.cut(quads);
        if (cells == null)
            return "reaches past its block and the blocks beside it";
        Map<ChestGeometry.Cell, IBakedModel> models = new HashMap<>();
        for (Map.Entry<ChestGeometry.Cell, List<ChestGeometry.Quad>> cell : cells.entrySet()) {
            ChestGeometry.Cell offset = cell.getKey();
            if (!offset.equals(ChestGeometry.Cell.OWN)) {
                BlockPos other = pos.add(offset.dx(), 0, offset.dz());
                TileEntity partner = existingTile(world, other);
                if (partner == null || partner.getClass() != tile.getClass())
                    return "reaches into a block that is not the same chest";
                IBlockState otherState = world.getBlockState(other);
                if (!otherState.getBlock().canRenderInLayer(otherState, layer))
                    return "reaches into a block drawn in another layer";
            }
            models.put(offset, new ChestBakedModel(cell.getValue(), sprite));
        }
        accept(tile, new ChestMesh(generation, observation, layer, models));
        return null;
    }

    /** The quads of the recorded model with its lid shut, whatever it was left at since. */
    private static List<ChestGeometry.Quad> closedQuads(ModelChest model, float[] pose) {
        float lid = model.chestLid.rotateAngleX;
        float knob = model.chestKnob.rotateAngleX;
        model.chestLid.rotateAngleX = 0.0F;
        model.chestKnob.rotateAngleX = 0.0F;
        try {
            return ChestGeometry.posed(model, pose, ChestModels::quadsOf);
        } finally {
            model.chestLid.rotateAngleX = lid;
            model.chestKnob.rotateAngleX = knob;
        }
    }

    private static boolean isOpaque(ChestSprite sprite, ChestGeometry.Quad quad) {
        float minU = Float.MAX_VALUE;
        float minV = Float.MAX_VALUE;
        float maxU = -Float.MAX_VALUE;
        float maxV = -Float.MAX_VALUE;
        for (ChestGeometry.Vertex vertex : quad.vertices()) {
            minU = Math.min(minU, vertex.u());
            minV = Math.min(minV, vertex.v());
            maxU = Math.max(maxU, vertex.u());
            maxV = Math.max(maxV, vertex.v());
        }
        return sprite.isOpaque(minU, minV, maxU, maxV);
    }

    /** The first opaque layer the block is drawn in, which the chest joins. */
    @Nullable
    private static BlockRenderLayer opaqueLayer(IBlockState state) {
        Block block = state.getBlock();
        for (BlockRenderLayer layer : OPAQUE_LAYERS) {
            if (block.canRenderInLayer(state, layer))
                return layer;
        }
        return null;
    }

    private static boolean hasPartner(World world, BlockPos pos, Class<?> type) {
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            TileEntity other = existingTile(world, pos.offset(side));
            if (other != null && other.getClass() == type)
                return true;
        }
        return false;
    }

    private static void accept(TileEntity tile, ChestMesh mesh) {
        ChestRecordHolder holder = (ChestRecordHolder) tile;
        holder.celeritasExtra$setChestMesh(mesh);
        holder.celeritasExtra$setChestTrack(null);
        MESHED.add(tile);
        rebuild(tile, false);
    }

    /** Takes the block entity back to its renderer, and starts its recordings over. */
    static void unmesh(TileEntity tile) {
        ChestRecordHolder holder = (ChestRecordHolder) tile;
        holder.celeritasExtra$setChestTrack(null);
        if (holder.celeritasExtra$chestMesh() == null)
            return;
        holder.celeritasExtra$setChestMesh(null);
        MESHED.remove(tile);
        rebuild(tile, true);
    }

    /** Rebuilds the sections around the block, which moves it between the terrain and its renderer. */
    private static void rebuild(TileEntity tile, boolean now) {
        World world = tile.getWorld();
        if (world == null)
            return;
        BlockPos pos = tile.getPos();
        IBlockState state = world.getBlockState(pos);
        Minecraft.getMinecraft().renderGlobal.notifyBlockUpdate(world, pos, state, state, now ? RERENDER_NOW : 0);
    }

    // Main thread: changes that take chests back to their renderers.

    /** A block event, such as a lid opening. */
    public static void onBlockEvent(World world, BlockPos pos) {
        if (MESHED.isEmpty())
            return;
        TileEntity tile = existingTile(world, pos);
        if (tile != null)
            unmeshWithPartners(world, tile);
    }

    /** New data for a block entity from the server. */
    public static void onTileData(World world, BlockPos pos) {
        onBlockEvent(world, pos);
    }

    /** New data for a block entity from the server. */
    public static void onTileData(TileEntity tile) {
        World world = tile.getWorld();
        if (!MESHED.isEmpty() && world != null)
            unmeshWithPartners(world, tile);
    }

    /** A block changed, which may join, split or turn the chests at and beside it. */
    public static void onBlockChanged(World world, BlockPos pos) {
        if (MESHED.isEmpty())
            return;
        unmeshAt(world, pos);
        for (EnumFacing side : EnumFacing.HORIZONTALS)
            unmeshAt(world, pos.offset(side));
    }

    private static void unmeshAt(World world, BlockPos pos) {
        TileEntity tile = existingTile(world, pos);
        if (tile != null)
            unmesh(tile);
    }

    /** The halves of a double chest share a lid, so a change to one is a change to both. */
    private static void unmeshWithPartners(World world, TileEntity tile) {
        unmesh(tile);
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            TileEntity other = existingTile(world, tile.getPos().offset(side));
            if (other != null && other.getClass() == tile.getClass())
                unmesh(other);
        }
    }

    /** The block entity at the position, without creating one the way {@link World#getTileEntity} can. */
    @Nullable
    private static TileEntity existingTile(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos))
            return null;
        return world.getChunk(pos).getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK);
    }

    // Meshing threads.

    /**
     * Decides whether the block entity goes into the terrain, and remembers its mesh for the block about to be
     * meshed on this thread.
     *
     * @return true when the block entity is meshed and must not be listed for its renderer
     */
    public static boolean claim(TileEntity tile) {
        ChestMesh mesh = isEnabled() ? current(tile) : null;
        Claim claim = CLAIM.get();
        claim.pos = tile.getPos().toLong();
        claim.tile = System.identityHashCode(tile);
        claim.mesh = mesh;
        return mesh != null;
    }

    /**
     * The chest models to draw at the block in the layer being meshed: its own chest's, and those of chests beside
     * it that reach into it.
     *
     * @return the models, or null when no chest draws here
     */
    @Nullable
    public static List<IBakedModel> models(IBlockState state, BlockPos pos, IBlockAccess world) {
        if (CHEST_TYPES.isEmpty() || !state.getBlock().hasTileEntity(state) || !isEnabled())
            return null;
        TileEntity tile = world.getTileEntity(pos);
        if (tile == null || !CHEST_TYPES.contains(tile.getClass()))
            return null;
        BlockRenderLayer layer = MinecraftForgeClient.getRenderLayer();
        List<IBakedModel> models = null;
        // The mesh claimed for this block entity, which may have changed since, so it matches the block entity list.
        Claim claim = CLAIM.get();
        if (claim.mesh != null && claim.pos == pos.toLong() && claim.tile == System.identityHashCode(tile))
            models = add(models, claim.mesh, ChestGeometry.Cell.OWN, layer);
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            TileEntity other = world.getTileEntity(pos.offset(side));
            if (other == null || other.getClass() != tile.getClass())
                continue;
            ChestMesh mesh = current(other);
            if (mesh != null)
                models = add(models, mesh, new ChestGeometry.Cell(-side.getXOffset(), -side.getZOffset()), layer);
        }
        return models;
    }

    /** The model to draw for a block: its own model, if it is drawn with one, and the chest models. */
    public static IBakedModel combine(@Nullable IBakedModel base, List<IBakedModel> chests) {
        if (base == null && chests.size() == 1)
            return chests.get(0);
        return new CombinedChestModel(base, chests);
    }

    @Nullable
    private static List<IBakedModel> add(@Nullable List<IBakedModel> models, ChestMesh mesh,
        ChestGeometry.Cell cell, BlockRenderLayer layer) {
        if (mesh.layer != layer)
            return models;
        IBakedModel model = mesh.cells.get(cell);
        if (model == null)
            return models;
        List<IBakedModel> list = models != null ? models : new ArrayList<>(2);
        list.add(model);
        return list;
    }

    @Nullable
    private static ChestMesh current(TileEntity tile) {
        ChestMesh mesh = tile instanceof ChestRecordHolder holder ? holder.celeritasExtra$chestMesh() : null;
        return mesh != null && mesh.generation == generation ? mesh : null;
    }

    // Events.

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END)
            return;
        tick++;
        boolean enabled = isEnabled();
        if (enabled != wasEnabled) {
            wasEnabled = enabled;
            forgetMeshes();
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START)
            budget = RECORDINGS_PER_FRAME;
    }

    /** Draws a few meshed chests unseen, and takes back those that draw differently now. */
    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        if (MESHED.isEmpty() || !isEnabled())
            return;
        World world = Minecraft.getMinecraft().world;
        for (int probe = 0; probe < PROBES_PER_FRAME && !MESHED.isEmpty(); probe++) {
            if (probeCursor >= MESHED.size())
                probeCursor = 0;
            TileEntity tile = MESHED.get(probeCursor);
            ChestMesh mesh = current(tile);
            if (mesh == null || tile.isInvalid() || tile.getWorld() != world) {
                MESHED.remove(probeCursor);
                continue;
            }
            probeCursor++;
            ChestObservation seen = ChestRecorder.probe(tile, event.getPartialTicks());
            if (seen != null)
                probes++;
            if (seen != null && !seen.sameAs(mesh.observation)) {
                probeChanges++;
                LOGGER.debug("{} at {} now {}; back to its renderer", tile.getClass().getName(), tile.getPos(), seen);
                unmesh(tile);
            }
        }
    }

    @SubscribeEvent
    public static void onTextureStitch(TextureStitchEvent.Pre event) {
        if (ChestMeshing.isSupported())
            ChestTextures.register(event.getMap());
    }

    /** The atlas was rebuilt, so every mesh points at old texture coordinates. */
    @SubscribeEvent
    public static void onModelBake(ModelBakeEvent event) {
        forgetMeshes();
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (event.getWorld().isRemote) {
            MESHED.clear();
            probeCursor = 0;
        }
    }

    /** Drops every mesh, and lets every block entity be recorded again at once. */
    private static void forgetMeshes() {
        generation++;
        MESHED.clear();
        probeCursor = 0;
        World world = Minecraft.getMinecraft().world;
        if (world == null)
            return;
        for (TileEntity tile : world.loadedTileEntityList) {
            if (tile instanceof ChestRecordHolder holder) {
                holder.celeritasExtra$setChestMesh(null);
                holder.celeritasExtra$setChestTrack(null);
            }
        }
    }

    /** How many chests are meshed, and how often drawing one unseen found it changed. */
    public static String describe() {
        return MESHED.size() + " meshed, " + probeChanges + " of " + probes + " probes found a change";
    }

    /** The block entity by position and identity rather than by reference, so a thread never keeps a world alive. */
    private static final class Claim {

        long pos;
        int tile;
        @Nullable ChestMesh mesh;

    }

}
