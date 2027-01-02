// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private static void principiamagica$preventWardedPush(BlockState state, Level level, BlockPos pos, Direction direction,
                                                         boolean allowDestroyable, Direction connectionDirection,
                                                         CallbackInfoReturnable<Boolean> cir) {
        if (WardedBlocksData.isWarded(level, pos)) {
            Direction face = direction.getOpposite();
            WardedBlocksData.onWardStopped(level, pos, face, WardedBlocksData.faceCenter(pos, face));
            cir.setReturnValue(false);
        }
    }
}
