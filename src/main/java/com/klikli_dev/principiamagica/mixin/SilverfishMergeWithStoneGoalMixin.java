// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.entity.monster.Silverfish$SilverfishMergeWithStoneGoal")
public abstract class SilverfishMergeWithStoneGoalMixin extends RandomStrollGoal {

    @Shadow
    private @Nullable Direction selectedDirection;

    @Shadow
    private boolean doMerge;

    protected SilverfishMergeWithStoneGoalMixin() {
        super((PathfinderMob) null, 0.0);
    }

    @Inject(method = "canUse", at = @At("RETURN"), cancellable = true)
    private void principiamagica$rejectWardedHost(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || !this.doMerge || this.selectedDirection == null) {
            return;
        }
        BlockPos pos = hostPos();
        if (pos == null) {
            return;
        }
        Level level = this.mob.level();
        if (!WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        WardedBlocksData.onWardStopped(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP));
        this.doMerge = false;
        cir.setReturnValue(false);
    }

    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void principiamagica$preventWardedMerge(CallbackInfo ci) {
        if (!this.doMerge || this.selectedDirection == null) {
            return;
        }
        BlockPos pos = hostPos();
        if (pos == null) {
            return;
        }
        Level level = this.mob.level();
        if (!WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        WardedBlocksData.onWardStopped(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP));
        this.doMerge = false;
        ci.cancel();
    }

    private @Nullable BlockPos hostPos() {
        if (this.selectedDirection == null) {
            return null;
        }
        return BlockPos.containing(this.mob.getX(), this.mob.getY() + 0.5, this.mob.getZ())
                .relative(this.selectedDirection);
    }
}
