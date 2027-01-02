// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PointedDripstoneBlock.class)
public abstract class PointedDripstoneBlockMixin {

    @Inject(method = "onProjectileHit", at = @At("HEAD"), cancellable = true)
    private void principiamagica$preventWardedTridentBreak(Level level, BlockState state, BlockHitResult blockHit,
                                                           Projectile projectile, CallbackInfo ci) {
        if (level.isClientSide() || !(projectile instanceof ThrownTrident)) {
            return;
        }
        BlockPos pos = blockHit.getBlockPos();
        if (!WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        WardedBlocksData.onWardStopped(level, pos, blockHit.getDirection(), blockHit.getLocation());
        ci.cancel();
    }
}
