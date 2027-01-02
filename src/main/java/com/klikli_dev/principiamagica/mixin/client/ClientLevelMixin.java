// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin.client;

import com.klikli_dev.principiamagica.content.stylus.client.ClientWardHits;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

    /**
     * A warded block must not spawn the normal block debris when hit: instead the ward flares at the hit face.
     */
    @Inject(method = "addBreakingBlockEffect(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/phys/HitResult;)V",
            at = @At("HEAD"), cancellable = true)
    private void principiamagica$wardHitEffect(BlockPos pos, Direction direction, @Nullable HitResult hitResult,
                                               CallbackInfo ci) {
        ClientLevel level = (ClientLevel) (Object) this;
        if (WardedBlocksData.isWarded(level, pos)) {
            ClientWardHits.onLocalBlockHit(level, pos, direction, hitResult);
            ci.cancel();
        }
    }
}
