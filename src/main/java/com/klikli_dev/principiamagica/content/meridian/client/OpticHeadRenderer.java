// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.client.ChainColors;
import com.klikli_dev.principiamagica.content.libation.client.LiquidRenderState;
import com.klikli_dev.principiamagica.content.libation.client.LiquidRenderer;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shared BlockEntityRenderer helpers for all aimable Meridian optical blocks: renders an orientation-synced brass
 * aiming ring/reticle, unrest glow when slipped by Isfet, floating reagent items in {@link LensStandBlockEntity},
 * and internal fluid levels in {@link LibationPrismBlockEntity}.
 */
public class OpticHeadRenderer<T extends BlockEntity & OpticNode> implements BlockEntityRenderer<T, OpticHeadRenderer.State> {

    private static final int BRASS_COLOR = 0xA08347;
    private static final int ELECTRUM_COLOR = 0xF2E08A;
    private static final int LOCKED_COLOR = 0x59A69A;
    private static final int SLIPPED_COLOR = 0xE05A3A;
    /**
     * The open glass frame of the Libation Prism runs from x and z 4 to 12, its floor top is at y=3 and its rim top at y=13. The liquid rests
     * on that floor, sits slightly inset from the glass so nothing z-fights, and stops below the rim even when full.
     */
    private static final LiquidArea PRISM_AREA = new LiquidArea(4.25F, 11.75F, 4.25F, 11.75F, 3.0F, 12.5F, VesselLimits.T2.maxVolume());

    private final ItemModelResolver itemModelResolver;
    private final SpriteGetter sprites;
    private final float ringY;
    private final float ringRadius;

    public OpticHeadRenderer(BlockEntityRendererProvider.Context context, float ringY, float ringRadius) {
        this.itemModelResolver = context.itemModelResolver();
        this.sprites = context.sprites();
        this.ringY = ringY;
        this.ringRadius = ringRadius;
    }

    public static OpticHeadRenderer<CelestialCollectorBlockEntity> collector(BlockEntityRendererProvider.Context ctx) {
        return new OpticHeadRenderer<>(ctx, 0.85F, 0.3125F); // 5.0 px ring radius
    }

    public static OpticHeadRenderer<RelayMirrorBlockEntity> mirror(BlockEntityRendererProvider.Context ctx) {
        return new OpticHeadRenderer<>(ctx, 0.85F, 0.30F);
    }

    public static OpticHeadRenderer<LensStandBlockEntity> lens(BlockEntityRendererProvider.Context ctx) {
        return new OpticHeadRenderer<>(ctx, 0.85F, 0.32F);
    }

    public static OpticHeadRenderer<LibationPrismBlockEntity> libationPrism(BlockEntityRendererProvider.Context ctx) {
        return new OpticHeadRenderer<>(ctx, 0.85F, 0.38F);
    }

    public static OpticHeadRenderer<SplitterPrismBlockEntity> splitter(BlockEntityRendererProvider.Context ctx) {
        return new OpticHeadRenderer<>(ctx, 0.85F, 0.3125F); // 5.0 px ring radius
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        state.aim = be.aim();
        state.slipped = be.isSlipped();
        state.electrum = (be instanceof RelayMirrorBlockEntity mirror && mirror.isElectrum())
                || (be instanceof LibationPrismBlockEntity prism && prism.isElectrum());
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.time = gameTime + partialTicks;
        state.cameraRelative = cameraPosition.subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
        state.liquid.visible = false;
        state.item.clear();
        if (be instanceof LensStandBlockEntity lens) {
            this.itemModelResolver.updateForTopItem(state.item, lens.getItem(), ItemDisplayContext.FIXED, be.getLevel(), null, (int) be.getBlockPos().asLong());
        } else if (be instanceof LibationPrismBlockEntity prism) {
            float vol = prism.getDisplayedVolume(gameTime, partialTicks);
            state.liquid.lightCoords = state.lightCoords;
            LiquidArea area = new LiquidArea(4.25F, 11.75F, 4.25F, 11.75F, 3.0F, 12.5F, prism.libationTank().capacity());
            LiquidRenderer.extract(state.liquid, area, vol, ChainColors.colorAt(prism.getLibation().chain(), gameTime, partialTicks));
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (state.liquid.visible) {
            // Only the Libation Prism uses the liquid state here; its open frame needs the fluid body with sides.
            LiquidRenderer.submitVolume(state.liquid, poseStack, submitNodeCollector, this.sprites);
        }

        int baseColor = state.electrum ? ELECTRUM_COLOR : BRASS_COLOR;
        int rgb = state.slipped ? SLIPPED_COLOR : (state.aim.locked() ? LOCKED_COLOR : baseColor);
        float alpha = state.slipped ? (0.55F + 0.35F * Mth.sin(state.time * 0.35F)) : 0.72F;

        // Floating reagent item inside the Lens Stand ring
        if (!state.item.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.5, this.ringY + Mth.sin(state.time * 0.08F) * 0.03F, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.time * 1.4F));
            poseStack.scale(0.42F, 0.42F, 0.42F);
            state.item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        // Oriented brass sight ring & short aiming needle
        Vec3 dir = state.aim.direction();
        int color = MeridianRenderTypes.argb(rgb, alpha);
        submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.GLOW, (pose, consumer) -> {
            MeridianRenderTypes.ringLoop(consumer, pose, 0.5F, this.ringY, 0.5F, this.ringRadius, 0.032F, 16,
                    dir, color);
            Vec3 from = new Vec3(0.5, this.ringY, 0.5);
            Vec3 to = from.add(dir.scale(this.ringRadius + 0.22F));
            MeridianRenderTypes.beamSegment(consumer, pose, from, to, state.cameraRelative, 0.022F, color, 1.0F);
        });
    }

    public static final class State extends BlockEntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public final LiquidRenderState liquid = new LiquidRenderState();
        public OpticAim aim = OpticAim.DEFAULT;
        public boolean slipped;
        public boolean electrum;
        public float time;
        public Vec3 cameraRelative = Vec3.ZERO;
    }
}
