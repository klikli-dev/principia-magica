// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabEntity;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

public class ScarabEntityRenderer extends GeoEntityRenderer<SeekingScarabEntity, ScarabRenderState> {

    private static final int SPECTRAL_GOLD = 0xD8FFE38A;

    public ScarabEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new ScarabModel());
        this.withRenderLayer(new ScarabGlowLayer<>(this));
    }

    @Override
    public ScarabRenderState createRenderState(SeekingScarabEntity animatable, @Nullable Void relatedObject) {
        return new ScarabRenderState();
    }

    @Override
    public void extractRenderState(SeekingScarabEntity entity, ScarabRenderState renderState, float partialTick) {
        super.extractRenderState(entity, renderState, partialTick);
        renderState.yRot = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        renderState.xRot = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        renderState.target = entity.getTarget();
    }

    @Override
    public @Nullable RenderType getRenderType(ScarabRenderState renderState, Identifier texture) {
        return RenderTypes.entityTranslucentEmissive(texture);
    }

    @Override
    public int getRenderColor(SeekingScarabEntity animatable, @Nullable Void relatedObject, float partialTick) {
        return SPECTRAL_GOLD;
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<ScarabRenderState> renderPassInfo) {
        ScarabRenderState state = renderPassInfo.renderState();
        renderPassInfo.poseStack().translate(0.0F, 0.1F, 0.0F);
        renderPassInfo.poseStack().mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));
        renderPassInfo.poseStack().mulPose(Axis.XP.rotationDegrees(-state.xRot));
    }
}
