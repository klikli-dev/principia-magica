// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin.client;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockGuard;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Inject(method = "performUseItemOn", at = @At("HEAD"))
    private void principiamagica$beginWardInteraction(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
                                                      CallbackInfoReturnable<InteractionResult> cir) {
        WardedBlockGuard.pushInteraction(player.level(), player, hit);
    }

    @Inject(method = "performUseItemOn", at = @At("RETURN"))
    private void principiamagica$endWardInteraction(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
                                                    CallbackInfoReturnable<InteractionResult> cir) {
        WardedBlockGuard.popInteraction(player.level());
    }
}
