// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.DripEmitter;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The libation channel carries its libation one block forward and one down, into the block at {@code pos.relative(facing).below()}.
 * It always flows, and it never connects to its neighbours: it has no fluid capability, so only the spouts and channels above it,
 * and the Natron Sponge, reach its contents.
 * <p>
 * The buffer is {@link #LIMITS}: four portions of {@link LibationFlow#DRAIN_AMOUNT}. A tap that feeds a channel fills it at the
 * same rate the channel drains, so a tap, or a chain of channels, runs at full rate without stalling. The target takes the libation
 * like any other tank, into an empty tank or the identical chain. A refused portion stays in the channel.
 * <p>
 * The target is always one block lower, so a chain of channels descends and cannot loop.
 */
public class ChannelBlockEntity extends LibationBlockEntity implements LibationContainer {

    /**
     * The buffer of the channel: four portions of the drain amount.
     */
    public static final VesselLimits LIMITS = new VesselLimits(4, 3, 4 * LibationFlow.DRAIN_AMOUNT);

    /**
     * The liquid of the trough, x 5 to 11 and z 0 to 14 in the model (the south end cap closes z 14 to 16). The floor is at y 2 and the
     * full surface sits just under the wall tops at y 5.
     */
    public static final LiquidArea LIQUID = new LiquidArea(5.0F, 11.0F, 0.0F, 14.0F, 2.0F, 4.5F, LIMITS.maxVolume());

    private final SyncThrottle sync = new SyncThrottle(this);
    private final LibationTank tank = new LibationTank(LIMITS, this.sync);
    private final LibationDrain drain = new LibationDrain(this.tank, this.sync);
    /**
     * Client-only: the drips of the flow that the server reports, see {@link #triggerEvent}.
     */
    private final DripEmitter drips = new DripEmitter();

    public ChannelBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.LIBATION_CHANNEL.get(), pos, state);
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
     * @return the colour of the chain that flowed last, see {@link LibationDrain#color()}.
     */
    public int getDrainColor() {
        return this.drain.color();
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
     * Flows the contents one block forward and down, on the server. The client ticker only drips.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, ChannelBlockEntity channel) {
        if (level.isClientSide()) {
            return;
        }
        channel.drain.tickTo(channel, pos, targetOf(pos, state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        channel.sync.tick();
    }

    /**
     * @return the block a channel at pos flowing to the facing flows into: one block forward and one down.
     */
    public static BlockPos targetOf(BlockPos pos, Direction facing) {
        return pos.relative(facing).below();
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
