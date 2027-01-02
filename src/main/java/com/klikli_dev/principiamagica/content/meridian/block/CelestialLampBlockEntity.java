// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Shared base block entity for Sunfire (Solar) and Moonveil (Lunar) Lamps.
 * Accepts any libation chain (poured by hand or piped) and converts stored Ka into an internal Light Buffer
 * that recharges Casting Styluses directly or remotely via a Gilded Grip.
 */
public abstract class CelestialLampBlockEntity extends LibationBlockEntity implements LibationContainer {

    public static final int MAX_LIGHT_BUFFER = 4000;
    public static final int CONVERSION_INTERVAL = 5;
    public static final int KA_PER_CYCLE = 10;
    public static final int LIGHT_PER_KA = 2;

    protected final SyncThrottle sync = new SyncThrottle(this);
    protected final LibationTank tank;
    private int lightBuffer;

    protected CelestialLampBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.tank = new LibationTank(VesselLimits.T2, this.sync, () -> {
        });
    }

    public abstract StylusLightMode lightMode();

    public int lightBuffer() {
        return this.lightBuffer;
    }

    public void setLightBuffer(int amount) {
        int clamped = Math.clamp(amount, 0, MAX_LIGHT_BUFFER);
        if (clamped != this.lightBuffer) {
            this.lightBuffer = clamped;
            this.sync.requestSync();
        }
    }

    /**
     * Extracts up to {@code maxAmount} light from this lamp's internal buffer, returning the exact amount removed.
     */
    public int extractLight(int maxAmount) {
        if (maxAmount <= 0 || this.lightBuffer <= 0) {
            return 0;
        }
        int taken = Math.min(maxAmount, this.lightBuffer);
        this.lightBuffer -= taken;
        this.sync.requestSync();
        return taken;
    }

    /**
     * Refunds unused light back into this lamp's buffer (capped at {@link #MAX_LIGHT_BUFFER}).
     */
    public void refundLight(int amount) {
        if (amount <= 0) {
            return;
        }
        this.lightBuffer = Math.min(MAX_LIGHT_BUFFER, this.lightBuffer + amount);
        this.sync.requestSync();
    }

    /**
     * Periodically converts stored libation Ka into the lamp's internal Light Buffer while lit.
     */
    public void tickConversion(ServerLevel level, BlockPos pos, BlockState state) {
        this.sync.tick();
        if (!state.getValue(BlockStateProperties.LIT)) {
            return;
        }
        if (Math.floorMod(level.getGameTime() + pos.asLong(), CONVERSION_INTERVAL) != 0) {
            return;
        }
        if (this.lightBuffer >= MAX_LIGHT_BUFFER || this.tank.isEmpty()) {
            return;
        }
        Libation current = this.tank.libation();
        int roomLight = MAX_LIGHT_BUFFER - this.lightBuffer;
        int neededKa = (roomLight + LIGHT_PER_KA - 1) / LIGHT_PER_KA;
        int consume = Math.min(KA_PER_CYCLE, Math.min(current.ka(), neededKa));
        if (consume <= 0) {
            return;
        }
        Libation remaining = current.consumeKa(consume);
        int actuallyConsumed = current.ka() - remaining.ka();
        if (actuallyConsumed > 0) {
            this.tank.set(remaining);
            this.lightBuffer = Math.min(MAX_LIGHT_BUFFER, this.lightBuffer + actuallyConsumed * LIGHT_PER_KA);
            this.sync.requestSync();
        }
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    @Override
    public int comparatorSignal() {
        return Math.round(15.0F * this.lightBuffer / MAX_LIGHT_BUFFER);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            CelestialLampIndex.get(serverLevel).register(this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel serverLevel) {
            CelestialLampIndex.get(serverLevel).unregister(this.worldPosition);
            if (serverLevel.hasChunkAt(this.worldPosition)) {
                CelestialCollectorIndex.notifyLampChanged(serverLevel, this.worldPosition);
            }
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this.level instanceof ServerLevel serverLevel) {
            CelestialLampIndex.get(serverLevel).unregister(this.worldPosition);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
    }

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
        this.lightBuffer = Math.clamp(input.getIntOr("light_buffer", 0), 0, MAX_LIGHT_BUFFER);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("libation"));
        if (this.lightBuffer > 0) {
            output.putInt("light_buffer", this.lightBuffer);
        }
    }
}
