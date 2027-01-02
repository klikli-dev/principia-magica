// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin.client;

import com.klikli_dev.principiamagica.content.stylus.client.StylusLensTracker;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reports the fully transformed item layer pose right after the display/local transforms were applied, so the lens
 * capture uses the exact same transform the item is rendered with.
 */
@Mixin(targets = "net.minecraft.client.renderer.item.ItemStackRenderState$LayerRenderState")
public abstract class ItemStackRenderStateLayerMixin {

    @Inject(method = "submit",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;applyTransform(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;)V",
                    shift = At.Shift.AFTER))
    private void principiamagica$captureLensPose(PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                                 int lightCoords, int overlayCoords, int outlineColor,
                                                 CallbackInfo ci) {
        StylusLensTracker.capture(poseStack.last().pose());
    }
}
