// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Renders the liquid of a libation channel: the surface of its core and of the arm of each connected side. Where a connected neighbour's
 * surface is lower, the higher channel draws the wall down to it, see {@link #extractWalls}. The model is in block space, so no transform is
 * needed.
 */
public class ChannelRenderer implements BlockEntityRenderer<ChannelBlockEntity, ChannelRenderState> {

    /**
     * Surfaces closer than this, in pixels, are level: no wall is drawn between them, so nothing z-fights.
     */
    private static final float WALL_EPSILON = 0.01F;

    private final SpriteGetter sprites;

    public ChannelRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public ChannelRenderState createRenderState() {
        return new ChannelRenderState();
    }

    @Override
    public void extractRenderState(ChannelBlockEntity blockEntity, ChannelRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        long gameTime = blockEntity.getLevel() == null ? 0L : blockEntity.getLevel().getGameTime();
        float amount = blockEntity.getDisplayedVolume(gameTime, partialTicks);
        LiquidRenderer.extract(state, ChannelBlockEntity.LIQUID_CORE, amount, ChainColors.colorAt(blockEntity.getLibation().chain(), gameTime, partialTicks));
        state.sections = ChannelBlockEntity.liquidSections(blockEntity.getBlockState());
        extractWalls(blockEntity, state, gameTime, partialTicks, amount);
    }

    /**
     * The higher of two connected channels owns the wall between them. For each connected side with a channel whose surface is lower, the wall
     * runs along the outer edge of this side's arm, from this surface down to the neighbour's surface. An empty neighbour's surface is the
     * floor. The levels are the eased ones the surfaces use, so the wall moves with them. Only the direct neighbours are read.
     */
    private static void extractWalls(ChannelBlockEntity channel, ChannelRenderState state, long gameTime, float partialTicks, float amount) {
        state.walls.clear();
        Level level = channel.getLevel();
        if (level == null || amount <= 0.0F) {
            return;
        }
        float ownLevel = ChannelBlockEntity.LIQUID_CORE.surfaceLevel(amount);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (channel.getBlockState().getValue(ChannelBlock.sideProperty(side)) != ChannelSide.CONNECTED) {
                continue;
            }
            BlockPos neighbourPos = channel.getBlockPos().relative(side);
            if (!(level.getBlockEntity(neighbourPos) instanceof ChannelBlockEntity neighbour)) {
                continue;
            }
            float neighbourAmount = neighbour.getDisplayedVolume(gameTime, partialTicks);
            float neighbourLevel = ChannelBlockEntity.LIQUID_CORE.surfaceLevel(neighbourAmount);
            if (ownLevel <= neighbourLevel + WALL_EPSILON) {
                continue;
            }
            state.walls.add(wallOnSide(side, ChannelBlockEntity.LIQUID_CORE.surfaceY(amount), ChannelBlockEntity.LIQUID_CORE.surfaceY(neighbourAmount)));
        }
    }

    /**
     * @return the wall along the outer edge of the arm of the side, between the two heights, in blocks.
     */
    private static LiquidRenderer.Wall wallOnSide(Direction side, float yTop, float yBottom) {
        LiquidArea arm = ChannelBlockEntity.armLiquid(side);
        float p = LibationGeometry.PIXEL;
        return switch (side) {
            case NORTH -> new LiquidRenderer.Wall(arm.minX() * p, arm.minZ() * p, arm.maxX() * p, arm.minZ() * p, yBottom, yTop);
            case SOUTH -> new LiquidRenderer.Wall(arm.minX() * p, arm.maxZ() * p, arm.maxX() * p, arm.maxZ() * p, yBottom, yTop);
            case EAST -> new LiquidRenderer.Wall(arm.maxX() * p, arm.minZ() * p, arm.maxX() * p, arm.maxZ() * p, yBottom, yTop);
            default -> new LiquidRenderer.Wall(arm.minX() * p, arm.minZ() * p, arm.minX() * p, arm.maxZ() * p, yBottom, yTop);
        };
    }

    @Override
    public void submit(ChannelRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        for (LiquidArea section : state.sections) {
            state.liquid = section;
            LiquidRenderer.submit(state, poseStack, submitNodeCollector, this.sprites);
        }
        for (LiquidRenderer.Wall wall : state.walls) {
            LiquidRenderer.submitWall(state, poseStack, submitNodeCollector, this.sprites, wall);
        }
    }
}
