// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin.client;

import com.klikli_dev.principiamagica.content.stylus.client.StylusLensTracker;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures the third-person held-item lens position of players holding a Casting Stylus.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void principiamagica$beginThirdPersonLensCapture(ArmedEntityRenderState state, ItemStackRenderState item,
                                                              ItemStack itemStack, HumanoidArm arm, PoseStack poseStack,
                                                              SubmitNodeCollector submitNodeCollector, int lightCoords,
                                                              CallbackInfo ci) {
        if (itemStack.getItem() instanceof CastingStylusItem && state instanceof AvatarRenderState avatar) {
            StylusLensTracker.beginThirdPerson(avatar.id, arm == HumanoidArm.LEFT);
        }
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void principiamagica$endThirdPersonLensCapture(ArmedEntityRenderState state, ItemStackRenderState item,
                                                            ItemStack itemStack, HumanoidArm arm, PoseStack poseStack,
                                                            SubmitNodeCollector submitNodeCollector, int lightCoords,
                                                            CallbackInfo ci) {
        if (itemStack.getItem() instanceof CastingStylusItem && state instanceof AvatarRenderState) {
            StylusLensTracker.endCapture();
        }
    }
}
