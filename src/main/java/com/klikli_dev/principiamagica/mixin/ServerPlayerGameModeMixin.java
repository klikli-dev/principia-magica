// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockGuard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void principiamagica$beginWardInteraction(ServerPlayer player, Level level, ItemStack stack,
                                                      InteractionHand hand, BlockHitResult hit,
                                                      CallbackInfoReturnable<InteractionResult> cir) {
        WardedBlockGuard.pushInteraction(level, player, hit);
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void principiamagica$endWardInteraction(ServerPlayer player, Level level, ItemStack stack,
                                                    InteractionHand hand, BlockHitResult hit,
                                                    CallbackInfoReturnable<InteractionResult> cir) {
        WardedBlockGuard.popInteraction(level);
    }
}
