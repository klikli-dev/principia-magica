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
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.RootSystemFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RootSystemFeature.class)
public abstract class RootSystemFeatureMixin {

    @WrapOperation(
            method = {"placeRootedDirt", "placeRoots"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"
            )
    )
    private static boolean principiamagica$preventWardedRootReplace(WorldGenLevel level, BlockPos pos,
                                                                    BlockState state, int flags,
                                                                    Operation<Boolean> original) {
        // World generation runs on worker threads with a WorldGenRegion, never a ServerLevel.
        if (level instanceof ServerLevel serverLevel
                && WardedBlocksData.hasWards(serverLevel)
                && WardedBlocksData.isWarded(serverLevel, pos)) {
            WardedBlocksData.onWardStopped(serverLevel, pos, Direction.UP, null);
            return false;
        }
        return original.call(level, pos, state, flags);
    }
}
