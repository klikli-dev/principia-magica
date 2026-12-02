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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

/**
 * The libation channel carries its libation along the channels it is connected to, see {@link ChannelBlock}. Only an exit, a channel with
 * a receiver directly below it, drains out of the network: it drains straight down into the receiver, one portion at a time.
 * <p>
 * The buffer is {@link #LIMITS}: four portions of {@link LibationFlow#DRAIN_AMOUNT}. A vessel tap or a spout that feeds a channel fills it at
 * the rate the channel drains, so a tap, or a chain of channels, runs at full rate without stalling. The receiver takes the libation like
 * any other tank, into an empty tank or the identical chain. A refused portion stays in the channel.
 * <p>
 * The channel is fed by spouts and channels only: clay phials and natron sponges pass through it.
 */
public class ChannelBlockEntity extends LibationBlockEntity implements LibationContainer {

    /**
     * The buffer of the channel: four portions of the drain amount.
     */
    public static final VesselLimits LIMITS = new VesselLimits(4, 3, 4 * LibationFlow.DRAIN_AMOUNT);

    /**
     * The liquid of the core, x 5 to 11 and z 5 to 11, at the floor y 2 up to the surface at y 4.5. The arms extend it to the cell edge.
     */
    public static final LiquidArea LIQUID_CORE = new LiquidArea(5.0F, 11.0F, 5.0F, 11.0F, 2.0F, 4.5F, LIMITS.maxVolume());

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

    /**
     * @return the liquid areas to draw for a channel in the state: the core, and the arm of each connected side. The liquid of an arm
     * stops at the cell edge, see {@link #armLiquid}.
     */
    public static List<LiquidArea> liquidSections(BlockState state) {
        List<LiquidArea> sections = new ArrayList<>();
        sections.add(LIQUID_CORE);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(ChannelBlock.sideProperty(side)) == ChannelSide.CONNECTED) {
                sections.add(armLiquid(side));
            }
        }
        return sections;
    }

    /**
     * @return the liquid area of the arm that faces the side, the same cross-section as the core, from the core to the cell edge.
     */
    private static LiquidArea armLiquid(Direction side) {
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
     * Drains an exit straight down, on the server. The client ticker only drips.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, ChannelBlockEntity channel) {
        if (level.isClientSide()) {
            return;
        }
        if (state.getValue(ChannelBlock.EXIT)) {
            channel.drain.tickTo(channel, pos, pos.below());
        } else {
            channel.drain.stop();
        }
        channel.sync.tick();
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
