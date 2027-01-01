// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Faceted alabaster-and-glass vessel holding a T2-capacity Libation. Any celestial ray passing through it absorbs
 * its Principle Chain and exits along {@link #aim()}.
 */
public class LibationPrismBlockEntity extends LibationBlockEntity implements LibationContainer, OpticNode {

    private final SyncThrottle sync = new SyncThrottle(this);
    private final LibationTank tank;
    private final AmountSmoother displayedVolume = new AmountSmoother();
    private OpticAim aim = OpticAim.DEFAULT;
    private boolean slipped;

    public LibationPrismBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.LIBATION_PRISM.get(), pos, state);
        VesselLimits limits = state.getBlock() instanceof LibationPrismBlock prism ? prism.limits() : VesselLimits.T2;
        this.tank = new LibationTank(limits, this.sync, () -> {
        });
    }

    public boolean isElectrum() {
        return this.getBlockState().getBlock() instanceof LibationPrismBlock prism && prism.isElectrum();
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.LIBATION_PRISM.get(), (be, side) -> be.tank);
    }

    public float getDisplayedVolume(long gameTime, float partialTick) {
        return this.displayedVolume.update(this.tank.libation().volume(), gameTime, partialTick);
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
        return this.tank.comparatorSignal();
    }

    @Override
    public Vec3 opticalCenter() {
        return Vec3.atLowerCornerOf(this.worldPosition).add(0.5, 0.85, 0.5);
    }

    @Override
    public OpticAim aim() {
        return this.aim;
    }

    @Override
    public void setAim(OpticAim aim) {
        this.aim = aim;
        LibationUtils.sync(this);
    }

    @Override
    public boolean isSlipped() {
        return this.slipped;
    }

    @Override
    public void setSlipped(boolean slipped) {
        this.slipped = slipped;
        LibationUtils.sync(this);
    }

    @Override
    public void onAimClicked(ServerPlayer player, boolean sneaking) {
        if (this.level != null) {
            OpticHelper.handleAimClick(this.level, this.worldPosition, this, player, sneaking);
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
        this.aim = input.read("aim", OpticAim.CODEC).orElse(OpticAim.DEFAULT);
        this.slipped = input.getBooleanOr("slipped", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("libation"));
        output.store("aim", OpticAim.CODEC, this.aim);
        if (this.slipped) {
            output.putBoolean("slipped", true);
        }
    }
}
