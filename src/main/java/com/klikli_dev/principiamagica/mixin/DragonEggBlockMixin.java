// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DragonEggBlock.class)
public abstract class DragonEggBlockMixin {

    @Inject(method = "teleport", at = @At("HEAD"), cancellable = true)
    private void principiamagica$preventWardedTeleport(BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
        if (!WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        WardedBlocksData.onWardStopped(level, pos, Direction.UP, null);
        ci.cancel();
    }
}
