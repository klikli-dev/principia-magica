// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockGuard;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @Inject(method = "useOn", at = @At("HEAD"))
    private void principiamagica$beginWardItemUse(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        WardedBlockGuard.pushItemUse(context, (ItemStack) (Object) this);
    }

    @Inject(method = "useOn", at = @At("RETURN"), cancellable = true)
    private void principiamagica$endWardItemUse(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (WardedBlockGuard.popItemUse(context.getLevel())) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Inject(method = "onItemUseFirst", at = @At("HEAD"))
    private void principiamagica$beginWardItemFirstUse(UseOnContext context,
                                                      CallbackInfoReturnable<InteractionResult> cir) {
        WardedBlockGuard.pushItemUse(context, (ItemStack) (Object) this);
    }

    @Inject(method = "onItemUseFirst", at = @At("RETURN"), cancellable = true)
    private void principiamagica$endWardItemFirstUse(UseOnContext context,
                                                     CallbackInfoReturnable<InteractionResult> cir) {
        if (WardedBlockGuard.popItemUse(context.getLevel())) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
