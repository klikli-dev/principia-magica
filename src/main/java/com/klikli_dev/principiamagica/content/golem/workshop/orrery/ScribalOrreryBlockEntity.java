// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopResearch;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The block entity of a scribal orrery. It keeps the cached bounded scan of the water clocks and rings around it, refreshed about once a second
 * and at once when one is placed or removed, and assigns one active order of the linked workshop to each surrounding water clock. The assignment
 * and the clocks' progress are recomputed from the world and the workshop, never saved as truth, so a reload cannot leave it stale.
 */
public class ScribalOrreryBlockEntity extends BlockEntity {

    /**
     * The ticks between two scans of the surroundings.
     */
    public static final int SCAN_INTERVAL = 20;

    /**
     * The ticks between two updates of the water clock tracking.
     */
    public static final int LIGHT_INTERVAL = 10;

    private OrreryCapacity.Scan scan = OrreryCapacity.Scan.EMPTY;
    private boolean scanValid = false;
    private long lastScanTime = 0L;
    private boolean dirty = true;
    private boolean lightValid = false;
    private long lastLightTime = 0L;
    private static final String ACTIVE_ORDERS_KEY = "active_orders";
    private static final String RESEARCH_LEVEL_KEY = "research_level";
    /**
     * The synced number of active orders, so the renderer spins faster. Kept only as a client hint and recomputed from the world.
     */
    private int activeOrders = 0;
    /**
     * The synced planning research level of the linked workshop's owner (0, 1 or 2), so the client can preview capacity without asking the server.
     */
    private int researchLevel = 0;
    /**
     * The client-side eased spin factor, starting at the normal speed and easing towards {@link OrreryAnimation#ACTIVE_SPIN_FACTOR} while orders
     * are active.
     */
    private float spinFactor = 1.0F;
    private float previousCoreSpinDegrees;
    private float coreSpinDegrees;
    private float previousInnerRingSpinDegrees;
    private float innerRingSpinDegrees;
    private float previousOuterRingSpinDegrees;
    private float outerRingSpinDegrees;

