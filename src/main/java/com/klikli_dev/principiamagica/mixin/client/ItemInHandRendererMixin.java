// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin.client;

import com.klikli_dev.principiamagica.content.stylus.client.StylusChannelRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.StylusLensTracker;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the first-person item render of a Casting Stylus so the item render state reports the true lens position in
 * that hand pose (FOV, bobbing, use animation, main/off hand and left-handedness included).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void principiamagica$beginFirstPersonLensCapture(LivingEntity mob, ItemStack itemStack,
                                                              ItemDisplayContext type, PoseStack poseStack,
                                                              SubmitNodeCollector submitNodeCollector,
                                                              int lightCoords, CallbackInfo ci) {
        if (itemStack.getItem() instanceof CastingStylusItem && type.firstPerson()) {
            StylusLensTracker.beginFirstPerson(type.leftHand());
        }
    }

    @Inject(method = "renderItem", at = @At("RETURN"))
    private void principiamagica$endFirstPersonLensCapture(LivingEntity mob, ItemStack itemStack,
                                                            ItemDisplayContext type, PoseStack poseStack,
                                                            SubmitNodeCollector submitNodeCollector,
                                                            int lightCoords, CallbackInfo ci) {
        if (itemStack.getItem() instanceof CastingStylusItem && type.firstPerson()) {
            StylusLensTracker.endCapture();
        }
    }

    /**
     * Renders the local first-person channel ray in the hand pass, after the hand item was submitted. The hand pass
     * draws over the world with a cleared depth buffer, so this is the only place the ray can visibly start at the
     * stylus lens instead of being covered by the held item.
     */
    @Inject(method = "renderHandsWithItems", at = @At("TAIL"))
    private void principiamagica$renderFirstPersonChannel(float frameInterp, PoseStack poseStack,
                                                            SubmitNodeCollector submitNodeCollector,
                                                            LocalPlayer player, int lightCoords, CallbackInfo ci) {
        StylusChannelRenderer.renderFirstPersonHandOverlay(player, frameInterp, submitNodeCollector);
    }
}
