// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RemoveBlockGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RemoveBlockGoal.class)
public abstract class RemoveBlockGoalMixin {

    @Shadow
    @Final
    private Mob removerMob;

    @Inject(method = "isValidTarget", at = @At("RETURN"), cancellable = true)
    private void principiamagica$rejectWardedTarget(LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || !(level instanceof Level realLevel)
                || !WardedBlocksData.isWarded(realLevel, pos)) {
            return;
        }
        cir.setReturnValue(false);
        Direction face = WardedBlocksData.faceFromEntity(this.removerMob, pos);
        WardedBlocksData.onWardStopped(realLevel, pos, face, WardedBlocksData.faceCenter(pos, face));
    }
}
