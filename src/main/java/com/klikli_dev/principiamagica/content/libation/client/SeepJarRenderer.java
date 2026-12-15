// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepStreamPath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the streams of seeped water from a seep jar to the receivers that took its water in the last cycle, see
 * {@link SeepJarBlockEntity#streamTargets()}: a thin camera-facing ribbon of animated water along the arc of
 * {@link SeepStreamPath}, like the surface of a liquid in {@link LiquidRenderer}. The texture scrolls along the arc
 * so the water flows, and the width breathes gently. Twelve segments per stream keep it cheap, and the block entity
 * renderer only runs within its view distance of the camera.
 */
public class SeepJarRenderer implements BlockEntityRenderer<SeepJarBlockEntity, SeepJarRenderState> {

    private static final SpriteId WATER_FLOW = new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/water_flow"));

    /**
     * Segments per stream ribbon: enough for a smooth arc at this range, few enough to stay cheap.
     */
    private static final int SEGMENTS = 12;
    /**
     * Half the width of a ribbon at its widest, in blocks.
     */
    private static final double HALF_WIDTH = 0.045;
    /**
     * How many times the water texture repeats along one stream.
     */
    private static final double TEXTURE_REPEATS = 3.0;
    /**
     * How fast the texture scrolls, in repeats per tick.
     */
    private static final double FLOW_SPEED = 0.045;
    private static final int ALPHA = 0xB3;

    private final SpriteGetter sprites;

    public SeepJarRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public SeepJarRenderState createRenderState() {
        return new SeepJarRenderState();
    }

    @Override
    public void extractRenderState(SeepJarBlockEntity blockEntity, SeepJarRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.streams.clear();
        state.color = ALPHA << 24 | LiquidRenderer.WATER_COLOR;
        long gameTime = blockEntity.getLevel() != null ? blockEntity.getLevel().getGameTime() : 0L;
        double time = gameTime + partialTicks;
        state.flowOffset = (float) (time * FLOW_SPEED % 1.0);

        List<BlockPos> targets = blockEntity.streamTargets();
        if (targets.isEmpty() || blockEntity.streamFlow() <= 0) {
            return;
        }
        BlockPos jar = blockEntity.getBlockPos();
        // The flow fattens the ribbon a little: a jar feeding several receivers through one cycle draws thin streams.
        double flowScale = Mth.clamp(0.75 + blockEntity.streamFlow() / 200.0, 0.75, 1.25);
        for (BlockPos target : targets) {
            state.streams.add(this.ribbon(jar, target, cameraPosition, time, flowScale));
        }
    }

    /**
     * Builds the camera-facing ribbon of one arc in jar-local coordinates: at every sample the ribbon reaches a
     * little to the left and right of the path, perpendicular to the view, tapering towards the ends.
     */
    private SeepJarRenderState.Stream ribbon(BlockPos jar, BlockPos target, Vec3 camera, double time, double flowScale) {
        List<Vec3> points = SeepStreamPath.sample(jar, target, SEGMENTS, time);
        double wobble = 1.0 + 0.15 * Math.sin(time * 0.35 + SeepStreamPath.phase(jar, target));
        List<Vec3> left = new ArrayList<>(points.size());
        List<Vec3> right = new ArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) {
            double t = (double) i / SEGMENTS;
            Vec3 point = points.get(i);
            Vec3 prev = points.get(Math.max(0, i - 1));
            Vec3 next = points.get(Math.min(points.size() - 1, i + 1));
            Vec3 tangent = next.subtract(prev);
            Vec3 side = tangent.cross(camera.subtract(point));
            if (side.lengthSqr() < 1.0E-10) {
                side = tangent.cross(tangent.y() < 0.99 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0));
            }
            double taper = 0.55 + 0.45 * Math.sin(Math.PI * Mth.clamp(t, 0.0, 1.0));
            double half = HALF_WIDTH * taper * wobble * flowScale;
            Vec3 offset = side.lengthSqr() > 1.0E-12 ? side.normalize().scale(half) : new Vec3(half, 0.0, 0.0);
            left.add(point.add(offset).subtract(jar.getX(), jar.getY(), jar.getZ()));
            right.add(point.subtract(offset).subtract(jar.getX(), jar.getY(), jar.getZ()));
        }
        return new SeepJarRenderState.Stream(left, right);
    }

    @Override
    public void submit(SeepJarRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (state.streams.isEmpty()) {
            return;
        }
        TextureAtlasSprite sprite = this.sprites.get(WATER_FLOW);
        int light = state.lightCoords;
        int color = state.color;
        for (SeepJarRenderState.Stream stream : state.streams) {
            submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) -> {
                for (int i = 0; i < SEGMENTS; i++) {
                    float u0 = textureU(i, state.flowOffset);
                    float u1 = textureU(i + 1, state.flowOffset);
                    // Both windings, like the walls of {@link LiquidRenderer}: the ribbon shows from either side.
                    quad(pose, buffer, stream, i, u0, u1, sprite, color, light, false);
                    quad(pose, buffer, stream, i, u0, u1, sprite, color, light, true);
                }
            });
        }
    }

    private static float textureU(int segment, float flowOffset) {
        float u = (float) (segment / (double) SEGMENTS * TEXTURE_REPEATS) - flowOffset;
        return u - (float) Math.floor(u);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, SeepJarRenderState.Stream stream, int index,
                             float u0, float u1, TextureAtlasSprite sprite, int color, int light, boolean reversed) {
        Vec3 a = stream.left().get(index);
        Vec3 b = stream.right().get(index);
        Vec3 c = stream.right().get(index + 1);
        Vec3 d = stream.left().get(index + 1);
        if (!reversed) {
            vertex(pose, buffer, a, u0, 0.0F, sprite, color, light);
            vertex(pose, buffer, b, u0, 1.0F, sprite, color, light);
            vertex(pose, buffer, c, u1, 1.0F, sprite, color, light);
            vertex(pose, buffer, d, u1, 0.0F, sprite, color, light);
        } else {
            vertex(pose, buffer, a, u0, 0.0F, sprite, color, light);
            vertex(pose, buffer, d, u1, 0.0F, sprite, color, light);
            vertex(pose, buffer, c, u1, 1.0F, sprite, color, light);
            vertex(pose, buffer, b, u0, 1.0F, sprite, color, light);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 point, float u, float v,
                               TextureAtlasSprite sprite, int color, int light) {
        buffer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
                .setColor(color)
                .setUv(sprite.getU(u), sprite.getV(v))
                .setLight(light);
    }
}
