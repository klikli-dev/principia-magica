// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(PistonStructureResolver.class)
public abstract class PistonStructureResolverMixin {

    @Shadow
    @Final
    private Level level;

    @Shadow
    @Final
    private List<BlockPos> toDestroy;

    /**
     * A block with {@code PushReaction.DESTROY} is added to the destroy list even though {@code isPushable} returned
     * false for it, so the resolver must refuse a warded block in that list as well.
     */
    @Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
    private void principiamagica$blockWardedDestroyReaction(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || this.toDestroy.isEmpty()) {
            return;
        }
        for (BlockPos pos : this.toDestroy) {
            if (WardedBlocksData.isWarded(this.level, pos)) {
                cir.setReturnValue(false);
                return;
            }
        }
    }
}
