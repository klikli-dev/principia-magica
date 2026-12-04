// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lift;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.DripEmitter;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelTopology;
import com.klikli_dev.principiamagica.content.libation.slab.InsertOnlyResourceHandler;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Fire Lift holds the libation of its tank and the fuel of its firebox. Every {@link LibationFlow#DRAIN_INTERVAL} ticks it moves one
 * portion, {@link LibationFlow#DRAIN_AMOUNT} mB, into the next outlet of its column that accepts it, round-robin. That is 2.5 mB per tick
 * at most, like a tap.
 * <p>
 * Fuel burns only while a portion moves: fuel is taken when the last burn is used up and a portion is about to move, and each moved
 * portion uses {@link LibationFlow#DRAIN_INTERVAL} ticks of the burn. Without fuel, or with no outlet taking libation, nothing moves and nothing
 * burns. A redstone signal pauses it. The firebox is lit for a while after each moved portion.
 * <p>
 * The column is the run of risers stacked on the lift, up to {@link LiftTier#maxRisers()}. Its outlets are the sides of the risers with a
 * connected channel, and an insert target above the topmost riser. The scan is cached and redone when a riser or the lift changes.
 */
public class FireLiftBlockEntity extends LibationBlockEntity implements LibationContainer {

    public static final LiftTier TIER = LiftTier.T1;

    /**
     * Ticks the firebox stays lit after a portion moved.
     */
    private static final int LIT_TIMEOUT = 40;

    /**
     * The most channels a network may have for the loop check, see {@link #leadsBackTo}.
     */
    private static final int MAX_NETWORK = 256;

    private static final String FUEL_KEY = "fuel";
    private static final String BURN_KEY = "burn";
    private static final String BURN_DURATION_KEY = "burn_duration";
    private static final String COLOR_KEY = "drain_color";
    private static final String STATUS_KEY = "status";
    private static final String OUTLET_COUNT_KEY = "outlet_count";

    /**
     * An outlet of the column: the block the portion comes from, the block it goes into, the face of the target it enters through, and the
     * side of the riser it leaves by, null for the top output.
     */
    public record Outlet(BlockPos source, BlockPos target, Direction face, @Nullable Direction side) {
    }

    private final SyncThrottle sync = new SyncThrottle(this);
    private final LibationTank tank = new LibationTank(TIER.limits(), this.sync);
    private final FuelHandler fuel = new FuelHandler();
    private final ResourceHandler<ItemResource> fuelCapability = new InsertOnlyResourceHandler<>(this.fuel);
    /**
     * Client-only: the drips of the outlets that the server reports, see {@link #triggerEvent}.
     */
    private final DripEmitter drips = new DripEmitter();
    private final List<Outlet> outlets = new ArrayList<>();
    private boolean columnDirty = true;
    /**
     * The version of the channel topology the outlets were validated at, see {@link ChannelTopology}.
     */
    private int validatedVersion = -1;
    private int cooldown;
    private int nextOutlet;
    private int burnRemaining;
    private int portionsMoved;
    /**
     * The status and the served outlet count, computed by the server every tick and synced when they change, see {@link #computeStatus}.
     */
    private LiftStatus status = LiftStatus.EMPTY;
    private int outletCount;
    /**
     * The ticks the burn in progress lasts in total, for the burn bar of the HUD.
     */
    private int burnDuration;
    /**
     * Toggled on each drip, so the drip sound plays on every other portion.
     */
    private boolean playDripSound;
    private long lastMove = -LIT_TIMEOUT - 1L;
    private int drainColor = Chain.EMPTY.representativeColor();
    /**
     * Client-only: the outlet the next drip falls from, cycling through the side outlets.
     */
    private int dripCursor;

    public FireLiftBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.FIRE_LIFT.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.FIRE_LIFT.get(), (lift, side) -> lift.fuelCapability);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.FIRE_LIFT.get(), (lift, side) -> lift.tank);
    }

    /**
     * Marks the column of the lift at or above the position as changed, so the lift scans it again. Called from the risers and the lift.
     * Walks down over the risers to the lift, if there is one.
     */
    public static void invalidateColumn(Level level, BlockPos pos) {
        BlockPos cursor = pos;
        while (level.getBlockState(cursor).getBlock() instanceof FireRiserBlock) {
            cursor = cursor.below();
        }
        if (level.getBlockEntity(cursor) instanceof FireLiftBlockEntity lift) {
            lift.columnDirty = true;
        }
    }

    /**
     * @return the outlets of the column of the lift at pos, in order: the side outlets from the bottom riser up, then the top output.
     */
    public static List<Outlet> scanColumn(Level level, BlockPos pos) {
        return scan(level, pos, true);
    }

    /**
     * @param checkLoops whether an outlet that leads back into the lift is left out. The clients do not check: they only draw.
     */
    private static List<Outlet> scan(Level level, BlockPos pos, boolean checkLoops) {
        List<Outlet> found = new ArrayList<>();
        BlockPos top = null;
        for (int i = 1; i <= TIER.maxRisers(); i++) {
            BlockPos riser = pos.above(i);
            BlockState state = level.getBlockState(riser);
            if (!(state.getBlock() instanceof FireRiserBlock)) {
                break;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos target = riser.relative(side);
                if (state.getValue(FireRiserBlock.outletProperty(side)) && isChannelOutlet(level, target, side.getOpposite())
                        && !(checkLoops && leadsBackTo(level, pos, target))) {
                    found.add(new Outlet(riser, riser.relative(side), Direction.UP, side));
                }
            }
            top = riser;
        }
        if (top != null) {
            BlockPos above = top.above();
            if (!(level.getBlockState(above).getBlock() instanceof FireRiserBlock) && LibationDrain.canReceive(level, above, Direction.DOWN)) {
                found.add(new Outlet(top, above, Direction.DOWN, null));
            }
        }
        return found;
    }

    /**
     * Whether the block at the target is a channel that is connected through the side towards the riser. A stale outlet, with air or a
     * block that is not a channel there, is not an outlet.
     */
    private static boolean isChannelOutlet(Level level, BlockPos target, Direction towardsRiser) {
        BlockState channel = level.getBlockState(target);
        return channel.getBlock() instanceof ChannelBlock && channel.getOptionalValue(ChannelBlock.sideProperty(towardsRiser)).orElse(ChannelSide.NONE) == ChannelSide.CONNECTED;
    }

    /**
     * Whether the channel network that starts at the channel leads back into an inlet of the lift at {@code lift}. A libation sent into such
     * a network comes straight back into the lift, so the outlet is skipped. The search walks only connected channels, and it is bounded:
     * a network larger than {@link #MAX_NETWORK} channels counts as leading back.
     */
    private static boolean leadsBackTo(Level level, BlockPos lift, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            if (seen.size() > MAX_NETWORK) {
                return true;
            }
            BlockPos channel = queue.poll();
            BlockState channelState = level.getBlockState(channel);
            if (!(channelState.getBlock() instanceof ChannelBlock)) {
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (channelState.getValue(ChannelBlock.sideProperty(side)) != ChannelSide.CONNECTED) {
                    continue;
                }
                BlockPos next = channel.relative(side);
                BlockState nextState = level.getBlockState(next);
                if (nextState.getBlock() instanceof FireLiftBlock) {
                    if (next.equals(lift) && nextState.getValue(FireLiftBlock.inletProperty(side.getOpposite()))) {
                        return true;
                    }
                } else if (nextState.getBlock() instanceof ChannelBlock && nextState.getValue(ChannelBlock.sideProperty(side.getOpposite())) == ChannelSide.CONNECTED
                        && seen.add(next)) {
                    queue.add(next);
                }
            }
            // An exit drains straight down into its receiver, which is part of the network too
            if (channelState.getValue(ChannelBlock.EXIT)) {
                BlockPos below = channel.below();
                if (below.equals(lift)) {
                    return true;
                }
                if (level.getBlockState(below).getBlock() instanceof ChannelBlock && seen.add(below)) {
                    queue.add(below);
                }
            }
        }
        return false;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, FireLiftBlockEntity lift) {
        if (level.isClientSide()) {
            return;
        }
        lift.serverTick(level, pos, state);
        lift.sync.tick();
    }

    private void serverTick(Level level, BlockPos pos, BlockState state) {
        if (this.columnDirty || this.validatedVersion != ChannelTopology.version()) {
            this.outlets.clear();
            this.outlets.addAll(scanColumn(level, pos));
            this.columnDirty = false;
            this.validatedVersion = ChannelTopology.version();
        }
        if (!level.hasNeighborSignal(pos) && ++this.cooldown >= LibationFlow.DRAIN_INTERVAL) {
            this.cooldown = 0;
            this.pump(level, pos, state);
        }
        boolean lit = level.getGameTime() - this.lastMove < LIT_TIMEOUT;
        if (state.getValue(BlockStateProperties.LIT) != lit) {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, lit), Block.UPDATE_ALL);
        }
        LiftStatus next = this.computeStatus(level, pos);
        int served = this.servedOutlets(level);
        if (next != this.status || served != this.outletCount) {
            this.status = next;
            this.outletCount = served;
            this.sync.syncNow();
        }
    }

    /**
     * The status in the order the tick checks: empty, paused, no fuel, no outlet, else lifting. Reads no world but the lift's own state and the
     * signal at its position, so it is cheap to compute every tick.
     */
    private LiftStatus computeStatus(Level level, BlockPos pos) {
        if (this.tank.isEmpty()) {
            return LiftStatus.EMPTY;
        }
        if (level.hasNeighborSignal(pos)) {
            return LiftStatus.PAUSED;
        }
        if (this.fuel.getResource(0).isEmpty() && this.burnRemaining <= 0) {
            return LiftStatus.NO_FUEL;
        }
        return this.servedOutlets(level) == 0 ? LiftStatus.NO_OUTLET : LiftStatus.LIFTING;
    }

    /**
     * @return the number of outlets that take the libation of the tank. An outlet whose container refuses the libation, whatever its volume,
     * is not served: the lift skips it and burns no fuel for it. An outlet into a fluid capability is served, the capability decides.
     */
    private int servedOutlets(Level level) {
        int served = 0;
        Libation libation = this.tank.libation();
        for (Outlet outlet : this.outlets) {
            if (!(level.getBlockEntity(outlet.target()) instanceof LibationContainer container) || container.refusal(libation).isEmpty()) {
                served++;
            }
        }
        return served;
    }

    /**
     * @return the status of the lift, as the server last computed it. Synced to the clients with the block entity.
     */
    public LiftStatus getStatus() {
        return this.status;
    }

    /**
     * @return the number of outlets the lift serves: the side outlets that lead to a channel, and the top output if it is served. Synced to
     * the clients with the block entity.
     */
    public int outletCount() {
        return this.outletCount;
    }

    /**
     * Moves one portion into the next outlet that accepts it. Burns fuel only when a portion moves.
     */
    private void pump(Level level, BlockPos pos, BlockState state) {
        if (this.tank.isEmpty() || this.outlets.isEmpty() || (this.burnRemaining <= 0 && this.fuel.getResource(0).isEmpty())) {
            return;
        }
        int colour = this.tank.libation().chain().representativeColor();
        for (int k = 0; k < this.outlets.size(); k++) {
            int index = (this.nextOutlet + k) % this.outlets.size();
            Outlet outlet = this.outlets.get(index);
            int moved = LibationDrain.moveInto(level, this.tank, outlet.target(), outlet.face());
            if (moved > 0) {
                this.nextOutlet = (index + 1) % this.outlets.size();
                this.portionsMoved++;
                this.burn(level);
                this.drainColor = colour;
                this.lastMove = level.getGameTime();
                if (outlet.side() != null) {
                    level.blockEvent(pos, state.getBlock(), LibationFlow.EVENT_DRIP, moved);
                    this.playDripSound = !this.playDripSound;
                    if (this.playDripSound) {
                        level.playSound(null, outlet.target(), SoundRegistry.SPOUT_DRIP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                    }
                }
                return;
            }
        }
    }

    /**
     * Uses one step of the burn for a moved portion. Takes the next fuel item when the last burn is used up.
     */
    private void burn(Level level) {
        if (this.burnRemaining <= 0) {
            ItemResource resource = this.fuel.getResource(0);
            this.burnRemaining = level.fuelValues().burnDuration(resource.toStack());
            this.burnDuration = this.burnRemaining;
            try (Transaction transaction = Transaction.open(null)) {
                this.fuel.extract(0, resource, 1, transaction);
                transaction.commit();
            }
        }
        this.burnRemaining -= LibationFlow.DRAIN_INTERVAL;
    }

    /**
     * @return true if the stack burns in the firebox. Items that leave a remainder behind, like the lava bucket, are refused.
     */
    private boolean burnsAsFuel(ItemResource resource) {
        return this.level != null && !resource.isEmpty() && this.level.fuelValues().isFuel(resource.toStack()) && resource.toStack().getItem().getCraftingRemainder() == null;
    }

    /**
     * Fuel goes into the firebox by a click with the fuel item. Other items pass on to the block.
     */
    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty() || !this.burnsAsFuel(ItemResource.of(held))) {
            return super.useItemOn(held, player, hand);
        }
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        try (Transaction transaction = Transaction.open(null)) {
            int moved = this.fuel.insert(0, ItemResource.of(held), held.getCount(), transaction);
            if (moved <= 0) {
                return InteractionResult.PASS;
            }
            held.shrink(moved);
            transaction.commit();
            return InteractionResult.SUCCESS;
        }
    }

    /**
     * An empty hand takes the fuel back out of the firebox.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (this.fuel.getResource(0).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ItemResource resource = this.fuel.getResource(0);
        int amount = this.fuel.getAmountAsInt(0);
        try (Transaction transaction = Transaction.open(null)) {
            int extracted = this.fuel.extract(0, resource, amount, transaction);
            PlayerInventoryWrapper.of(player).placeItemBackInInventory(resource, extracted, transaction);
            transaction.commit();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        ItemResource resource = this.fuel.getResource(0);
        if (!resource.isEmpty()) {
            this.dropItem(resource.toStack(this.fuel.getAmountAsInt(0)));
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    /**
     * @return the colour of the chain moved last, for the drips.
     */
    public int getDrainColor() {
        return this.drainColor;
    }

    /**
     * @return the number of portions moved since the lift was loaded. Not saved. Tests use it to see that no portion went where it should not.
     */
    public int portionsMoved() {
        return this.portionsMoved;
    }

    /**
     * @return the number of fuel items in the firebox.
     */
    public int fuelCount() {
        return this.fuel.getAmountAsInt(0);
    }

    /**
     * @return the fuel stack in the firebox, empty if there is none. Read by the info model.
     */
    public ItemStack getFuel() {
        ItemResource resource = this.fuel.getResource(0);
        return resource.isEmpty() ? ItemStack.EMPTY : resource.toStack(this.fuel.getAmountAsInt(0));
    }

    /**
     * @return the ticks left of the burn in progress, zero if nothing burns. Read by the info model.
     */
    public int getBurnRemaining() {
        return this.burnRemaining;
    }

    /**
     * @return the ticks the burn in progress lasts in total. Read by the info model.
     */
    public int getBurnDuration() {
        return this.burnDuration;
    }

    /**
     * @return the drip queue of the client, filled by the drip events of the server.
     */
    public DripEmitter getDrips() {
        return this.drips;
    }

    /**
     * @return the next side outlet a client drip falls from, cycling through the outlets, or null if there is none. Client only.
     */
    public @Nullable Outlet nextDripOutlet(Level level, BlockPos pos) {
        List<Outlet> sides = new ArrayList<>();
        for (Outlet outlet : scan(level, pos, false)) {
            if (outlet.side() != null) {
                sides.add(outlet);
            }
        }
        if (sides.isEmpty()) {
            return null;
        }
        this.dripCursor = (this.dripCursor + 1) % sides.size();
        return sides.get(this.dripCursor);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == LibationFlow.EVENT_DRIP && this.level != null && this.level.isClientSide()) {
            this.drips.add(param);
        }
        return id == LibationFlow.EVENT_DRIP;
    }

    /**
     * Restores the libation that a broken lift kept in its item.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
    }

    /**
     * Keeps the libation of the lift when it is broken. The fuel is dropped, see {@link #preRemoveSideEffects}.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.tank.isEmpty()) {
            components.set(DataComponentRegistry.STORED_LIBATION.get(), this.tank.libation());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.tank.deserialize(input.childOrEmpty("libation"));
        this.fuel.deserialize(input.childOrEmpty(FUEL_KEY));
        this.burnRemaining = input.getIntOr(BURN_KEY, 0);
        this.burnDuration = input.getIntOr(BURN_DURATION_KEY, 0);
        this.drainColor = input.getIntOr(COLOR_KEY, Chain.EMPTY.representativeColor());
        this.status = LiftStatus.ofOrdinal(input.getIntOr(STATUS_KEY, LiftStatus.EMPTY.ordinal()));
        this.outletCount = input.getIntOr(OUTLET_COUNT_KEY, 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("libation"));
        this.fuel.serialize(output.child(FUEL_KEY));
        output.putInt(BURN_KEY, this.burnRemaining);
        output.putInt(BURN_DURATION_KEY, this.burnDuration);
        output.putInt(COLOR_KEY, this.drainColor);
        output.putInt(STATUS_KEY, this.status.ordinal());
        output.putInt(OUTLET_COUNT_KEY, this.outletCount);
    }

    /**
     * Holds the fuel of the firebox, a single stack. Hoppers and pipes insert fuel through {@link #fuelCapability}, extraction is not
     * allowed from the outside.
     */
    private final class FuelHandler extends ItemStacksResourceHandler {
        private FuelHandler() {
            super(1);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return FireLiftBlockEntity.this.burnsAsFuel(resource);
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            FireLiftBlockEntity.this.sync.syncNow();
        }
    }
}
