// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.libation.PrincipleDripOptions;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The block entity of a water clock. The orrery assigns one active order of its workshop to each clock and updates the clock's target progress;
 * the clock reports the assigned order, tracked item and progress to the client. The client eases its displayed progress towards that target so
 * the water, float, pointer and gear move without jumps and drain smoothly when the order ends. The block entity also keeps its own light honest:
 * it checks against the world once in a while, so a dropped orrery, an unlinked workshop or a reload cannot leave a stale clock.
 */
public class WaterClockBlockEntity extends BlockEntity {

    public static final int CHECK_INTERVAL = 20;
    /**
     * A progress change is only synced when the target moved by at least this much, or reached the start or end of the rise.
     */
    public static final float PROGRESS_SYNC_STEP = 0.01F;

    private static final String ORDER_KEY = "order";
    private static final String PROGRESS_KEY = "progress";
    private static final String ITEM_KEY = "item";

    private static final int DRIP_PARTICLE_INTERVAL = 16;
    private static final int DRIP_SOUND_INTERVAL = 277;
    private static final double SPOUT_OFFSET = 6.5 / 16.0;
    private static final double SPOUT_HEIGHT = 3.75 / 16.0;
    /**
     * The water surface of the small catch bowl under the spout, in pixels above the block bottom.
     */
    private static final double CATCH_BOWL_WATER_HEIGHT = 2.4 / 16.0;
    private static final int DRIP_COLOR = 0x9BE8DC;
    private static final float DRIP_SIZE = 0.7F;

    @Nullable
    private UUID assignedOrder;
    private float progressTarget;
    private ItemStack trackedItem = ItemStack.EMPTY;
    private boolean clientProgressInitialized;
    private float displayedProgress;
    private float previousDisplayedProgress;

