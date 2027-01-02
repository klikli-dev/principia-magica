// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TntBlock.class)
public abstract class TntBlockMixin {

    @Inject(
            method = "prime(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void principiamagica$preventWardedPrime(Level level, BlockPos pos, @Nullable LivingEntity source,
                                                          CallbackInfoReturnable<Boolean> cir) {
        if (!WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        Direction face = source != null ? WardedBlocksData.faceFromEntity(source, pos) : Direction.UP;
        WardedBlocksData.onWardStopped(level, pos, face, null);
        cir.setReturnValue(false);
    }
}
