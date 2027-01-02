// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SpongeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpongeBlock.class)
public abstract class SpongeBlockMixin {

    @Inject(method = "lambda$removeWaterBreadthFirstSearch$1", at = @At("HEAD"), cancellable = true)
    private static void principiamagica$skipWardedWaterPlant(BlockPos startPos, Level level, BlockState spongeState,
                                                             BlockPos pos,
                                                             CallbackInfoReturnable<BlockPos.TraversalNodeStatus> cir) {
        if (pos.equals(startPos)) {
            return;
        }
        if (level instanceof ServerLevel serverLevel
                && WardedBlocksData.hasWards(serverLevel)
                && WardedBlocksData.isWarded(serverLevel, pos)) {
            WardedBlocksData.onWardStopped(serverLevel, pos, Direction.UP, null);
            cir.setReturnValue(BlockPos.TraversalNodeStatus.SKIP);
        }
    }
}