    public ScribalOrreryBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SCRIBAL_ORRERY.get(), pos, state);
        float initialSpin = OrreryAnimation.wrapDegrees(OrreryAnimation.phase(pos) * 360.0F);
        this.previousCoreSpinDegrees = initialSpin;
        this.coreSpinDegrees = initialSpin;
        this.previousInnerRingSpinDegrees = initialSpin;
        this.innerRingSpinDegrees = initialSpin;
        this.previousOuterRingSpinDegrees = initialSpin;
        this.outerRingSpinDegrees = initialSpin;
    }

    /**
     * @return the cached scan of the water clocks and rings around the orrery, refreshed when due or dirty. Never loads a chunk.
     */
    public OrreryCapacity.Scan scan(Level level) {
        long now = level.getGameTime();
        if (!this.scanValid || this.dirty || now < this.lastScanTime || now - this.lastScanTime >= SCAN_INTERVAL) {
            this.refreshScan(level, now);
        }
        return this.scan;
    }

    /**
     * Drops the cached scan so the next query rescans. The client calls this when a water clock or ring around an orrery is added or removed.
     */
    public void invalidateScanCache() {
        this.scanValid = false;
        this.dirty = true;
    }

    /**
     * Scans at once and updates the water clocks, for a water clock or ring placed or removed nearby.
     */
    public void refreshNow(ServerLevel level) {
        long now = level.getGameTime();
        this.refreshScan(level, now);
        this.updateLights(level);
        this.lightValid = true;
        this.lastLightTime = now;
    }

    private void refreshScan(Level level, long now) {
        this.scan = OrreryCapacity.scan(level, this.worldPosition);
        this.scanValid = true;
        this.lastScanTime = now;
        this.dirty = false;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ScribalOrreryBlockEntity orrery) {
        if (level.isClientSide()) {
            orrery.tickClientSpin();
            return;
        }
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        long now = level.getGameTime();
        if (!orrery.scanValid || orrery.dirty || now < orrery.lastScanTime || now - orrery.lastScanTime >= SCAN_INTERVAL) {
            orrery.refreshScan(server, now);
            orrery.lightValid = false;
        }
        if (!orrery.lightValid || now < orrery.lastLightTime || now - orrery.lastLightTime >= LIGHT_INTERVAL) {
            orrery.updateLights(server);
            orrery.lightValid = true;
            orrery.lastLightTime = now;
        }
    }

    private void updateLights(ServerLevel level) {
        this.updateClocks(level);
        int active = activeOrders(level, this.worldPosition);
        int research = researchLevel(level, this.worldPosition);
        this.updateSyncValues(level, active, research);
    }

    /**
     * Assigns the workshop's active orders to the surrounding water clocks and updates each clock's target progress and light. Existing
     * assignments stay while their order runs, so no order hops between clocks when another ends.
     */
    private void updateClocks(ServerLevel level) {
        List<BlockPos> clocks = this.scan.clockPositions();
        Optional<Workshop> found = workshopAt(level, this.worldPosition);
        if (found.isEmpty()) {
            clearClocks(level, clocks);
            return;
        }
        Workshop workshop = found.get();
        Workshops data = Workshops.of(level);
        List<UUID> activeOrders = data.productions().stream()
                .filter(production -> production.workshop().equals(workshop.id()))
                .filter(production -> production.stage() == Production.Stage.CRAFTING
                        || production.stage() == Production.Stage.DELIVERING)
                .map(Production::order)
                .sorted()
                .toList();
        Map<BlockPos, UUID> current = new HashMap<>();
        for (BlockPos clockPos : clocks) {
            if (level.isLoaded(clockPos) && level.getBlockEntity(clockPos) instanceof WaterClockBlockEntity clock) {
                clock.assignedOrder().ifPresent(orderId -> current.put(clockPos, orderId));
            }
        }
        Map<BlockPos, UUID> assignment = OrreryCapacity.assignOrders(clocks, activeOrders, current);
        for (BlockPos clockPos : clocks) {
            if (!level.isLoaded(clockPos) || !(level.getBlockEntity(clockPos) instanceof WaterClockBlockEntity clock)) {
                continue;
            }
            UUID orderId = assignment.get(clockPos);
            if (orderId == null) {
                clock.clearTracking(level);
                continue;
            }
            Production production = data.production(orderId).orElse(null);
            if (production == null || production.stage() != Production.Stage.CRAFTING
                    && production.stage() != Production.Stage.DELIVERING) {
                clock.clearTracking(level);
                continue;
            }
            ItemStack item = workshop.order(orderId).map(Order::result)
                    .orElseGet(() -> production.plan().target()).copyWithCount(1);
            clock.track(level, orderId, item, WaterClockBlockEntity.progressOf(production));
        }
    }

    private static void clearClocks(ServerLevel level, List<BlockPos> clocks) {
        for (BlockPos clockPos : clocks) {
            if (level.isLoaded(clockPos) && level.getBlockEntity(clockPos) instanceof WaterClockBlockEntity clock) {
                clock.clearTracking(level);
            }
        }
    }

    /**
     * Advances the client-side spin angles by one tick. Called only on the client, so a paused client stops advancing without touching the angles
     * or the eased speed, and the renderer interpolates between the last two ticks.
     */
    private void tickClientSpin() {
        this.spinFactor = OrreryAnimation.easeSpinFactor(this.spinFactor, this.activeOrders > 0);
        this.previousCoreSpinDegrees = this.coreSpinDegrees;
        this.coreSpinDegrees = OrreryAnimation.advanceSpinDegrees(this.previousCoreSpinDegrees,
                OrreryAnimation.CORE_DEGREES_PER_SECOND, this.spinFactor);
        this.previousInnerRingSpinDegrees = this.innerRingSpinDegrees;
        this.innerRingSpinDegrees = OrreryAnimation.advanceSpinDegrees(this.previousInnerRingSpinDegrees,
                OrreryAnimation.INNER_DEGREES_PER_SECOND, this.spinFactor);
        this.previousOuterRingSpinDegrees = this.outerRingSpinDegrees;
        this.outerRingSpinDegrees = OrreryAnimation.advanceSpinDegrees(this.previousOuterRingSpinDegrees,
                OrreryAnimation.OUTER_DEGREES_PER_SECOND, this.spinFactor);
    }

    public float coreAngleDegrees(float partialTicks) {
        return OrreryAnimation.interpolateDegrees(this.previousCoreSpinDegrees, this.coreSpinDegrees, partialTicks);
    }

    public float innerRingAngleDegrees(float partialTicks) {
        return OrreryAnimation.interpolateDegrees(this.previousInnerRingSpinDegrees, this.innerRingSpinDegrees, partialTicks);
    }

    public float outerRingAngleDegrees(float partialTicks) {
        return OrreryAnimation.interpolateDegrees(this.previousOuterRingSpinDegrees, this.outerRingSpinDegrees, partialTicks);
    }

    private void updateSyncValues(ServerLevel level, int newActiveOrders, int newResearchLevel) {
        if (this.activeOrders == newActiveOrders && this.researchLevel == newResearchLevel) {
            return;
        }
        this.activeOrders = newActiveOrders;
        this.researchLevel = newResearchLevel;
        level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void refreshSyncValues(ServerLevel level) {
        this.activeOrders = activeOrders(level, this.worldPosition);
        this.researchLevel = researchLevel(level, this.worldPosition);
    }

    /**
     * @return the active parallel orders of the workshop this orrery is linked to, for the client renderer's spin speed
     */
    public int activeOrders() {
        return this.activeOrders;
    }

    /**
     * @return the synced planning research level of the linked workshop's owner (0, 1 or 2), for the client capacity preview
     */
    public int researchLevel() {
        return this.researchLevel;
    }

    private static Optional<Workshop> workshopAt(ServerLevel level, BlockPos orreryPos) {
        for (Workshop workshop : Workshops.of(level).all()) {
            if (workshop.partAt(orreryPos).filter(part -> part.kind() == PartKind.ORRERY).isPresent()) {
                return Optional.of(workshop);
            }
        }
        return Optional.empty();
    }

    private static int researchLevel(ServerLevel level, BlockPos orreryPos) {
        return workshopAt(level, orreryPos).map(workshop -> WorkshopResearch.levelOf(level, workshop)).orElse(0);
    }

    private static int activeOrders(ServerLevel level, BlockPos orreryPos) {
        return workshopAt(level, orreryPos).map(workshop -> Productions.activeIn(level, workshop.id())).orElse(0);
    }

    /**
     * Tells the orreries in range that a water clock or ring around them was placed or removed, so they scan and update at once.
     */
    public static void notifyNearby(Level level, BlockPos partPos) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        for (int dy = -OrreryCapacity.ABOVE_RANGE; dy <= OrreryCapacity.BELOW_RANGE; dy++) {
            for (int dx = -OrreryCapacity.HORIZONTAL_RANGE; dx <= OrreryCapacity.HORIZONTAL_RANGE; dx++) {
                for (int dz = -OrreryCapacity.HORIZONTAL_RANGE; dz <= OrreryCapacity.HORIZONTAL_RANGE; dz++) {
                    BlockPos orreryPos = partPos.offset(dx, dy, dz);
                    if (!server.isLoaded(orreryPos) || !(server.getBlockState(orreryPos).getBlock() instanceof ScribalOrreryBlock)) {
                        continue;
                    }
                    if (server.getBlockEntity(orreryPos) instanceof ScribalOrreryBlockEntity orrery) {
                        orrery.refreshNow(server);
                    }
                }
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // The surroundings and the active orders may have changed while the chunk was unloaded. The first tick rescans and relights.
        this.dirty = true;
        this.scanValid = false;
        this.lightValid = false;
    }

    /**
     * The client gets the spin hint and the owner's research cap with the chunk and with every update.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        if (this.level instanceof ServerLevel server) {
            this.refreshSyncValues(server);
        }
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.activeOrders = input.getIntOr(ACTIVE_ORDERS_KEY, 0);
        this.researchLevel = input.getIntOr(RESEARCH_LEVEL_KEY, 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt(ACTIVE_ORDERS_KEY, this.activeOrders);
        output.putInt(RESEARCH_LEVEL_KEY, this.researchLevel);
    }

    /**
     * An orrery that is gone clears the water clocks around it at once. Running orders are not touched: losing the orrery only lowers the
     * capacity for new starts.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level instanceof ServerLevel server) {
            OrreryCapacity.Scan fresh = OrreryCapacity.scan(server, pos);
            Set<BlockPos> affected = new HashSet<>(fresh.clockPositions());
            affected.addAll(this.scan.clockPositions());
            for (BlockPos clockPos : affected) {
                if (server.isLoaded(clockPos) && server.getBlockEntity(clockPos) instanceof WaterClockBlockEntity clock) {
                    clock.clearTracking(server);
                }
            }
        }
        super.preRemoveSideEffects(pos, state);
    }
}
