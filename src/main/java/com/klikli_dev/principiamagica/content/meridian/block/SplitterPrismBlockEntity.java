// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Splits a single celestial ray into two symmetric ±45° branches, or in Combiner mode fuses multiple rays of the
 * same sky light into one higher-intensity beam (ideal for soft Lunar setups).
 */
public class SplitterPrismBlockEntity extends LibationBlockEntity implements OpticNode {

    private OpticAim aim = OpticAim.DEFAULT;
    private boolean slipped;

    public SplitterPrismBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SPLITTER_PRISM.get(), pos, state);
    }

    public boolean isCombiner() {
        return this.getBlockState().getBlock() instanceof SplitterPrismBlock
                && this.getBlockState().getValue(SplitterPrismBlock.COMBINER);
    }

    public void toggleMode(ServerPlayer player) {
        if (this.level == null) {
            return;
        }
        boolean next = !this.isCombiner();
        this.level.setBlock(this.worldPosition, this.getBlockState().setValue(SplitterPrismBlock.COMBINER, next), Block.UPDATE_ALL);
        this.level.playSound(null, this.worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, next ? 0.85F : 1.25F);
        player.sendOverlayMessage(Component.translatable(next
                ? "message.principiamagica.meridian.splitter.combine"
                : "message.principiamagica.meridian.splitter.split"));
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
