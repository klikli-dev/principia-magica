// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BoneMealItem.class)
public abstract class BoneMealItemMixin {

    @WrapOperation(
            method = {"applyBonemeal", "growWaterPlant"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/BonemealableBlock;performBonemeal(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"
            )
    )
    private static void principiamagica$guardAreaBonemeal(BonemealableBlock block, ServerLevel level,
                                                          RandomSource random, BlockPos pos, BlockState state,
                                                          Operation<Void> original) {
        WardedBlockGuard.pushAreaGrowth(level);
        try {
            original.call(block, level, random, pos, state);
        } finally {
            WardedBlockGuard.popAreaGrowth(level);
        }
    }

    @WrapOperation(
            method = "growWaterPlant",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"
            )
    )
    private static boolean principiamagica$guardWaterPlantSetBlock(Level level, BlockPos pos, BlockState state,
                                                                   int flags, Operation<Boolean> original) {
        WardedBlockGuard.pushAreaGrowth(level);
        try {
            return original.call(level, pos, state, flags);
        } finally {
            WardedBlockGuard.popAreaGrowth(level);
        }
    }
}
