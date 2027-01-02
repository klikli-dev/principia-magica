// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EatBlockGoal.class)
public abstract class EatBlockGoalMixin {

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean principiamagica$preventWardedEat(Level level, BlockPos pos, boolean dropResources) {
        if (WardedBlocksData.isWarded(level, pos)) {
            WardedBlocksData.onWardStopped(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP));
            return false;
        }
        return level.destroyBlock(pos, dropResources);
    }

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean principiamagica$preventWardedGrassEat(Level level, BlockPos pos, BlockState state, int flags) {
        if (WardedBlocksData.isWarded(level, pos)) {
            WardedBlocksData.onWardStopped(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP));
            return false;
        }
        return level.setBlock(pos, state, flags);
    }
}
