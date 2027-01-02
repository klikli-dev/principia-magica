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
import net.minecraft.world.level.block.BonemealableFeaturePlacerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;
import java.util.function.Consumer;

@Mixin(BonemealableFeaturePlacerBlock.class)
public abstract class BonemealableFeaturePlacerBlockMixin {

    @WrapOperation(
            method = "performBonemeal",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Optional;ifPresent(Ljava/util/function/Consumer;)V"
            )
    )
    private void principiamagica$guardFeaturePlacement(Optional<?> optional, Consumer<?> action,
                                                       Operation<Void> original, ServerLevel level,
                                                       RandomSource random, BlockPos pos, BlockState state) {
        WardedBlockGuard.pushAreaGrowth(level);
        try {
            original.call(optional, action);
        } finally {
            WardedBlockGuard.popAreaGrowth(level);
        }
    }
}
