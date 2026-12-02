// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlock;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.sema.VaseFeed;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Renders the libation of the Sema Table in its basin, and the flow of the channels that feed it while its cycle runs. The flow follows
 * the channel models, see {@code sema_table_channel_lotus} and {@code sema_table_channel_papyrus}, which face north. The pose is turned
 * to the side of the channel with {@link LibationGeometry#applyFacing}, the same way the blockstate turns the models.
 */
public class SemaTableRenderer implements BlockEntityRenderer<VesselBlockEntity, SemaTableRenderState> {

    private static final SpriteId WATER_FLOW = new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/water_flow"));

    /**
     * Length of a channel along its top, from the basin to the vase, in pixels. Both models are this long.
     */
    private static final float CHANNEL_LENGTH = 12.0F;
    /**
     * The film stops one pixel short of the vase, so it does not reach into the vase.
     */
    private static final float FILM_LENGTH = CHANNEL_LENGTH - 1.0F;
    private static final int SEGMENTS = 6;
    /**
     * Half the width of the film: the channel is four pixels wide between its walls.
     */
    private static final float HALF_WIDTH = 1.75F;
    private static final float TEXTURE_PIXELS = 8.0F;
    private static final float FILM_LIFT = 0.05F;
    private static final int FILM_ALPHA = 0xB0;

    /**
     * The middle of the channel in x.
     */
    private static final float CHANNEL_X = 8.0F;
    /**
     * The top of the floor of the Lotus Vase channel. It is horizontal, its floor rests on the rims at y 12 and is thick enough to cover the
     * middle petal of the crown.
     */
    private static final float LOTUS_TOP_Y = 15.0F;
    /**
     * The pivot of the Papyrus Vase channel, at the bottom of the basin end of its floor. It is tilted by {@link #PAPYRUS_ANGLE_DEGREES}
     * around it, high enough that its floor clears the umbel. Both channels end at {@link #PIVOT_Z} over the basin.
     */
    private static final float PIVOT_Y = 12.6F;
    private static final float PIVOT_Z = 6.0F;
    private static final float PAPYRUS_ANGLE_DEGREES = 22.5F;

    private final SpriteGetter sprites;

    public SemaTableRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public SemaTableRenderState createRenderState() {
        return new SemaTableRenderState();
    }

    /**
     * The table is registered with the vessel block entity type, so it receives a vessel. Only a {@link SemaTableBlockEntity} has flows.
     */
    @Override
    public void extractRenderState(VesselBlockEntity blockEntity, SemaTableRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        Level level = blockEntity.getLevel();
        long gameTime = level != null ? level.getGameTime() : 0L;
        LiquidRenderer.extract(state, blockEntity.properties().liquid(),
                blockEntity.getDisplayedVolume(gameTime, partialTicks), blockEntity.getLibation().chain().color());

        state.flows.clear();
        if (!(blockEntity instanceof SemaTableBlockEntity table) || level == null || !table.isCycling()) {
            return;
        }
        BlockState blockState = table.getBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            VaseFeed feed = blockState.getValue(SemaTableBlock.feed(side));
            if (feed != VaseFeed.NONE && level.getBlockEntity(table.getBlockPos().relative(side)) instanceof VesselBlockEntity vase) {
                state.flows.add(new SemaTableRenderState.Flow(side, feed, vase.getLibation().chain().color()));
            }
        }
    }

    @Override
    public void submit(SemaTableRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        LiquidRenderer.submit(state, poseStack, submitNodeCollector, this.sprites);
        for (SemaTableRenderState.Flow flow : state.flows) {
            poseStack.pushPose();
            LibationGeometry.applyFacing(poseStack, flow.side());
            this.submitFilm(flow, state.lightCoords, poseStack, submitNodeCollector);
            poseStack.popPose();
        }
    }

    /**
     * Film of the flow in a channel, from the basin end towards the vase. The pose must already be turned to the side of the channel.
     */
    private void submitFilm(SemaTableRenderState.Flow flow, int light, PoseStack poseStack, SubmitNodeCollector collector) {
        TextureAtlasSprite sprite = this.sprites.get(WATER_FLOW);
        int color = FILM_ALPHA << 24 | flow.color();

        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) -> {
            float uHalf = HALF_WIDTH / TEXTURE_PIXELS;
            float v = 0.0F;
            for (int i = 0; i < SEGMENTS; i++) {
                LibationGeometry.Point a = channelPoint(flow.feed(), FILM_LENGTH * i / SEGMENTS);
                LibationGeometry.Point b = channelPoint(flow.feed(), FILM_LENGTH * (i + 1) / SEGMENTS);
                float length = (float) Math.hypot(b.y() - a.y(), b.z() - a.z());
                float v2 = v + length / TEXTURE_PIXELS;
                SpoutFilmRenderer.quad(pose, buffer, sprite, color, light,
                        new float[]{a.x() - HALF_WIDTH, a.y() + FILM_LIFT, a.z(), 0.5F - uHalf, v},
                        new float[]{a.x() + HALF_WIDTH, a.y() + FILM_LIFT, a.z(), 0.5F + uHalf, v},
                        new float[]{b.x() + HALF_WIDTH, b.y() + FILM_LIFT, b.z(), 0.5F + uHalf, v2},
                        new float[]{b.x() - HALF_WIDTH, b.y() + FILM_LIFT, b.z(), 0.5F - uHalf, v2});
                v = v2;
            }
        });
    }

    /**
     * @return the point on the top of a channel, at the distance along it from the basin end, in pixels of the model facing north.
     * The Lotus Vase channel is horizontal. The Papyrus Vase channel is tilted up towards the vase, rotated around its pivot.
     */
    private static LibationGeometry.Point channelPoint(VaseFeed feed, float distance) {
        if (feed == VaseFeed.PAPYRUS) {
            float angle = (float) Math.toRadians(PAPYRUS_ANGLE_DEGREES);
            float sin = Mth.sin(angle);
            float cos = Mth.cos(angle);
            // The top lies one pixel above the pivot before the tilt, the tilt turns it around the pivot
            return new LibationGeometry.Point(CHANNEL_X, PIVOT_Y + cos + distance * sin, PIVOT_Z + sin - distance * cos);
        }
        return new LibationGeometry.Point(CHANNEL_X, LOTUS_TOP_Y, PIVOT_Z - distance);
    }
}
