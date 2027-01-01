// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.DripEmitter;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The libation channel carries its libation along the channels it is connected to, see {@link ChannelBlock}. Only an exit, a channel with
 * a receiver directly below it, drains out of the network: it drains straight down into the receiver, one portion at a time.
 * <p>
 * The flow between connected channels works on each channel's distance to the nearest exit, see {@link #updateDistance}. A channel
 * passes half of the difference to a neighbour that is nearer to an exit, rounded up and capped at one portion, as soon as there is a
 * single mB of difference. That makes the flow reach every exit with nothing left behind on a slope, and it cannot run back. Between
 * channels that are equally far from an exit, or further, it only balances, and only from two mB of difference, so a single mB never
 * bounces back and forth. Channels with no exit in reach just balance, and fill up like a pipe. Different chains never mix: a tank refuses
 * a chain other than its own.
 * <p>
 * The buffer is {@link #LIMITS}: four portions of {@link LibationFlow#DRAIN_AMOUNT}. A vessel tap or a spout that feeds a channel fills it at
 * the rate the channel drains, so a tap, or a chain of channels, runs at full rate without stalling. The receiver takes the libation like
 * any other tank, into an empty tank or the identical chain. A refused portion stays in the channel.
 * <p>
 * The channel is fed by spouts and channels only: clay phials and natron sponges pass through it. A channel that is asleep does not check
 * its neighbours, it wakes when its contents, its sides or its receiver change.
 */
public class ChannelBlockEntity extends LibationBlockEntity implements LibationContainer {

    /**
     * The buffer of the channel: four portions of the drain amount.
     */
    public static final VesselLimits LIMITS = new VesselLimits(VesselLimits.T3.maxLinks(), VesselLimits.T3.maxMultiplicity(), 4 * LibationFlow.DRAIN_AMOUNT);

    /**
     * The liquid of the core, x 5 to 11 and z 5 to 11, at the floor y 2 up to the surface at y 4.5. The arms extend it to the cell edge.
     */
    public static final LiquidArea LIQUID_CORE = new LiquidArea(5.0F, 11.0F, 5.0F, 11.0F, 2.0F, 4.5F, LIMITS.maxVolume());

    /**
     * The distance of a channel that has no exit in reach. Distances are capped here, so a network that lost its exits counts up to it.
     */
    public static final int UNREACHABLE = 256;

    private final SyncThrottle sync = new SyncThrottle(this);
    private final LibationTank tank = new LibationTank(LIMITS, this.sync, this::contentsChanged);
    private final LibationDrain drain = new LibationDrain(this.tank, this.sync);
    /**
     * Client-only: the drips of the flow that the server reports, see {@link #triggerEvent}.
     */
    private final DripEmitter drips = new DripEmitter();
    /**
     * Whether the flow has work to do: the channel checks its neighbours on the next tick. A channel sleeps once nothing moves, and wakes
     * when its contents, its sides or its receiver change. Not saved: a loaded channel checks once.
     */
    private boolean awake = true;
    /**
     * The distance to the nearest exit along the connected channels, see {@link #updateDistance}. Not saved: it settles again after a load.
     */
    private int distance = UNREACHABLE;
    /**
     * Client-only: the volume shown, eased towards the synced volume, see {@link #getDisplayedVolume}.
     */
    private final AmountSmoother displayedVolume = new AmountSmoother();

    public ChannelBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.LIBATION_CHANNEL.get(), pos, state);
        this.tank.setOfferGate(offered -> this.receiverRefusal(offered).isEmpty());
    }

    /**
     * An exit refuses a libation its receiver can never take, see {@link LibationContainer#refusal}: it stays in the network, and the flow
     * routes to the other exits. Only an exit has a receiver, so a channel that is not an exit takes all.
     *
     * @param libation the libation that is offered to the channel, or that the channel gives to the receiver.
     * @return the reason the receiver below refuses the libation, or empty.
     */
    private Optional<Outcome.Reason> receiverRefusal(Libation libation) {
        if (this.level == null || !this.getBlockState().getValue(ChannelBlock.EXIT)) {
            return Optional.empty();
        }
        return this.level.getBlockEntity(this.worldPosition.below()) instanceof LibationContainer receiver
                ? receiver.refusal(libation)
                : Optional.empty();
    }

    /**
     * A channel refuses what its exit's receiver refuses, so a phial or a lift sees the same refusal as the flow does.
     */
    @Override
    public Optional<Outcome.Reason> refusal(Libation offered) {
        return this.receiverRefusal(offered);
    }

    /**
     * @return the distance this channel offers to a neighbour for the libation: an exit whose receiver refuses the libation offers none, so
     * the flow does not route towards it, and its neighbours route to the other exits. Otherwise the distance of the channel.
     */
    private int offeredDistance(Libation libation) {
        return this.receiverRefusal(libation).isPresent() ? UNREACHABLE : this.distance;
    }

    /**
     * Wakes the channel, so that its flow is checked on the next tick.
     */
    public void wake() {
        this.awake = true;
    }

    /**
     * A change of the contents wakes this channel and the channels it is connected to, since the difference to them changed.
     */
    private void contentsChanged() {
        this.wake();
        if (this.level == null) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (this.level.getBlockEntity(this.worldPosition.relative(side)) instanceof ChannelBlockEntity neighbour) {
                neighbour.wake();
            }
        }
    }

    /**
     * @return the liquid areas to draw for a channel in the state: the core, and the arm of each connected side. The liquid of an arm
     * stops at the cell edge, see {@link #armLiquid}.
     */
    public static List<LiquidArea> liquidSections(BlockState state) {
        List<LiquidArea> sections = new ArrayList<>();
        sections.add(LIQUID_CORE);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            ChannelSide sideState = state.getValue(ChannelBlock.sideProperty(side));
            if (sideState == ChannelSide.CONNECTED) {
                sections.add(armLiquid(side));
            } else if (sideState == ChannelSide.SEALED) {
                sections.add(sealedLiquid(side));
            }
        }
        return sections;
    }

    /**
     * @return the liquid area of a sealed side: the strip between the core and the clay plug, from the plug at the cell edge to the core.
     */
    private static LiquidArea sealedLiquid(Direction side) {
        return switch (side) {
            case EAST -> new LiquidArea(11.0F, 14.0F, 5.0F, 11.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
            case SOUTH -> new LiquidArea(5.0F, 11.0F, 11.0F, 14.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
            case WEST -> new LiquidArea(2.0F, 5.0F, 5.0F, 11.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
            default -> new LiquidArea(5.0F, 11.0F, 2.0F, 5.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
        };
    }

    /**
     * @return the liquid area of the arm that faces the side, the same cross-section as the core, from the core to the cell edge.
     */
    public static LiquidArea armLiquid(Direction side) {
        return switch (side) {
            case EAST -> new LiquidArea(11.0F, 16.0F, 5.0F, 11.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
            case SOUTH -> new LiquidArea(5.0F, 11.0F, 11.0F, 16.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
            case WEST -> new LiquidArea(0.0F, 5.0F, 5.0F, 11.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
            default -> new LiquidArea(5.0F, 11.0F, 0.0F, 5.0F, LIQUID_CORE.bottom(), LIQUID_CORE.top(), LIQUID_CORE.capacity(), LIQUID_CORE.minFilm());
        };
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
     * The channel is fed by spouts and channels only: clay phials and natron sponges pass through it.
     */
    @Override
    public boolean acceptsHandTools() {
        return false;
    }

    /**
     * Client-only. Eases the volume shown towards the synced volume, so that the throttled syncs look smooth.
     *
     * @return the volume in mB to draw, see {@link AmountSmoother}.
     */
    public float getDisplayedVolume(long gameTime, float partialTick) {
        return this.displayedVolume.update(this.getLibation().volume(), gameTime, partialTick);
    }

    /**
     * @return the chain that flowed last, see {@link LibationDrain#chain()}.
     */
    public Chain getDrainChain() {
        return this.drain.chain();
    }

    /**
     * @return the drip queue of the client, filled by the flow events of the server.
     */
    public DripEmitter getDrips() {
        return this.drips;
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == LibationFlow.EVENT_DRIP && this.level != null && this.level.isClientSide()) {
            this.drips.add(param);
        }
        return id == LibationFlow.EVENT_DRIP;
    }

    /**
     * Flows the contents on the server, the client ticker only drips. An awake channel shares its libation with the channels it is
     * connected to, and an exit drains straight down into its receiver.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, ChannelBlockEntity channel) {
        if (level.isClientSide()) {
            return;
        }
        if (channel.awake) {
            channel.balance(level, pos, state);
        }
        channel.sync.tick();
    }

    /**
     * Shares the libation with the connected neighbours, then drains if this is an exit. Stays awake while anything moved, or while an exit
     * holds libation: the drain counts its cooldown on every tick. An exit never passes libation back along the network.
     */
    private void balance(Level level, BlockPos pos, BlockState state) {
        this.updateDistance(level, pos, state);
        boolean exit = state.getValue(ChannelBlock.EXIT);
        boolean moved = false;
        if (!exit) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                moved |= this.shareWith(level, pos, state, side);
            }
        }
        if (exit) {
            this.drain.tickTo(this, pos, pos.below());
        }
        if (!exit || this.tank.isEmpty()) {
            this.drain.stop();
        }
        this.awake = moved || (exit && !this.tank.isEmpty());
    }

    /**
     * Keeps the distance to the nearest exit up to date: zero for an exit, otherwise one more than the nearest connected channel. Channels
     * with no exit in reach stay at {@link #UNREACHABLE}. A changed distance wakes the connected channels, which update in turn, so the
     * distances settle across the network without any scan of it.
     */
    private void updateDistance(Level level, BlockPos pos, BlockState state) {
        int nearest = state.getValue(ChannelBlock.EXIT) ? 0 : UNREACHABLE;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Partner neighbour = this.connectedNeighbour(level, pos, state, side);
            if (neighbour != null) {
                nearest = Math.min(nearest, neighbour.distance() + 1);
            }
        }
        nearest = Math.min(nearest, UNREACHABLE);
        if (nearest == this.distance) {
            return;
        }
        this.distance = nearest;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Partner neighbour = this.connectedNeighbour(level, pos, state, side);
            if (neighbour != null && neighbour.channel() != null) {
                neighbour.channel().wake();
            }
        }
    }

    /**
     * Moves libation to the neighbour on the side, if both channels are connected through that side. A neighbour that is nearer to an exit
     * takes any surplus, so libation flows towards the exits. Other directions only balance, see {@link #transferAmount}. Other chains are
     * refused by the neighbour's tank, so nothing mixes.
     *
     * @return true if libation moved.
     */
    private boolean shareWith(Level level, BlockPos pos, BlockState state, Direction side) {
        Partner neighbour = this.connectedNeighbour(level, pos, state, side);
        if (neighbour == null) {
            return false;
        }
        boolean towardsExit = neighbour.distance() < this.distance;
        int amount = transferAmount(this.tank.volume(), neighbour.tank().volume(), towardsExit);
        return amount > 0 && !LibationTank.move(this.tank, neighbour.tank(), amount).isEmpty();
    }

    /**
     * What a channel shares with across a side: a connected channel, or a fire lift whose inlet is open. A lift is a sink at distance zero,
     * like an exit, so the network drains into it. The channel is null for a lift.
     *
     * @param channel  the channel on the side, or null for a lift.
     * @param tank     the tank that takes the libation.
     * @param distance the distance to the exits of the partner, zero for a lift.
     */
    private record Partner(@Nullable ChannelBlockEntity channel, LibationTank tank, int distance) {
    }

    /**
     * @return what the side connects to, if both sides are open: a channel, or a fire lift with an inlet open on that side. Null otherwise.
     */
    private @Nullable Partner connectedNeighbour(Level level, BlockPos pos, BlockState state, Direction side) {
        if (state.getValue(ChannelBlock.sideProperty(side)) != ChannelSide.CONNECTED) {
            return null;
        }
        BlockPos neighbourPos = pos.relative(side);
        BlockState neighbourState = level.getBlockState(neighbourPos);
        if (neighbourState.getBlock() instanceof FireLiftBlock) {
            return neighbourState.getValue(FireLiftBlock.inletProperty(side.getOpposite()))
                    && level.getBlockEntity(neighbourPos) instanceof FireLiftBlockEntity lift
                    ? new Partner(null, lift.libationTank(), 0) : null;
        }
        // The block entity and the block state can disagree for a moment, so the state must be a channel too
        if (!(neighbourState.getBlock() instanceof ChannelBlock) || !(level.getBlockEntity(neighbourPos) instanceof ChannelBlockEntity neighbour)) {
            return null;
        }
        return neighbourState.getValue(ChannelBlock.sideProperty(side.getOpposite())) == ChannelSide.CONNECTED
                ? new Partner(neighbour, neighbour.tank, neighbour.offeredDistance(this.tank.libation())) : null;
    }

    /**
     * The volume in mB that moves from a channel holding {@code from} to a neighbour holding {@code to}: half the difference, rounded up,
     * capped at one portion.
     * <p>
     * Towards an exit a move starts at a difference of one mB. The exit is downhill, so the move cannot come back, and a single mB is never
     * left behind on a slope. Between channels that are not nearer to an exit a move starts at two mB: a single mB would bounce back and forth
     * between two channels.
     *
     * @param towardsExit whether the neighbour is nearer to an exit than this channel.
     * @return the volume to move, zero if the difference is too small.
     */
    static int transferAmount(int from, int to, boolean towardsExit) {
        int difference = from - to;
        if (difference < (towardsExit ? 1 : 2)) {
            return 0;
        }
        return Math.min(LibationFlow.DRAIN_AMOUNT, (difference + 1) / 2);
    }

    /**
     * Restores the libation that a broken channel kept in its item.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
    }

    /**
     * Keeps the libation of the channel when it is broken.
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
        this.drain.load(input);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("libation"));
        this.drain.save(output);
    }
}
