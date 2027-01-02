// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.entity.animal.rabbit.Rabbit$RaidGardenGoal")
public abstract class RabbitRaidGardenGoalMixin {

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 0))
    private boolean principiamagica$preventWardedCropRemoval(Level level, BlockPos pos, BlockState state, int flags) {
        if (WardedBlocksData.isWarded(level, pos)) {
            WardedBlocksData.onWardStopped(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP));
            return false;
        }
        return level.setBlock(pos, state, flags);
    }

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 1))
    private boolean principiamagica$preventWardedCropAge(Level level, BlockPos pos, BlockState state, int flags) {
        if (WardedBlocksData.isWarded(level, pos)) {
            WardedBlocksData.onWardStopped(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP));
            return false;
        }
        return level.setBlock(pos, state, flags);
    }
}
