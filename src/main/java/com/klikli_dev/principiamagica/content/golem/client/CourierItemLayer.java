// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import com.geckolib.util.RenderUtil;
import com.klikli_dev.principiamagica.content.golem.entity.CourierDouble;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the courier's double's items, as {@link GolemItemLayer} draws the golem's: the back item on the back, the golem's tool in the right hand, and the
 * item it hands over between the hands. The items are synced display copies, see {@link CourierDouble#getCarried}: the double holds no items.
 */
public class CourierItemLayer extends BlockAndItemGeoLayer<CourierDouble, Void, GolemRenderState> {

    public CourierItemLayer(EntityRendererProvider.Context context, GeoRenderer<CourierDouble, Void, GolemRenderState> renderer) {
        super(context, renderer);
    }

    @Override
    protected List<RenderData> getRelevantBones(CourierDouble animatable, @Nullable Void relatedObject, GolemRenderState renderState, float partialTick) {
        List<RenderData> items = new ArrayList<>();
        addItem(items, animatable, animatable.getBackItem(), GolemItemLayer.BACK_BONE, ItemDisplayContext.FIXED);
        addItem(items, animatable, animatable.getTool(), GolemItemLayer.HAND_BONE, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        addItem(items, animatable, animatable.getCarried(), GolemItemLayer.CARRY_BONE, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        return items;
    }

    private void addItem(List<RenderData> items, CourierDouble animatable, ItemStack stack, String bone, ItemDisplayContext displayContext) {
        if (!stack.isEmpty()) {
            items.add(RenderData.item(bone, displayContext, RenderUtil.createRenderStateForItem(stack, this.itemModelResolver, displayContext, animatable)));
        }
    }

    @Override
    public void addRenderData(CourierDouble animatable, @Nullable Void relatedObject, GolemRenderState renderState, float partialTick) {
        List<RenderData> contents = this.getRelevantBones(animatable, relatedObject, renderState, partialTick);
        if (!contents.isEmpty()) {
            renderState.addGeckolibData(CONTENTS, contents);
        }
    }

    @Override
    protected void submitItemStackRender(PoseStack poseStack, GeoBone bone, ItemStackRenderState stackState, ItemDisplayContext displayContext, GolemRenderState renderState, SubmitNodeCollector renderTasks, int packedLight) {
        poseStack.pushPose();
        GolemItemLayer.placeOnBone(poseStack, bone.name(), displayContext);
        super.submitItemStackRender(poseStack, bone, stackState, displayContext, renderState, renderTasks, packedLight);
        poseStack.popPose();
    }
}
