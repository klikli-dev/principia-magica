// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkVeinBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SculkVeinBlock.class)
public abstract class SculkVeinBlockMixin {

    @WrapOperation(
            method = "attemptPlaceSculk",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/LevelAccessor;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
                    ordinal = 1
            )
    )
    private BlockState principiamagica$skipWardedSculkTarget(LevelAccessor level, BlockPos supportPos,
                                                             Operation<BlockState> original) {
        if (level instanceof ServerLevel serverLevel
                && WardedBlocksData.hasWards(serverLevel)
                && WardedBlocksData.isWarded(serverLevel, supportPos)) {
            WardedBlocksData.onWardStopped(serverLevel, supportPos, Direction.UP, null);
            return Blocks.BEDROCK.defaultBlockState();
        }
        return original.call(level, supportPos);
    }
}
