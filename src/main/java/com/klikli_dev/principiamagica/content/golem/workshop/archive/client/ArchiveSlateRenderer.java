// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive.client;

import com.klikli_dev.principiamagica.client.render.GlowRenderTypes;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the glowing inscriptions of an archive slate from the nine-bit used mask synced by the block entity and the offset standalone
 * models. The variant of a slot is the hash of the block position and slot index, and a newly used slot fades in over a few ticks with a few
 * glyph particles. A slate first seen with used slots (a chunk reload) shows them at once without a fade-in. Empty slates and slates past
 * the view distance do no render work, and the inscriptions are full-bright.
 */
public class ArchiveSlateRenderer implements BlockEntityRenderer<ArchiveSlateBlockEntity, ArchiveSlateRenderState> {

    /**
     * Ticks for a newly inscribed slot to fade in to full brightness.
     */
    private static final float FADE_TICKS = 8.0F;

    private static final long MODEL_SEED = 42L;
    private static final int INSCRIPTION_MODELS = 4 * 9;
    private static final int SLOT_MASK = (1 << ArchiveSlateBlockEntity.SLOTS) - 1;
    /**
     * Inscriptions are small details on the wall; beyond this distance drawing them is not worth the work.
     */
    private static final int VIEW_DISTANCE = 48;

    private final BlockStateModel[] cachedModels = new BlockStateModel[INSCRIPTION_MODELS];
    private final List<BakedQuad>[] cachedQuads = new List[INSCRIPTION_MODELS];

    public ArchiveSlateRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public ArchiveSlateRenderState createRenderState() {
        return new ArchiveSlateRenderState();
    }

    @Override
    public void extractRenderState(ArchiveSlateBlockEntity blockEntity, ArchiveSlateRenderState state, float partialTicks,
                                   Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockPos pos = blockEntity.getBlockPos();
        if (!pos.equals(state.lastPos)) {
            state.lastPos = pos.immutable();
            state.lastMask = -1;
        }
        int mask = blockEntity.usedMask() & SLOT_MASK;
        state.slotMask = mask;
        if (mask == 0) {
            state.lastMask = 0;
            return;
        }
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.baseState = blockState;
        state.blockPos = pos;
        Direction facing = blockState.getValue(BlockStateProperties.HORIZONTAL_FACING);
        state.facingDegrees = -facing.getOpposite().toYRot();
        Level level = blockEntity.getLevel();
        long now = level == null ? 0L : level.getGameTime();
        boolean initial = state.lastMask == -1;
        int newBits = initial ? 0 : mask & ~state.lastMask;
        if (newBits != 0 && level != null) {
            spawnInscribeParticles(level, pos, facing, newBits);
        }
        for (int slot = 0; slot < ArchiveSlateBlockEntity.SLOTS; slot++) {
            int bit = 1 << slot;
            if ((mask & bit) == 0) {
                state.slotAlphas[slot] = 0.0F;
                state.slotFadeStart[slot] = now;
                continue;
            }
            state.slotVariants[slot] = ArchiveSlateBlock.variant(pos, slot);
            if (initial) {
                state.slotAlphas[slot] = 1.0F;
                // Keep it fully inscribed on later frames too, without replaying the fade-in
                state.slotFadeStart[slot] = now - (long) FADE_TICKS;
            } else {
                if ((state.lastMask & bit) == 0) {
                    state.slotFadeStart[slot] = now;
                }
                float elapsed = now - state.slotFadeStart[slot] + partialTicks;
                state.slotAlphas[slot] = Mth.clamp(elapsed / FADE_TICKS, 0.0F, 1.0F);
            }
        }
        state.lastMask = mask;
    }

    private static void spawnInscribeParticles(Level level, BlockPos pos, Direction facing, int newBits) {
        Direction left = facing.getClockWise();
        for (int slot = 0; slot < ArchiveSlateBlockEntity.SLOTS; slot++) {
            if ((newBits & (1 << slot)) == 0) {
                continue;
            }
            int column = slot % 3;
            int row = slot / 3;
            double leftOffset = (1 - column) * 5.0 / 16.0;
            double upOffset = (1 - row) * 5.0 / 16.0;
            double x = pos.getX() + 0.5 + left.getStepX() * leftOffset + facing.getStepX() * 0.55;
            double y = pos.getY() + 0.5 + upOffset;
            double z = pos.getZ() + 0.5 + left.getStepZ() * leftOffset + facing.getStepZ() * 0.55;
            level.addParticle(ParticleTypes.ENCHANT, x, y, z, 0.0, 0.0, 0.0);
            level.addParticle(ParticleTypes.ENCHANT, x, y, z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void submit(ArchiveSlateRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (state.slotMask == 0) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        submitNodeCollector.submitCustomGeometry(poseStack, GlowRenderTypes.UNLIT_BLOCK,
                (pose, buffer) -> {
                    QuadInstance instance = new QuadInstance();
                    instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
                    for (int slot = 0; slot < ArchiveSlateBlockEntity.SLOTS; slot++) {
                        if ((state.slotMask & (1 << slot)) == 0 || state.slotAlphas[slot] <= 0.0F) {
                            continue;
                        }
                        int column = slot % 3;
                        int row = slot / 3;
                        List<BakedQuad> quads = this.quads(state.slotVariants[slot], column, row);
                        if (quads.isEmpty()) {
                            continue;
                        }
                        int alpha = Mth.clamp(Math.round(state.slotAlphas[slot] * 255.0F), 0, 255);
                        instance.setColor((alpha << 24) | 0xFFFFFF);
                        for (BakedQuad quad : quads) {
                            buffer.putBakedQuad(pose, quad, instance);
                        }
                    }
                });
        poseStack.popPose();
    }

    private List<BakedQuad> quads(int variant, int column, int row) {
        int index = Math.floorMod(variant, 4) * 9 + column * 3 + row;
        BlockStateModel model = ArchiveStandaloneModels.model(ArchiveStandaloneModels.inscription(variant, column, row));
        if (model == null) {
            return List.of();
        }
        if (this.cachedModels[index] != model || this.cachedQuads[index] == null) {
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(MODEL_SEED), parts);
            List<BakedQuad> quads = new ArrayList<>();
            for (BlockStateModelPart part : parts) {
                for (Direction direction : Direction.values()) {
                    quads.addAll(part.getQuads(direction));
                }
                quads.addAll(part.getQuads(null));
            }
            this.cachedModels[index] = model;
            this.cachedQuads[index] = List.copyOf(quads);
        }
        return this.cachedQuads[index];
    }

    @Override
    public boolean shouldRender(ArchiveSlateBlockEntity blockEntity, Vec3 cameraPosition) {
        return blockEntity.usedMask() != 0
                && Vec3.atCenterOf(blockEntity.getBlockPos()).closerThan(cameraPosition, this.getViewDistance());
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(ArchiveSlateBlockEntity blockEntity) {
        // The inscription models stay inside the block cube
        return new AABB(blockEntity.getBlockPos());
    }
}
