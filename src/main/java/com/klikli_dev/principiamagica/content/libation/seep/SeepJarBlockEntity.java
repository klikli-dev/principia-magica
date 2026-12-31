// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.seep;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.FixedSizeFluidStacksResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A storage jar imbued with a Mire chain. It slowly seeps water into an internal tank, faster with Sap and roomier
 * with Silt, from the extra principles of its imbuement. The tank is exposed extract-only through the fluid capability,
 * and the jar pushes its water to the water receivers around it: every block within a sphere of radius
 * {@link #RANGE} blocks that exposes a fluid capability accepting water receives a share, the block directly below
 * included. A Libation Slab accepts it through its water input, see
 * {@link com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity}. An empty bucket takes a full
 * bucket of seeped water when the tank holds at least 1000 mB.
 * <p>
 * The receivers are found and cached, never scanned per tick. A full scan of the sphere runs on load and placement and
 * then rarely: every {@link #RESCAN_INTERVAL} ticks, staggered per jar by its position. Between scans the jar holds
 * its targets in {@link BlockCapabilityCache}s, which are refreshed after an invalidation and dropped when the handler
 * behind them is gone. New candidate blocks are noticed through {@link SeepJarIndex}, which tells the jars in range of
 * a placed or broken block to check that one position on their next tick; the rare rescan catches everything the
 * events missed. Other seep jars are never targets.
 * <p>
 * Each seeping cycle the stored water is split evenly over the targets that take water, in a rotating order so the
 * remainder and the targets that could not take their share do not always fall to the same jar. A send does not pour
 * straight into its receiver: the share is deducted from the tank at once and flies in the stream as a parcel in
 * flight, inserted into the receiver only after the travel time of the stream (see {@link SeepStreamPath}). While
 * the stream runs, each send arrives that much later; when it stops, what is still in flight keeps arriving until the
 * tail has drained. A parcel whose receiver cannot take it on arrival — full, or removed in the meantime — returns to
 * the tank if there is room, and the excess is lost. Parcels are saved with the jar at their absolute arrival tick,
 * so they survive a chunk unload and are delivered, late if need be, when the jar ticks again; a parcel for a receiver
 * in an unloaded chunk waits until that chunk loads. When the jar itself is broken, its in-flight water is kept in the
 * dropped item's stored water, capped at the tank capacity. The receivers that received a send in the last cycle are
 * the {@link #streamTargets()} the clients draw streams to, each with its share as the {@link #streamFlows()}.
 * <p>
 * Streaming has hysteresis, so a jar that has run dry does not trickle forever: when the tank runs empty — a send
 * empties it, a bucket or a pipe draws it dry — the stream stops and no water is sent again until at least
 * {@link #RESUME_THRESHOLD} mB are stored. From there the jar streams normally until it runs dry again.
 * <p>
 * Only an empty storage jar can be imbued into a seep jar, see the imbuing recipe: a jar holding libation must be
 * emptied first, its libation is never taken into the seep jar.
 */
public class SeepJarBlockEntity extends LibationBlockEntity {

    /**
     * The base capacity of the water tank in mB, plus 1000 mB per Silt.
     */
    public static final int BASE_CAPACITY = 1000;
    /**
     * The water seeped per cycle in mB, plus 50% per Sap.
     */
    public static final int BASE_RATE = 50;
    /**
     * Ticks between two seeping cycles.
     */
    public static final int CYCLE_TICKS = 20;
    /**
     * The stored water, in mB, a jar that has run dry must gather again before it streams at all. A jar starts dry,
     * and one send that empties the tank starts a new dry spell, so the water leaves in batches of at least this much
     * instead of a permanent trickle from the slowly seeping tank.
     */
    public static final int RESUME_THRESHOLD = 100;
    /**
     * The smallest change of a stream's body radius, in blocks, that is synced to the clients on its own. Smaller
     * changes ride along on the water syncs of the tank without asking for a stream sync of their own.
     */
    private static final float STREAM_RADIUS_SYNC_STEP = 0.005F;
    /**
     * The reach of the jar in blocks: the sphere of this radius around the jar, centre to centre, holds its targets.
     * The block directly below is one block away, so it is always in range.
     */
    public static final int RANGE = 5;
    private static final int RANGE_SQR = RANGE * RANGE;
    /**
     * Ticks between the rare full rescans of the sphere, staggered per jar by position so jars placed together do not
     * all rescan on the same tick.
     */
    private static final int RESCAN_INTERVAL = 120;
    /**
     * The amount of water a candidate must simulate-accept to count as a receiver: a full bucket. Coarse receivers
     * such as a cauldron only take whole increments of a bucket, so a smaller probe would miss them.
     */
    private static final int PROBE_AMOUNT = 1000;
    /**
     * The faces through which a candidate is probed for a fluid capability, in order, followed by the side-less query.
     * The stream descends into the top of its target, so the top face is asked first, and a receiver that only accepts
     * through a particular face is still found.
     */
    private static final Direction[] PROBE_CONTEXTS = {
            Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private final SyncThrottle sync = new SyncThrottle(this);
    /**
     * Client-only: the water shown, eased towards the synced water, see {@link #getDisplayedWater}.
     */
    private final AmountSmoother displayedWater = new AmountSmoother();
    private final FixedSizeFluidStacksResourceHandler water = new WaterHandler();
    private final ResourceHandler<FluidResource> fluidCapability = new ExtractOnlyResourceHandler(this.water);
    private Imbuement imbuement = new Imbuement(List.of());
    private int tickCounter;

    /**
     * The cached receivers by position, in scan order. Server only, rebuilt by {@link #scanTargets(ServerLevel)} and
     * maintained by the pending checks and the cache invalidations between scans.
     */
    private final Map<BlockPos, Target> targets = new LinkedHashMap<>();
    /**
     * Positions the {@link SeepJarIndex} asked this jar to check, drained on the next tick. Server only.
     */
    private final Set<BlockPos> pendingChecks = new LinkedHashSet<>();
    private boolean needsScan = true;
    private long nextRescanTick;
    /**
     * Set by a {@link BlockCapabilityCache} invalidation listener. The listener itself must not touch the level, so
     * the caches are only refreshed here, on the jar's own tick.
     */
    private boolean cacheInvalidated;
    /**
     * Rotates the order in which the targets share the water of a cycle, so the last target does not always take the
     * remainder and a full target does not always waste the first share.
     */
    private int roundRobin;

    /**
     * Client (and server) mirror of the receivers that received a send in the last cycle: the clients draw a stream
     * to each of them. Updated, and synced, only when the set changes or a flow changes meaningfully.
     */
    private List<BlockPos> streamTargets = List.of();
    /**
     * The synced flow per receiver of the last send cycle, in mB: the clients size each stream by it, see
     * {@link SeepStreamPath#streamRadius(int)}. Only meaningful changes replace it, see {@link #updateStreams}.
     */
    private Map<BlockPos, Integer> streamFlows = Map.of();
    private int streamFlow;
    /**
     * Water launched into the streams and not yet arrived, in arrival order as launched within a cycle. Server only:
     * the clients only see the streams it flies in.
     */
    private final List<PendingDelivery> inFlight = new ArrayList<>();
    /**
     * Whether the jar may stream: armed once the tank holds {@link #RESUME_THRESHOLD} mB after running dry, disarmed
     * when a send empties the tank or finds it empty. Saved with the jar.
     */
    private boolean streaming;

    /**
     * One cached receiver: its position and the capability cache through which its handler is read. The context is
     * the face the probe succeeded through, or null for the side-less query, and its index into the probe contexts
     * (the last index is the side-less query), kept so a parcel in flight can be delivered through the same face.
     */
    private record Target(BlockPos pos, @Nullable Direction context, int contextIndex,
                          BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> cache) {
    }

    /**
     * One parcel of water in flight in a stream: sent to a receiver at once, inserted into it only when the stream's
     * head would have arrived there. Saved at its absolute arrival tick, so it survives the jar's chunk unloading and
     * is delivered late when the jar ticks again.
     *
     * @param target       the receiver the parcel flies to.
     * @param amount       the water in the parcel, in mB, already deducted from the tank.
     * @param arrivalTick  the game time at which the parcel arrives.
     * @param contextIndex the delivery face as an index into the probe contexts (the last index is the side-less query).
     */
    public record PendingDelivery(BlockPos target, int amount, long arrivalTick, int contextIndex) {

        public static final Codec<PendingDelivery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("target").forGetter(PendingDelivery::target),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("amount").forGetter(PendingDelivery::amount),
                Codec.LONG.fieldOf("arrival").forGetter(PendingDelivery::arrivalTick),
                Codec.intRange(0, PROBE_CONTEXTS.length).fieldOf("context").forGetter(PendingDelivery::contextIndex)
        ).apply(instance, PendingDelivery::new));
    }

    /**
     * The synced flow to one streamed receiver, as saved with the jar.
     *
     * @param target the streamed receiver.
     * @param flow   the water sent to it in the last send cycle, in mB.
     */
    private record StreamFlow(BlockPos target, int flow) {

        private static final Codec<StreamFlow> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("target").forGetter(StreamFlow::target),
                Codec.INT.fieldOf("flow").forGetter(StreamFlow::flow)
        ).apply(instance, StreamFlow::new));
    }

    public SeepJarBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SEEP_JAR.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.SEEP_JAR.get(), (jar, side) -> jar.fluidCapability);
    }

    public Imbuement imbuement() {
        return this.imbuement;
    }

    /**
     * @return the capacity of the water tank in mB: the base plus 1000 per Silt of the imbuement.
     */
    public int capacity() {
        return BASE_CAPACITY + 1000 * ImbuementStrength.strength(this.imbuement, ImbuementStrength.SILT);
    }

    /**
     * @return the water seeped per cycle in mB: the base rate plus 50% per Sap of the imbuement.
     */
    public int seepRate() {
        int sap = ImbuementStrength.strength(this.imbuement, ImbuementStrength.SAP);
        return (int) (BASE_RATE * (1.0 + 0.5 * sap));
    }

    /**
     * @return the stored water in mB.
     */
    public int getWater() {
        return this.water.getAmountAsInt(0);
    }

    /**
     * @return the area of the water the clients draw in the jar: the storage jar's liquid area, reshaped to a capacity
     * of {@link #capacity()}, so a Silt variant's larger tank fills its surface only when it holds proportionally more.
     */
    public LiquidArea liquidArea() {
        LiquidArea storage = VesselProperties.STORAGE_JAR.liquid();
        return new LiquidArea(storage.minX(), storage.maxX(), storage.minZ(), storage.maxZ(),
                storage.bottom(), storage.top(), this.capacity(), storage.minFilm());
    }

    /**
     * Client-only. Eases the water shown towards the synced water, so that throttled syncs look smooth.
     *
     * @return the water in mB to draw, see {@link AmountSmoother}.
     */
    public float getDisplayedWater(long gameTime, float partialTick) {
        return this.displayedWater.update(this.getWater(), gameTime, partialTick);
    }

    /**
     * @return the currently cached receivers around this jar, server side. Empty on the client, which knows the
     * {@link #streamTargets()} instead.
     */
    public List<BlockPos> waterTargets() {
        return List.copyOf(this.targets.keySet());
    }

    /**
     * @return the receivers that took water in the last seeping cycle. The clients draw a stream of water to each.
     */
    public List<BlockPos> streamTargets() {
        return this.streamTargets;
    }

    /**
     * @return the water in mB sent to the {@link #streamTargets()} in the last send cycle, summed over them.
     */
    public int streamFlow() {
        return this.streamFlow;
    }

    /**
     * @return the water in mB sent to this receiver in the last send cycle, or 0 when no stream runs to it. The
     * clients size the stream to it by this flow.
     */
    public int streamFlowTo(BlockPos target) {
        return this.streamFlows.getOrDefault(target, 0);
    }

    /**
     * @return the synced flow per streamed receiver of the last send cycle, in mB.
     */
    public Map<BlockPos, Integer> streamFlows() {
        return this.streamFlows;
    }

    /**
     * @return true while the jar may stream: it has gathered {@link #RESUME_THRESHOLD} mB since it last ran dry and
     * no send has emptied it since.
     */
    public boolean isStreaming() {
        return this.streaming;
    }

    /**
     * @return the water in mB currently in flight in the jar's streams, deducted from the tank and not yet arrived.
     */
    public int inFlightWater() {
        int total = 0;
        for (PendingDelivery parcel : this.inFlight) {
            total += parcel.amount();
        }
        return total;
    }

    /**
     * @return the water in mB in flight to this receiver, summed over its parcels.
     */
    public int inFlightTo(BlockPos target) {
        int total = 0;
        for (PendingDelivery parcel : this.inFlight) {
            if (parcel.target().equals(target)) {
                total += parcel.amount();
            }
        }
        return total;
    }

    @Override
    public int comparatorSignal() {
        return LibationUtils.comparatorSignal(this.getWater(), this.capacity());
    }

    /**
     * @return true if the second position lies within the reach of a jar at the first: the sphere of radius
     * {@link #RANGE}, centre to centre.
     */
    public static boolean withinRange(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX();
        int dy = to.getY() - from.getY();
        int dz = to.getZ() - from.getZ();
        return dx * dx + dy * dy + dz * dz <= RANGE_SQR;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            SeepJarIndex.get(serverLevel).register(this.worldPosition);
            this.needsScan = true;
            this.cacheInvalidated = false;
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel serverLevel) {
            SeepJarIndex.get(serverLevel).unregister(this.worldPosition);
        }
        this.targets.clear();
        this.pendingChecks.clear();
    }

    /**
     * Queues a check of one position, asked for by the {@link SeepJarIndex} after a block near this jar changed. The
     * check itself runs on the next tick, when the change has settled.
     */
    public void queueTargetCheck(BlockPos pos) {
        this.pendingChecks.add(pos.immutable());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SeepJarBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.serverTick((ServerLevel) level);
        blockEntity.sync.tick();
    }

    private void serverTick(ServerLevel level) {
        this.processPendingChecks(level);
        if (this.cacheInvalidated) {
            this.cacheInvalidated = false;
            this.refreshTargets(level);
        }
        if (this.needsScan || level.getGameTime() >= this.nextRescanTick) {
            this.needsScan = false;
            this.scanTargets(level);
            this.nextRescanTick = level.getGameTime() + RESCAN_INTERVAL + this.rescanStagger();
        }
        this.deliverDue(level);
        if (++this.tickCounter % CYCLE_TICKS != 0) {
            return;
        }
        if (this.getWater() < this.capacity()) {
            try (Transaction transaction = Transaction.open(null)) {
                this.water.insert(0, FluidResource.of(Fluids.WATER), this.seepRate(), transaction);
                transaction.commit();
            }
        }
        this.cycleSend(level);
    }

    /**
     * A deterministic per-jar offset within half a rescan interval, so jars placed together do not all rescan on the
     * same tick.
     */
    private int rescanStagger() {
        long hash = this.worldPosition.asLong() * 0x9E3779B97F4A7C15L;
        hash ^= hash >>> 33;
        return (int) Math.floorMod(hash, RESCAN_INTERVAL / 2);
    }

    /**
     * Checks each position the index queued, adding it as a receiver when it accepts water and dropping it when it no
     * longer does. One position per check: no volume is scanned here.
     */
    private void processPendingChecks(ServerLevel level) {
        if (this.pendingChecks.isEmpty()) {
            return;
        }
        List<BlockPos> pending = new ArrayList<>(this.pendingChecks);
        this.pendingChecks.clear();
        for (BlockPos pos : pending) {
            this.checkPosition(level, pos);
        }
    }

    /**
     * Refreshes every cached receiver after a capability invalidation, dropping the receivers whose handler is gone
     * and re-probing their position at once, since whatever replaced them might accept water through another face.
     * A receiver that is merely full keeps its cache: {@code getCapability} still resolves, it just takes nothing
     * until it drains.
     */
    private void refreshTargets(ServerLevel level) {
        List<BlockPos> gone = new ArrayList<>();
        for (Target target : this.targets.values()) {
            if (target.cache().getCapability() == null) {
                gone.add(target.pos());
            }
        }
        for (BlockPos pos : gone) {
            this.targets.remove(pos);
            this.checkPosition(level, pos);
        }
    }

    /**
     * A full scan of the sphere of radius {@link #RANGE}: the rare discovery pass. Existing receivers keep their cache
     * when the handler still resolves; every other candidate is probed for a water-accepting fluid capability.
     * Positions in unloaded chunks are skipped and picked up by a later scan once their chunk loads.
     */
    private void scanTargets(ServerLevel level) {
        Map<BlockPos, Target> found = new LinkedHashMap<>();
        BlockPos origin = this.worldPosition;
        for (int dx = -RANGE; dx <= RANGE; dx++) {
            for (int dy = -RANGE; dy <= RANGE; dy++) {
                for (int dz = -RANGE; dz <= RANGE; dz++) {
                    if (dx * dx + dy * dy + dz * dz > RANGE_SQR || (dx == 0 && dy == 0 && dz == 0)) {
                        continue;
                    }
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (!level.isLoaded(pos)) {
                        continue;
                    }
                    Target kept = this.targets.get(pos);
                    if (kept != null && kept.cache().getCapability() != null) {
                        found.put(pos, kept);
                        continue;
                    }
                    this.probeInto(level, pos, found);
                }
            }
        }
        this.targets.clear();
        this.targets.putAll(found);
    }

    /**
     * Checks one position: keeps a cached receiver that still resolves, drops one that does not, and otherwise probes
     * the position for a water-accepting fluid capability. Other seep jars are never receivers.
     */
    private void checkPosition(ServerLevel level, BlockPos pos) {
        if (pos.equals(this.worldPosition) || !withinRange(this.worldPosition, pos) || !level.isLoaded(pos)) {
            this.targets.remove(pos);
            return;
        }
        Target kept = this.targets.get(pos);
        if (kept != null && kept.cache().getCapability() != null) {
            return;
        }
        this.targets.remove(pos);
        Map<BlockPos, Target> found = new LinkedHashMap<>();
        this.probeInto(level, pos, found);
        this.targets.putAll(found);
    }

    /**
     * Probes one position for a fluid capability that accepts water, and puts a cached receiver into the sink when one
     * is found. Air, plain blocks without a handler and other seep jars are skipped without a probe.
     */
    private void probeInto(ServerLevel level, BlockPos pos, Map<BlockPos, Target> sink) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof SeepJarBlock) {
            return;
        }
        int contextIndex = this.probeContext(level, pos);
        if (contextIndex >= 0) {
            sink.put(pos, this.createTarget(level, pos, contextIndex));
        }
    }

    /**
     * @return the index into the probe contexts (the last index is the side-less query) through which the block at the
     * position exposes a fluid capability that simulate-accepts water, or -1 when it exposes none that does.
     */
    private int probeContext(ServerLevel level, BlockPos pos) {
        for (int index = 0; index <= PROBE_CONTEXTS.length; index++) {
            Direction context = index < PROBE_CONTEXTS.length ? PROBE_CONTEXTS[index] : null;
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, context);
            if (handler == null || handler == this.fluidCapability) {
                continue;
            }
            if (this.acceptsWater(handler)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * Simulates inserting a bucket of water: the transaction is closed without committing, so nothing moves. A bucket
     * is probed because coarse receivers such as a cauldron only take whole increments of one.
     */
    private boolean acceptsWater(ResourceHandler<FluidResource> handler) {
        try (Transaction transaction = Transaction.open(null)) {
            return handler.insert(FluidResource.of(Fluids.WATER), PROBE_AMOUNT, transaction) > 0;
        }
    }

    private Target createTarget(ServerLevel level, BlockPos pos, int contextIndex) {
        Direction context = contextIndex < PROBE_CONTEXTS.length ? PROBE_CONTEXTS[contextIndex] : null;
        BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> cache = BlockCapabilityCache.create(
                Capabilities.Fluid.BLOCK, level, pos, context,
                () -> !this.isRemoved(),
                () -> this.cacheInvalidated = true);
        return new Target(pos.immutable(), context, contextIndex, cache);
    }

    /**
     * One seeping cycle's send, under the hysteresis of {@link #streaming}: a dry jar gathers water unsent until it
     * holds {@link #RESUME_THRESHOLD} mB, then streams normally until a send empties the tank and it runs dry again.
     * A send that finds the tank empty stops the stream at once.
     */
    private void cycleSend(ServerLevel level) {
        if (!this.streaming && this.getWater() >= RESUME_THRESHOLD) {
            this.streaming = true;
        }
        Map<BlockPos, Integer> launched = Map.of();
        if (this.streaming) {
            if (this.getWater() <= 0) {
                this.streaming = false;
            } else {
                launched = this.launchWater(level);
                if (!launched.isEmpty() && this.getWater() <= 0) {
                    this.streaming = false;
                }
            }
        }
        this.updateStreams(launched);
    }

    /**
     * Splits the stored water evenly over the cached receivers, in a rotating order, and launches each share into its
     * stream: deducted from the tank now, delivered after the stream's travel time, see {@link #deliverDue}. A share a
     * receiver cannot simulate-accept now stays in the pool for the receivers after it in the same cycle, and a receiver
     * whose handler has gone is dropped.
     *
     * @return the flow per receiver launched this cycle, in the order they were launched.
     */
    private Map<BlockPos, Integer> launchWater(ServerLevel level) {
        Map<BlockPos, Integer> launched = new LinkedHashMap<>();
        if (this.getWater() <= 0 || this.targets.isEmpty()) {
            return launched;
        }
        List<Target> pending = new ArrayList<>(this.targets.values());
        int start = Math.floorMod(this.roundRobin++, pending.size());
        List<Target> ordered = new ArrayList<>(pending.subList(start, pending.size()));
        ordered.addAll(pending.subList(0, start));

        List<BlockPos> gone = new ArrayList<>();
        int remaining = this.getWater();
        for (int index = 0; index < ordered.size() && remaining > 0; index++) {
            Target target = ordered.get(index);
            ResourceHandler<FluidResource> handler = target.cache().getCapability();
            if (handler == null) {
                gone.add(target.pos());
                continue;
            }
            int share = Math.max(1, remaining / (ordered.size() - index));
            int accepted = this.simulateInsert(handler, share);
            if (accepted <= 0) {
                continue;
            }
            int deducted;
            try (Transaction transaction = Transaction.open(null)) {
                deducted = this.water.extract(0, FluidResource.of(Fluids.WATER), accepted, transaction);
                transaction.commit();
            }
            if (deducted <= 0) {
                continue;
            }
            long arrival = level.getGameTime()
                    + SeepStreamPath.travelTicks(this.worldPosition, target.pos());
            this.inFlight.add(new PendingDelivery(target.pos(), deducted, arrival, target.contextIndex()));
            launched.put(target.pos(), deducted);
            remaining -= deducted;
        }
        gone.forEach(this.targets::remove);
        if (!launched.isEmpty()) {
            this.setChanged();
        }
        return launched;
    }

    /**
     * Simulates inserting water into a receiver: the transaction is closed without committing, so nothing moves. The
     * parcel is only launched for what the receiver would take now; what it can take on arrival is decided then.
     */
    private int simulateInsert(ResourceHandler<FluidResource> handler, int amount) {
        try (Transaction transaction = Transaction.open(null)) {
            return handler.insert(FluidResource.of(Fluids.WATER), amount, transaction);
        }
    }

    /**
     * Delivers every parcel whose travel time has passed, on any tick and not only on send cycles: parcels keep
     * arriving while the stream runs, and what is still in flight arrives after it stops, until the tail has drained.
     * A parcel for a receiver in an unloaded chunk waits for that chunk; one that arrives after the jar's own chunk
     * reloaded is simply delivered late, on the first tick again. Water a receiver cannot take returns to the tank.
     */
    private void deliverDue(ServerLevel level) {
        if (this.inFlight.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        boolean changed = false;
        Iterator<PendingDelivery> parcels = this.inFlight.iterator();
        while (parcels.hasNext()) {
            PendingDelivery parcel = parcels.next();
            if (parcel.arrivalTick() > now || !level.isLoaded(parcel.target())) {
                continue;
            }
            int inserted = this.insertIntoReceiver(level, parcel);
            int remainder = parcel.amount() - inserted;
            if (remainder > 0) {
                this.returnToTank(remainder);
            }
            parcels.remove();
            changed = true;
        }
        if (changed) {
            this.setChanged();
        }
    }

    /**
     * Inserts one arriving parcel into its receiver, through the cached handler when it still resolves and otherwise
     * through a fresh query of the receiver's position, its launch face first.
     *
     * @return the water the receiver took, which may be less than the parcel when it has filled up in the meantime.
     */
    private int insertIntoReceiver(ServerLevel level, PendingDelivery parcel) {
        Target target = this.targets.get(parcel.target());
        if (target != null) {
            ResourceHandler<FluidResource> handler = target.cache().getCapability();
            if (handler != null) {
                return this.insertCommitted(handler, parcel.amount());
            }
        }
        if (level.getBlockState(parcel.target()).getBlock() instanceof SeepJarBlock) {
            return 0;
        }
        for (int offset = 0; offset <= PROBE_CONTEXTS.length; offset++) {
            int contextIndex = (parcel.contextIndex() + offset) % (PROBE_CONTEXTS.length + 1);
            Direction context = contextIndex < PROBE_CONTEXTS.length ? PROBE_CONTEXTS[contextIndex] : null;
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, parcel.target(), context);
            if (handler == null || handler == this.fluidCapability) {
                continue;
            }
            int inserted = this.insertCommitted(handler, parcel.amount());
            if (inserted > 0) {
                return inserted;
            }
        }
        return 0;
    }

    private int insertCommitted(ResourceHandler<FluidResource> handler, int amount) {
        try (Transaction transaction = Transaction.open(null)) {
            int inserted = handler.insert(FluidResource.of(Fluids.WATER), amount, transaction);
            transaction.commit();
            return inserted;
        }
    }

    /**
     * Puts water that arrived at a receiver which could not take it back into the tank. What the tank cannot hold is
     * lost: the parcel has flown, and there is nowhere sensible left for it.
     */
    private void returnToTank(int amount) {
        try (Transaction transaction = Transaction.open(null)) {
            this.water.insert(0, FluidResource.of(Fluids.WATER), amount, transaction);
            transaction.commit();
        }
    }

    /**
     * Records the receivers of the last send cycle and their flows. The synced state changes, and a sync is requested,
     * only when the set of receivers changes or a flow changes meaningfully — by at least a
     * {@link #STREAM_RADIUS_SYNC_STEP} of drawn stream radius; smaller changes keep the synced flows and ride along on
     * the water syncs of the tank without asking for a stream sync of their own.
     */
    private void updateStreams(Map<BlockPos, Integer> launched) {
        List<BlockPos> sorted = new ArrayList<>(launched.keySet());
        sorted.sort(null);
        Map<BlockPos, Integer> flows = new LinkedHashMap<>();
        for (BlockPos target : sorted) {
            flows.put(target, launched.get(target));
        }
        boolean meaningful = !new LinkedHashSet<>(sorted).equals(new LinkedHashSet<>(this.streamTargets));
        if (!meaningful) {
            for (BlockPos target : sorted) {
                Integer synced = this.streamFlows.get(target);
                if (synced == null
                        || Math.abs(SeepStreamPath.streamRadius(flows.get(target)) - SeepStreamPath.streamRadius(synced))
                                >= STREAM_RADIUS_SYNC_STEP) {
                    meaningful = true;
                    break;
                }
            }
        }
        if (!meaningful) {
            return;
        }
        this.streamTargets = List.copyOf(sorted);
        this.streamFlows = Map.copyOf(flows);
        this.streamFlow = flows.values().stream().mapToInt(Integer::intValue).sum();
        this.sync.requestSync();
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (this.level.isClientSide()) {
            return held.is(Items.BUCKET) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (held.is(Items.BUCKET)) {
            return this.useEmptyBucket(player, hand);
        }
        if (!FluidUtil.getFirstStackContained(held).isEmpty()) {
            LibationUtils.message(player, "message.principiamagica.seep_jar.extract_only");
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * An empty bucket takes exactly 1000 mB when the tank holds that much, or nothing with a message when it does not.
     */
    private InteractionResult useEmptyBucket(Player player, InteractionHand hand) {
        if (this.getWater() < 1000) {
            LibationUtils.message(player, "message.principiamagica.seep_jar.not_enough_water");
            return InteractionResult.SUCCESS;
        }
        try (Transaction transaction = Transaction.open(null)) {
            int taken = this.water.extract(0, FluidResource.of(Fluids.WATER), 1000, transaction);
            if (taken != 1000) {
                return InteractionResult.SUCCESS;
            }
            if (!player.hasInfiniteMaterials()) {
                player.getItemInHand(hand).shrink(1);
            }
            PlayerInventoryWrapper.of(player).placeItemBackInInventory(ItemResource.of(new ItemStack(Items.WATER_BUCKET)), 1, transaction);
            transaction.commit();
        }
        this.level.playSound(null, this.worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        this.sync.syncNow();
        return InteractionResult.SUCCESS;
    }

    /**
     * Restores the imbuement and water that a broken seep jar kept in its item. A stored libation is ignored: a seep
     * jar never holds one.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.imbuement = Imbuement.of(components.get(DataComponentRegistry.IMBUEMENT.get()));
        int water = components.getOrDefault(DataComponentRegistry.STORED_WATER.get(), 0);
        if (water > 0) {
            try (Transaction transaction = Transaction.open(null)) {
                this.water.insert(0, FluidResource.of(Fluids.WATER), Math.min(water, this.capacity()), transaction);
                transaction.commit();
            }
        }
    }

    /**
     * Keeps the imbuement and the seeped water, so a broken seep jar does not lose them. Water still in flight in its
     * streams is kept with it, in the item's stored water up to the tank capacity: the block is gone, so its parcels
     * can no longer arrive anywhere.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.imbuement.links().isEmpty()) {
            components.set(DataComponentRegistry.IMBUEMENT.get(), this.imbuement);
        }
        int stored = Math.min(this.capacity(), this.getWater() + this.inFlightWater());
        this.inFlight.clear();
        if (stored > 0) {
            components.set(DataComponentRegistry.STORED_WATER.get(), stored);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.imbuement = Imbuement.of(input.read("imbuement", Imbuement.CODEC).orElse(null));
        this.water.deserialize(input.childOrEmpty("water"));
        List<BlockPos> streams = input.listOrEmpty("stream_targets", BlockPos.CODEC).stream()
                .map(BlockPos::immutable)
                .toList();
        this.streamTargets = streams;
        this.streamFlow = input.getIntOr("stream_flow", 0);
        Map<BlockPos, Integer> flows = new LinkedHashMap<>();
        for (StreamFlow flow : input.listOrEmpty("stream_flows", StreamFlow.CODEC)) {
            flows.put(flow.target(), flow.flow());
        }
        if (flows.isEmpty() && !streams.isEmpty() && this.streamFlow > 0) {
            // A save from before the per-receiver flows: the total is all it kept, so split it evenly.
            int share = this.streamFlow / streams.size();
            for (BlockPos target : streams) {
                flows.put(target, share);
            }
        }
        this.streamFlows = Map.copyOf(flows);
        this.streaming = input.getBooleanOr("streaming", false);
        this.inFlight.clear();
        this.inFlight.addAll(input.listOrEmpty("in_flight", PendingDelivery.CODEC).stream().toList());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.imbuement.links().isEmpty()) {
            output.store("imbuement", Imbuement.CODEC, this.imbuement);
        }
        this.water.serialize(output.child("water"));
        var streams = output.list("stream_targets", BlockPos.CODEC);
        for (BlockPos target : this.streamTargets) {
            streams.add(target);
        }
        output.putInt("stream_flow", this.streamFlow);
        var flows = output.list("stream_flows", StreamFlow.CODEC);
        for (Map.Entry<BlockPos, Integer> flow : this.streamFlows.entrySet()) {
            flows.add(new StreamFlow(flow.getKey(), flow.getValue()));
        }
        output.putBoolean("streaming", this.streaming);
        var parcels = output.list("in_flight", PendingDelivery.CODEC);
        for (PendingDelivery parcel : this.inFlight) {
            parcels.add(parcel);
        }
    }

    /**
     * Holds the seeped water. Only water is accepted, and the capacity grows with the Silt of the imbuement.
     * Water that appears or runs out syncs at once, level changes are requested.
     */
    private final class WaterHandler extends FixedSizeFluidStacksResourceHandler {
        private WaterHandler() {
            super(1, BASE_CAPACITY);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.getFluid() == Fluids.WATER;
        }

        @Override
        protected int getCapacity(int index, FluidResource resource) {
            return SeepJarBlockEntity.this.capacity();
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            if (SeepJarBlockEntity.this.getWater() == 0) {
                // An empty tank has run dry, however it emptied: a send, a bucket or a pipe. The stream resumes
                // only once the tank holds RESUME_THRESHOLD again, see cycleSend.
                SeepJarBlockEntity.this.streaming = false;
            }
            boolean emptinessChanged = previousContents.isEmpty() != (SeepJarBlockEntity.this.getWater() == 0);
            if (emptinessChanged) {
                SeepJarBlockEntity.this.sync.syncNow();
            } else {
                SeepJarBlockEntity.this.sync.requestSync();
            }
        }
    }

    /**
     * Exposes the tank for extraction only: pipes and buckets take water out, nothing pours in.
     */
    private static final class ExtractOnlyResourceHandler extends DelegatingResourceHandler<FluidResource> {
        private ExtractOnlyResourceHandler(ResourceHandler<FluidResource> delegate) {
            super(delegate);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    }
}
