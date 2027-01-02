// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelDestroyBlockMixin {

    /**
     * Blocks {@code destroyBlock} with an entity breaker (mobs, golems, ...) on a warded block, while leaving
     * command/support-loss destruction (null breaker) and creative players to the cleanup hook.
     */
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void principiamagica$preventWardedDestroy(BlockPos pos, boolean dropResources, @Nullable Entity breaker,
                                                      int updateLimit, CallbackInfoReturnable<Boolean> cir) {
        if (breaker == null || (breaker instanceof Player player && player.isCreative())) {
            return;
        }
        Level level = (Level) (Object) this;
        if (WardedBlocksData.isWarded(level, pos)) {
            Direction face = WardedBlocksData.faceFromEntity(breaker, pos);
            WardedBlocksData.onWardStopped(level, pos, face, WardedBlocksData.faceCenter(pos, face));
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}
