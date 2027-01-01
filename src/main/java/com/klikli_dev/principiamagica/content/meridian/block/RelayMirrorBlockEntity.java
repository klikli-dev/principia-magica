// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Redirects any incoming Meridian optical ray along {@link #aim()}.
 */
public class RelayMirrorBlockEntity extends LibationBlockEntity implements OpticNode {

    private OpticAim aim = OpticAim.DEFAULT;
    private boolean slipped;

    public RelayMirrorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.RELAY_MIRROR.get(), pos, state);
    }

    public float bounceLoss(SkyLightKind sky) {
        if (this.getBlockState().getBlock() instanceof RelayMirrorBlock mirror) {
            return sky == SkyLightKind.SOLAR ? mirror.solarLoss() : mirror.lunarLoss();
        }
        return sky == SkyLightKind.SOLAR ? RelayMirrorBlock.DEFAULT_SOLAR_LOSS : RelayMirrorBlock.DEFAULT_LUNAR_LOSS;
    }

    public boolean isElectrum() {
        return this.getBlockState().getBlock() instanceof RelayMirrorBlock mirror && mirror.isElectrum();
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
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.aim = input.read("aim", OpticAim.CODEC).orElse(OpticAim.DEFAULT);
        this.slipped = input.getBooleanOr("slipped", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("aim", OpticAim.CODEC, this.aim);
        if (this.slipped) {
            output.putBoolean("slipped", true);
        }
    }
}
