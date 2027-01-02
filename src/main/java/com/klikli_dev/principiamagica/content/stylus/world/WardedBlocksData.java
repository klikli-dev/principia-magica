// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSyncWardedBlocks;
import com.klikli_dev.principiamagica.network.messages.MessageWardHit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Per-level saved data storing blocks sealed by the Lunar mode of the Lens of Warding (Seal of Ma'at).
 * <p>
 * Wards are indexed by chunk so a client can be synced per chunk: a snapshot is sent when it starts watching a chunk
 * and small deltas whenever a ward in a watched chunk is added, removed or pruned. The block type is stored alongside
 * the owner for diagnostics and to keep entries current across type changes; a ward stays when its block turns into
 * another block, and ends only when the position becomes air or a pure fluid.
 * <p>
 * A ward prevents any damage to its block by survival players, mobs, explosions, fire and pistons, and prevents
 * players from changing the block with a right-click. Creative players may still break a warded block, which clears
 * the ward.
 */
public class WardedBlocksData extends SavedData {

    public record Entry(BlockPos pos, UUID owner, @Nullable Block block) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Entry::owner),
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("block").forGetter(entry -> Optional.ofNullable(entry.block()))
        ).apply(instance, (pos, owner, block) -> new Entry(pos, owner, block.orElse(null))));
    }

    public static final Codec<WardedBlocksData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(WardedBlocksData::toList)
    ).apply(instance, WardedBlocksData::fromList));

    public static final SavedDataType<WardedBlocksData> TYPE = new SavedDataType<>(
            PrincipiaMagica.loc("warded_blocks"),
            WardedBlocksData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    public static final int HIT_BROADCAST_COOLDOWN_TICKS = 8;
    public static final double HIT_BROADCAST_RADIUS = 64.0;
    private static final int HIT_THROTTLE_CLEANUP_SIZE = 4096;
    private static final long HIT_THROTTLE_EXPIRY_TICKS = 200;

    /**
     * Dimensions that currently have at least one loaded ward, so the frequent block-change hook can skip the data
     * lookup when there is nothing to prune.
     */
    private static final Set<ResourceKey<Level>> ACTIVE_DIMENSIONS = new HashSet<>();

    private final Map<ChunkPos, Map<BlockPos, Entry>> byChunk = new LinkedHashMap<>();
    private final Map<BlockPos, Long> hitBroadcastTicks = new HashMap<>();
    private int count;

    public static WardedBlocksData of(ServerLevel level) {
        WardedBlocksData data = level.getDataStorage().computeIfAbsent(TYPE);
        if (data.count > 0) {
            ACTIVE_DIMENSIONS.add(level.dimension());
        } else {
            ACTIVE_DIMENSIONS.remove(level.dimension());
        }
        return data;
    }

    public static boolean hasWards(ServerLevel level) {
        return ACTIVE_DIMENSIONS.contains(level.dimension());
    }

    /**
     * Side-aware ward lookup for common handlers and mixins: on the server the authoritative saved data answers, on
     * the client the per-chunk cache synced by the server.
     */
    public static boolean isWarded(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return WardedBlocksClientBridge.isWarded(pos);
        }
        if (level instanceof ServerLevel serverLevel) {
            return of(serverLevel).isWarded(pos);
        }
        return false;
    }

    private List<Entry> toList() {
        List<Entry> list = new ArrayList<>(this.count);
        for (Map<BlockPos, Entry> entries : this.byChunk.values()) {
            list.addAll(entries.values());
        }
        return list;
    }

    private static WardedBlocksData fromList(List<Entry> list) {
        WardedBlocksData data = new WardedBlocksData();
        for (Entry entry : list) {
            BlockPos pos = entry.pos().immutable();
            data.putEntry(new Entry(pos, entry.owner(), entry.block()));
        }
        return data;
    }

    private @Nullable Entry putEntry(Entry entry) {
        Map<BlockPos, Entry> entries = this.byChunk.computeIfAbsent(ChunkPos.containing(entry.pos()), pos -> new HashMap<>());
        Entry previous = entries.put(entry.pos(), entry);
        if (previous == null) {
            this.count++;
        }
        return previous;
    }

    private @Nullable Entry removeEntry(BlockPos pos) {
        ChunkPos chunk = ChunkPos.containing(pos);
        Map<BlockPos, Entry> entries = this.byChunk.get(chunk);
        if (entries == null) {
            return null;
        }
        Entry removed = entries.remove(pos);
        if (removed != null) {
            this.count--;
            if (entries.isEmpty()) {
                this.byChunk.remove(chunk);
            }
        }
        return removed;
    }

    private @Nullable Entry entryAt(BlockPos pos) {
        Map<BlockPos, Entry> entries = this.byChunk.get(ChunkPos.containing(pos));
        return entries == null ? null : entries.get(pos);
    }

    public boolean isWarded(BlockPos pos) {
        return this.entryAt(pos) != null;
    }

    public Optional<UUID> ownerOf(BlockPos pos) {
        Entry entry = this.entryAt(pos);
        return Optional.ofNullable(entry == null ? null : entry.owner());
    }

    public Optional<Block> blockAt(BlockPos pos) {
        Entry entry = this.entryAt(pos);
        return Optional.ofNullable(entry == null ? null : entry.block());
    }

    public List<Entry> entriesInChunk(ChunkPos chunk) {
        Map<BlockPos, Entry> entries = this.byChunk.get(chunk);
        if (entries == null || entries.isEmpty()) {
            return List.of();
        }
        List<Entry> result = new ArrayList<>(entries.values());
        result.sort((a, b) -> {
            int x = Integer.compare(a.pos().getX(), b.pos().getX());
            if (x != 0) {
                return x;
            }
            int y = Integer.compare(a.pos().getY(), b.pos().getY());
            return y != 0 ? y : Integer.compare(a.pos().getZ(), b.pos().getZ());
        });
        return result;
    }

    public int size() {
        return this.count;
    }

    public static boolean isValidWardTarget(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir()
                && !(state.getBlock() instanceof BaseFireBlock)
                && state.getDestroySpeed(level, pos) >= 0.0F
                && !state.canBeReplaced()
                && !state.liquid();
    }

    /**
     * The companion positions of a multi-part block, computed from the state alone. Used both when warding and when
     * cleaning up after one part was replaced.
     */
    public static List<BlockPos> companionPositions(BlockState state, BlockPos pos) {
        BlockPos immutable = pos.immutable();
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
            return List.of(half == DoubleBlockHalf.LOWER ? immutable.above() : immutable.below());
        }
        if (state.getBlock() instanceof BedBlock && state.hasProperty(BedBlock.PART) && state.hasProperty(BedBlock.FACING)) {
            Direction facing = state.getValue(BedBlock.FACING);
            Direction towardsOther = state.getValue(BedBlock.PART) == BedPart.FOOT
                    ? facing : facing.getOpposite();
            return List.of(immutable.relative(towardsOther));
        }
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE) && state.hasProperty(ChestBlock.FACING)) {
            if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                return List.of(ChestBlock.getConnectedBlockPos(immutable, state));
            }
        }
        return List.of();
    }

    public static List<BlockPos> affectedPositions(BlockState state, BlockPos pos) {
        List<BlockPos> result = new ArrayList<>(2);
        result.add(pos.immutable());
        result.addAll(companionPositions(state, pos));
        return result;
    }

    /**
     * The positions warded together with {@code pos}: the block itself and the other half of a door, tall plant, bed
     * or double chest when that half is actually the same block.
     */
    public static List<BlockPos> affectedPositions(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<BlockPos> result = new ArrayList<>(2);
        result.add(pos.immutable());
        for (BlockPos other : companionPositions(state, pos)) {
            if (level.getBlockState(other).is(state.getBlock())) {
                result.add(other.immutable());
            }
        }
        return result;
    }

    public void ward(Level level, BlockPos pos, UUID owner) {
        Map<ChunkPos, List<BlockPos>> upserts = new LinkedHashMap<>();
        for (BlockPos target : affectedPositions(level, pos)) {
            BlockState targetState = level.getBlockState(target);
            Entry entry = new Entry(target, owner, targetState.getBlock());
            Entry previous = this.putEntry(entry);
            if (!entry.equals(previous)) {
                upserts.computeIfAbsent(ChunkPos.containing(target), chunk -> new ArrayList<>()).add(target);
            }
        }
        if (!upserts.isEmpty()) {
            this.setDirty();
            this.updateActive(level);
            if (level instanceof ServerLevel serverLevel) {
                for (Map.Entry<ChunkPos, List<BlockPos>> change : upserts.entrySet()) {
                    PacketDistributor.sendToPlayersTrackingChunk(serverLevel, change.getKey(),
                            MessageSyncWardedBlocks.delta(change.getKey(), change.getValue(), List.of()));
                }
            }
        }
    }

    public void unward(Level level, BlockPos pos) {
        this.removePositions(level, affectedPositions(level, pos));
    }

    private void removePositions(Level level, Collection<BlockPos> positions) {
        Map<ChunkPos, List<BlockPos>> removals = new LinkedHashMap<>();
        for (BlockPos pos : positions) {
            if (this.removeEntry(pos) != null) {
                removals.computeIfAbsent(ChunkPos.containing(pos), chunk -> new ArrayList<>()).add(pos);
            }
        }
        if (!removals.isEmpty()) {
            this.setDirty();
            this.updateActive(level);
            if (level instanceof ServerLevel serverLevel) {
                for (Map.Entry<ChunkPos, List<BlockPos>> change : removals.entrySet()) {
                    PacketDistributor.sendToPlayersTrackingChunk(serverLevel, change.getKey(),
                            MessageSyncWardedBlocks.delta(change.getKey(), List.of(), change.getValue()));
                }
            }
        }
    }

    private void updateActive(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            if (this.count > 0) {
                ACTIVE_DIMENSIONS.add(serverLevel.dimension());
            } else {
                ACTIVE_DIMENSIONS.remove(serverLevel.dimension());
            }
        }
    }

    /**
     * Whether a block state means the warded block no longer occupies this position: air or a pure fluid. The ward
     * survives every other replacement (grass, oxidation, concrete hardening, farmland drying, commands, other mods)
     * and stays on the position.
     */
    public static boolean isWardClearingState(BlockState state) {
        return state.isAir() || state.liquid();
    }

    /**
     * Called from the block change hook when the block at {@code pos} was replaced by a different block. Normal state
     * changes of the same block do not come here, so they keep the ward. A ward only ends when the position becomes
     * air or a pure fluid; replacing one half of a multi-part block then clears the ward on its companion half too.
     */
    public static void onBlockReplaced(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
        if (!hasWards(level) || !isWardClearingState(newState)) {
            return;
        }
        WardedBlocksData data = of(level);
        List<BlockPos> remove = new ArrayList<>();
        for (BlockPos target : affectedPositions(oldState, pos)) {
            if (data.isWarded(target)) {
                remove.add(target);
            }
        }
        if (!remove.isEmpty()) {
            data.removePositions(level, remove);
        }
    }

    /**
     * Removes wards in a chunk whose block is gone (air or pure fluid) and updates the stored block type of wards
     * that survived a type change while the chunk was unloaded. Called on chunk load and before sending a chunk
     * snapshot.
     */
    public void pruneChunk(ServerLevel level, ChunkPos chunkPos) {
        Map<BlockPos, Entry> entries = this.byChunk.get(chunkPos);
        if (entries == null || entries.isEmpty()) {
            return;
        }
        List<BlockPos> remove = new ArrayList<>();
        List<Entry> update = new ArrayList<>();
        boolean changed = false;
        for (Entry entry : new ArrayList<>(entries.values())) {
            BlockState current = level.getBlockState(entry.pos());
            if (isWardClearingState(current)) {
                remove.add(entry.pos());
            } else if (entry.block() != current.getBlock()) {
                update.add(new Entry(entry.pos(), entry.owner(), current.getBlock()));
            }
        }
        for (Entry entry : update) {
            this.putEntry(entry);
            changed = true;
        }
        if (changed) {
            this.setDirty();
        }
        if (!remove.isEmpty()) {
            this.removePositions(level, remove);
        }
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            of(level).pruneChunk(level, event.getChunk().getPos());
        }
    }

    public static void onChunkWatch(ChunkWatchEvent.Sent event) {
        ServerLevel level = event.getLevel();
        ChunkPos chunkPos = event.getPos();
        WardedBlocksData data = of(level);
        data.pruneChunk(level, chunkPos);
        List<BlockPos> positions = data.entriesInChunk(chunkPos).stream().map(Entry::pos).toList();
        Networking.sendTo(event.getPlayer(), MessageSyncWardedBlocks.snapshot(chunkPos, positions));
    }

    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        Optional<BlockPos> posOpt = event.getPosition();
        if (posOpt.isEmpty()) {
            return;
        }
        if (isWarded(player.level(), posOpt.get()) && !player.isCreative()) {
            // A negative speed keeps the break progress at zero, so there is neither progress nor crack overlay.
            event.setNewSpeed(-1.0F);
        }
    }

    public static void onBlockBreak(BreakBlockEvent event) {
        Level level = event.getLevel() instanceof Level eventLevel ? eventLevel : event.getPlayer().level();
        BlockPos pos = event.getPos();
        if (!isWarded(level, pos)) {
            return;
        }
        Player player = event.getPlayer();
        if (player.isCreative()) {
            if (level instanceof ServerLevel serverLevel) {
                of(serverLevel).unward(serverLevel, pos);
            }
            return;
        }
        event.setCanceled(true);
        if (level instanceof ServerLevel serverLevel) {
            event.setNotifyClient(true);
            Direction face = faceFromPointToBlock(player.getEyePosition(), pos);
            tryWardHitBroadcast(serverLevel, pos, face, faceCenter(pos, face),
                    player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
        }
    }

    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        WardedBlocksData data = of(level);
        if (data.count == 0 || event.getAffectedBlocks().isEmpty()) {
            return;
        }
        List<BlockPos> blocked = new ArrayList<>();
        event.getAffectedBlocks().removeIf(pos -> {
            if (data.isWarded(pos)) {
                blocked.add(pos);
                return true;
            }
            return false;
        });
        Vec3 center = event.getExplosion().center();
        for (BlockPos pos : blocked) {
            Direction face = faceFromPointToBlock(center, pos);
            tryWardHitBroadcast(level, pos, face, faceCenter(pos, face), null);
        }
    }

    public static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
        LivingEntity entity = event.getEntity();
        Level level = entity.level();
        BlockPos pos = event.getPos();
        if (!isWarded(level, pos)) {
            return;
        }
        event.setCanceled(true);
        if (level instanceof ServerLevel serverLevel) {
            Direction face = faceFromPointToBlock(entity.getEyePosition(), pos);
            tryWardHitBroadcast(serverLevel, pos, face, faceCenter(pos, face), null);
        }
    }

    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof BlockHitResult hit)) {
            return;
        }
        Level level = event.getProjectile().level();
        BlockPos pos = hit.getBlockPos();
        if (!isWarded(level, pos)) {
            return;
        }
        if (level instanceof ServerLevel serverLevel) {
            tryWardHitBroadcast(serverLevel, pos, hit.getDirection(), hit.getLocation(), null);
        }
    }

    /**
     * Broadcasts a throttled ward hit effect for a blocked change caused by the world (mob, piston, fire, ...).
     */
    public static void onWardStopped(Level level, BlockPos pos, @Nullable Direction face, @Nullable Vec3 hitPoint) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        Direction direction = face == null ? Direction.UP : face;
        Vec3 point = hitPoint == null ? faceCenter(pos, direction) : hitPoint;
        tryWardHitBroadcast(serverLevel, pos, direction, point, null);
    }

    /**
     * Sends a hit effect to nearby players, throttled per block so repeated hits from a held button, a pushing piston
     * or an explosion do not stack effects into a blob.
     *
     * @return whether the effect was sent
     */
    public static boolean tryWardHitBroadcast(ServerLevel level, BlockPos pos, Direction face, Vec3 hitPoint,
                                              @Nullable ServerPlayer exclude) {
        if (!isWarded(level, pos)) {
            return false;
        }
        WardedBlocksData data = of(level);
        long now = level.getGameTime();
        Long last = data.hitBroadcastTicks.get(pos);
        if (last != null && now - last < HIT_BROADCAST_COOLDOWN_TICKS) {
            return false;
        }
        data.hitBroadcastTicks.put(pos.immutable(), now);
        if (data.hitBroadcastTicks.size() > HIT_THROTTLE_CLEANUP_SIZE) {
            data.hitBroadcastTicks.entrySet().removeIf(entry -> now - entry.getValue() > HIT_THROTTLE_EXPIRY_TICKS);
        }
        MessageWardHit message = MessageWardHit.of(pos, face, hitPoint);
        double radiusSqr = HIT_BROADCAST_RADIUS * HIT_BROADCAST_RADIUS;
        Vec3 center = Vec3.atCenterOf(pos);
        for (ServerPlayer viewer : level.players()) {
            if (viewer != exclude && viewer.distanceToSqr(center) <= radiusSqr) {
                Networking.sendTo(viewer, message);
            }
        }
        return true;
    }

    /**
     * Handles a client's request to let nearby players see the hit effect it rendered locally for its own attack.
     */
    public static void handleHitRequest(ServerPlayer player, BlockPos pos, Direction face, float localX, float localY,
                                        float localZ) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
            return;
        }
        Vec3 center = Vec3.atCenterOf(pos);
        if (player.distanceToSqr(center) > HIT_BROADCAST_RADIUS * HIT_BROADCAST_RADIUS || !isWarded(level, pos)) {
            return;
        }
        Vec3 hitPoint = new Vec3(pos.getX() + Mth.clamp(localX, 0.0F, 1.0F),
                pos.getY() + Mth.clamp(localY, 0.0F, 1.0F),
                pos.getZ() + Mth.clamp(localZ, 0.0F, 1.0F));
        tryWardHitBroadcast(level, pos, face, hitPoint, player);
    }

    /**
     * The face of {@code pos} pointing toward {@code point}, choosing the dominant axis.
     */
    public static Direction faceFromPointToBlock(Vec3 point, BlockPos pos) {
        double dx = point.x - (pos.getX() + 0.5);
        double dy = point.y - (pos.getY() + 0.5);
        double dz = point.z - (pos.getZ() + 0.5);
        double ax = Math.abs(dx);
        double ay = Math.abs(dy);
        double az = Math.abs(dz);
        if (ax < 1.0E-4 && ay < 1.0E-4 && az < 1.0E-4) {
            return Direction.UP;
        }
        if (ax >= ay && ax >= az) {
            return dx >= 0.0 ? Direction.EAST : Direction.WEST;
        }
        if (ay >= ax && ay >= az) {
            return dy >= 0.0 ? Direction.UP : Direction.DOWN;
        }
        return dz >= 0.0 ? Direction.SOUTH : Direction.NORTH;
    }

    /**
     * The centre of a block face.
     */
    public static Vec3 faceCenter(BlockPos pos, Direction face) {
        return Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
    }

    public static Direction faceFromEntity(Entity entity, BlockPos pos) {
        return faceFromPointToBlock(entity.getEyePosition(), pos);
    }
}
