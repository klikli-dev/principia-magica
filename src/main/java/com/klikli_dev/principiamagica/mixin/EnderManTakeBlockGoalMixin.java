// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal")
public abstract class EnderManTakeBlockGoalMixin {

    @Unique
    private static final ThreadLocal<Boolean> PRINCIPIAMAGICA_SKIP_CARRY = ThreadLocal.withInitial(() -> false);

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean principiamagica$preventWardedPickup(Level level, BlockPos pos, boolean movedByPiston) {
        if (WardedBlocksData.isWarded(level, pos)) {
            WardedBlocksData.onWardStopped(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP));
            PRINCIPIAMAGICA_SKIP_CARRY.set(true);
            return false;
        }
        PRINCIPIAMAGICA_SKIP_CARRY.set(false);
        return level.removeBlock(pos, movedByPiston);
    }

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/EnderMan;setCarriedBlock(Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void principiamagica$skipWardedCarry(EnderMan enderman, BlockState carriedState) {
        boolean skip = Boolean.TRUE.equals(PRINCIPIAMAGICA_SKIP_CARRY.get());
        PRINCIPIAMAGICA_SKIP_CARRY.remove();
        if (!skip) {
            enderman.setCarriedBlock(carriedState);
        }
    }
}