    public WaterClockBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.WATER_CLOCK.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, WaterClockBlockEntity clock) {
        if (level.isClientSide()) {
            clock.tickClientProgress();
            return;
        }
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (state.getValue(WaterClockBlock.TRACKING)) {
            clock.emitLife(server, pos, state);
        }
        if (Math.floorMod(level.getGameTime() + pos.asLong(), CHECK_INTERVAL) == 0) {
            clock.validate(server, pos, state);
        }
    }

    private void tickClientProgress() {
        this.previousDisplayedProgress = this.displayedProgress;
        this.displayedProgress = OrreryAnimation.easeProgress(this.displayedProgress, this.progressTarget);
    }

    private void emitLife(ServerLevel server, BlockPos pos, BlockState state) {
        long phase = server.getGameTime() + pos.asLong();
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (Math.floorMod(phase, DRIP_PARTICLE_INTERVAL) == 0) {
            Vec3 spout = spoutPosition(pos, facing);
            server.sendParticles(new PrincipleDripOptions(DRIP_COLOR, (float) (pos.getY() + CATCH_BOWL_WATER_HEIGHT), DRIP_SIZE),
                    spout.x, spout.y, spout.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (Math.floorMod(phase, DRIP_SOUND_INTERVAL) == 0) {
            Vec3 spout = spoutPosition(pos, facing);
            server.playSound(null, spout.x, spout.y, spout.z, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS,
                    0.06F, 1.35F + server.getRandom().nextFloat() * 0.2F);
        }
    }

    /**
     * @return the point at the spout tip of a water clock with the given facing
     */
    public static Vec3 spoutPosition(BlockPos pos, Direction facing) {
        return new Vec3(pos.getX() + 0.5 + facing.getStepX() * SPOUT_OFFSET,
                pos.getY() + SPOUT_HEIGHT,
                pos.getZ() + 0.5 + facing.getStepZ() * SPOUT_OFFSET);
    }

    /**
     * The server check that keeps a clock honest without the orrery: when its assigned order is no longer active, or no loaded orrery that
     * counts it belongs to a workshop with that order, it clears the clock and lets it drain.
     */
    private void validate(ServerLevel level, BlockPos pos, BlockState state) {
        boolean trackingState = state.getValue(WaterClockBlock.TRACKING);
        if (this.assignedOrder == null || !trackingState) {
            if (trackingState || this.assignedOrder != null || !this.trackedItem.isEmpty() || this.progressTarget != 0.0F) {
                this.clearTracking(level);
            }
            return;
        }
        Active active = findActive(level, pos, this.assignedOrder);
        if (active == null) {
            this.clearTracking(level);
            return;
        }
        this.track(level, active.orderId(), active.item(), active.progress());
    }

    private record Active(UUID orderId, ItemStack item, float progress) {
    }

    private static @Nullable Active findActive(ServerLevel level, BlockPos clockPos, UUID orderId) {
        Workshops data = Workshops.of(level);
        for (int dy = -OrreryCapacity.ABOVE_RANGE; dy <= OrreryCapacity.BELOW_RANGE; dy++) {
            for (int dx = -OrreryCapacity.HORIZONTAL_RANGE; dx <= OrreryCapacity.HORIZONTAL_RANGE; dx++) {
                for (int dz = -OrreryCapacity.HORIZONTAL_RANGE; dz <= OrreryCapacity.HORIZONTAL_RANGE; dz++) {
                    BlockPos orreryPos = clockPos.offset(dx, dy, dz);
                    if (!level.isLoaded(orreryPos) || !(level.getBlockState(orreryPos).getBlock() instanceof ScribalOrreryBlock)) {
                        continue;
                    }
                    if (!(level.getBlockEntity(orreryPos) instanceof ScribalOrreryBlockEntity orrery)) {
                        continue;
                    }
                    if (!orrery.scan(level).clockPositions().contains(clockPos)) {
                        continue;
                    }
                    Optional<Workshop> workshop = rightWorkshop(level, orreryPos);
                    if (workshop.isEmpty()) {
                        continue;
                    }
                    Production production = data.production(orderId).orElse(null);
                    if (production == null || !production.workshop().equals(workshop.get().id()) || !isActiveStage(production)) {
                        continue;
                    }
                    ItemStack item = workshop.get().order(orderId).map(Order::result)
                            .orElseGet(() -> production.plan().target()).copyWithCount(1);
                    return new Active(orderId, item, progressOf(production));
                }
            }
        }
        return null;
    }

    /**
     * @return whether an orrery is loaded in range and counts this water clock, linked or not
     */
    public static boolean hasOrreryInRange(Level level, BlockPos clockPos) {
        for (int dy = -OrreryCapacity.ABOVE_RANGE; dy <= OrreryCapacity.BELOW_RANGE; dy++) {
            for (int dx = -OrreryCapacity.HORIZONTAL_RANGE; dx <= OrreryCapacity.HORIZONTAL_RANGE; dx++) {
                for (int dz = -OrreryCapacity.HORIZONTAL_RANGE; dz <= OrreryCapacity.HORIZONTAL_RANGE; dz++) {
                    BlockPos orreryPos = clockPos.offset(dx, dy, dz);
                    if (!level.isLoaded(orreryPos) || !(level.getBlockState(orreryPos).getBlock() instanceof ScribalOrreryBlock)) {
                        continue;
                    }
                    if (level.getBlockEntity(orreryPos) instanceof ScribalOrreryBlockEntity orrery
                            && orrery.scan(level).clockPositions().contains(clockPos)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static Optional<Workshop> rightWorkshop(ServerLevel level, BlockPos orreryPos) {
        for (Workshop workshop : Workshops.of(level).all()) {
            if (workshop.partAt(orreryPos).filter(part -> part.kind() == PartKind.ORRERY).isPresent()) {
                return Optional.of(workshop);
            }
        }
        return Optional.empty();
    }

    private static boolean isActiveStage(Production production) {
        return production.stage() == Production.Stage.CRAFTING || production.stage() == Production.Stage.DELIVERING;
    }

    /**
     * @return finished crafts of all crafts of the production, from 0 to 1
     */
    public static float progressOf(Production production) {
        int finished = 0;
        int crafts = 0;
        for (int step = 0; step < production.plan().steps().size(); step++) {
            finished += production.finishedOf(step);
            crafts += production.craftsOf(step);
        }
        if (crafts <= 0) {
            return 0.0F;
        }
        return Mth.clamp(finished / (float) crafts, 0.0F, 1.0F);
    }

    /**
     * Server-side update from the orrery: assigns the order to this clock, sets its progress and light, and syncs only when something changed
     * noticeably.
     */
    public void track(ServerLevel level, UUID orderId, ItemStack item, float progress) {
        float clamped = Mth.clamp(progress, 0.0F, 1.0F);
        boolean stateChanged = !this.getBlockState().getValue(WaterClockBlock.TRACKING);
        boolean orderChanged = !orderId.equals(this.assignedOrder);
        boolean itemChanged = !ItemStack.isSameItemSameComponents(this.trackedItem, item);
        boolean progressChanged = orderChanged
                || Math.abs(clamped - this.progressTarget) >= PROGRESS_SYNC_STEP - 1.0E-5F
                || clamped <= 0.0F && this.progressTarget > 0.0F
                || clamped >= 1.0F && this.progressTarget < 1.0F;
        if (!stateChanged && !orderChanged && !itemChanged && !progressChanged) {
            return;
        }
        this.assignedOrder = orderId;
        if (orderChanged || progressChanged) {
            this.progressTarget = clamped;
        }
        if (itemChanged) {
            this.trackedItem = item.copyWithCount(1);
        }
        if (stateChanged) {
            this.setTrackingState(level, true);
        }
        this.sync(level);
    }

    /**
     * Clears the clock when its order ended, was cancelled, lost its orrery or was unlinked. The block goes dark at once; the client eases the
     * water, float and gear back down.
     */
    public void clearTracking(ServerLevel level) {
        boolean stateChanged = this.getBlockState().getValue(WaterClockBlock.TRACKING);
        boolean dataChanged = this.assignedOrder != null || !this.trackedItem.isEmpty() || this.progressTarget != 0.0F;
        if (!stateChanged && !dataChanged) {
            return;
        }
        this.assignedOrder = null;
        this.trackedItem = ItemStack.EMPTY;
        this.progressTarget = 0.0F;
        if (stateChanged) {
            this.setTrackingState(level, false);
        }
        this.sync(level);
    }

    private void setTrackingState(ServerLevel level, boolean tracking) {
        BlockState state = this.getBlockState();
        if (state.getValue(WaterClockBlock.TRACKING) == tracking) {
            return;
        }
        level.setBlock(this.worldPosition, state.setValue(WaterClockBlock.TRACKING, tracking), Block.UPDATE_ALL);
    }

    private void sync(ServerLevel level) {
        this.setChanged();
        BlockState state = level.getBlockState(this.worldPosition);
        level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    public Optional<UUID> assignedOrder() {
        return Optional.ofNullable(this.assignedOrder);
    }

    public ItemStack trackedItem() {
        return this.trackedItem;
    }

    /**
     * @return the server target progress, or on the client the last synced target
     */
    public float progress() {
        return this.progressTarget;
    }

    public boolean isTracking() {
        return this.getBlockState().getValue(WaterClockBlock.TRACKING);
    }

    /**
     * @return the client-side eased progress interpolated over the partial tick
     */
    public float displayProgress(float partialTicks) {
        return Mth.lerp(Mth.clamp(partialTicks, 0.0F, 1.0F), this.previousDisplayedProgress, this.displayedProgress);
    }

    /**
     * @return the client-side eased progress of the last tick, for tests and renderers
     */
    public float displayedProgress() {
        return this.displayedProgress;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && this.level.isClientSide() && !this.clientProgressInitialized) {
            this.previousDisplayedProgress = this.displayedProgress = this.progressTarget;
            this.clientProgressInitialized = true;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.assignedOrder = input.read(ORDER_KEY, UUIDUtil.CODEC).orElse(null);
        this.progressTarget = Mth.clamp(input.getFloatOr(PROGRESS_KEY, 0.0F), 0.0F, 1.0F);
        this.trackedItem = input.read(ITEM_KEY, ItemStack.CODEC).orElse(ItemStack.EMPTY);
        if (this.level != null && this.level.isClientSide() && !this.clientProgressInitialized) {
            this.previousDisplayedProgress = this.displayedProgress = this.progressTarget;
            this.clientProgressInitialized = true;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(ORDER_KEY, UUIDUtil.CODEC, this.assignedOrder);
        output.putFloat(PROGRESS_KEY, this.progressTarget);
        if (!this.trackedItem.isEmpty()) {
            output.store(ITEM_KEY, ItemStack.CODEC, this.trackedItem);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && !this.level.isClientSide()) {
            ScribalOrreryBlockEntity.notifyNearby(this.level, pos);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
