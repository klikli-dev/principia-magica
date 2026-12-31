// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;

/**
 * Renders the surface of a liquid as a single quad with the animated still water sprite, tinted by the principles.
 */
public final class LiquidRenderer {

    public static final int SURFACE_ALPHA = 0xCC;
    public static final int WATER_COLOR = 0x3F76E4;

    private static final SpriteId WATER_STILL = new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/water_still"));

    private LiquidRenderer() {
    }

    /**
     * Extracts a liquid, with its surface height scaled by the amount. Draws nothing for an amount of zero.
     *
     * @param amount the amount in mB to draw, which the clients ease, see {@link AmountSmoother}.
     * @param tint   the RGB colour of the liquid, such as {@link #WATER_COLOR} or the blended colour of principles.
     */
    public static void extract(LiquidRenderState state, LiquidArea liquid, float amount, int tint) {
        state.liquid = liquid;
        state.visible = amount > 0.0F;
        state.surfaceLevel = liquid.surfaceLevel(amount);
        state.surfaceY = liquid.surfaceY(amount);
        state.color = SURFACE_ALPHA << 24 | tint;
    }

    public static void submit(LiquidRenderState state, PoseStack poseStack, SubmitNodeCollector collector, SpriteGetter sprites) {
        if (!state.visible) {
            return;
        }

        TextureAtlasSprite sprite = sprites.get(WATER_STILL);
        LiquidArea liquid = state.liquid;
        float x0 = liquid.minX() * LibationGeometry.PIXEL;
        float x1 = liquid.maxX() * LibationGeometry.PIXEL;
        float z0 = liquid.minZ() * LibationGeometry.PIXEL;
        float z1 = liquid.maxZ() * LibationGeometry.PIXEL;
        float y = state.surfaceY;
        int color = state.color;
        int light = state.lightCoords;

        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) -> {
            vertex(pose, buffer, x0, y, z0, sprite.getU(0.0F), sprite.getV(0.0F), color, light);
            vertex(pose, buffer, x0, y, z1, sprite.getU(0.0F), sprite.getV(1.0F), color, light);
            vertex(pose, buffer, x1, y, z1, sprite.getU(1.0F), sprite.getV(1.0F), color, light);
            vertex(pose, buffer, x1, y, z0, sprite.getU(1.0F), sprite.getV(0.0F), color, light);
        });
    }

    /**
     * Draws a visible body of liquid: the surface plus the four side faces from the floor of the liquid area up to the surface. Used where the
     * container is an open frame, so the liquid must read as a body resting on the floor rather than a floating surface.
     */
    public static void submitVolume(LiquidRenderState state, PoseStack poseStack, SubmitNodeCollector collector, SpriteGetter sprites) {
        if (!state.visible) {
            return;
        }

        TextureAtlasSprite sprite = sprites.get(WATER_STILL);
        LiquidArea liquid = state.liquid;
        float x0 = liquid.minX() * LibationGeometry.PIXEL;
        float x1 = liquid.maxX() * LibationGeometry.PIXEL;
        float z0 = liquid.minZ() * LibationGeometry.PIXEL;
        float z1 = liquid.maxZ() * LibationGeometry.PIXEL;
        float yTop = state.surfaceY;
        float yBottom = liquid.bottom() * LibationGeometry.PIXEL;
        int color = state.color;
        int light = state.lightCoords;
        float u0 = sprite.getU(0.0F);
        float u1 = sprite.getU(1.0F);
        float v0 = sprite.getV(0.0F);
        float v1 = sprite.getV(1.0F);

        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) -> {
            // Top surface, matching submit().
            vertex(pose, buffer, x0, yTop, z0, u0, v0, color, light);
            vertex(pose, buffer, x0, yTop, z1, u0, v1, color, light);
            vertex(pose, buffer, x1, yTop, z1, u1, v1, color, light);
            vertex(pose, buffer, x1, yTop, z0, u1, v0, color, light);
            // Side faces, each submitted in both windings so it is visible from outside through the frame.
            wall(pose, buffer, x0, z0, x1, z0, yBottom, yTop, u0, u1, v0, v1, color, light);
            wall(pose, buffer, x1, z0, x1, z1, yBottom, yTop, u0, u1, v0, v1, color, light);
            wall(pose, buffer, x1, z1, x0, z1, yBottom, yTop, u0, u1, v0, v1, color, light);
            wall(pose, buffer, x0, z1, x0, z0, yBottom, yTop, u0, u1, v0, v1, color, light);
        });
    }

    private static void wall(PoseStack.Pose pose, VertexConsumer buffer, float ax, float az, float bx, float bz,
                             float yBottom, float yTop, float u0, float u1, float v0, float v1, int color, int light) {
        vertex(pose, buffer, ax, yBottom, az, u0, v1, color, light);
        vertex(pose, buffer, bx, yBottom, bz, u1, v1, color, light);
        vertex(pose, buffer, bx, yTop, bz, u1, v0, color, light);
        vertex(pose, buffer, ax, yTop, az, u0, v0, color, light);
        vertex(pose, buffer, ax, yTop, az, u0, v0, color, light);
        vertex(pose, buffer, bx, yTop, bz, u1, v0, color, light);
        vertex(pose, buffer, bx, yBottom, bz, u1, v1, color, light);
        vertex(pose, buffer, ax, yBottom, az, u0, v1, color, light);
    }

    /**
     * A vertical face of the liquid, between two surfaces at the same place: from {@code yBottom} up to {@code yTop}, along the segment from
     * (ax, az) to (bx, bz). It is submitted twice, once for each winding, so it shows from both sides. The one facing the viewer is the one
     * drawn, the other is culled.
     *
     * @param wall the segment and the heights, in blocks.
     */
    public static void submitWall(LiquidRenderState state, PoseStack poseStack, SubmitNodeCollector collector, SpriteGetter sprites, Wall wall) {
        TextureAtlasSprite sprite = sprites.get(WATER_STILL);
        int color = state.color;
        int light = state.lightCoords;
        float u0 = sprite.getU(0.0F);
        float u1 = sprite.getU(1.0F);
        float v0 = sprite.getV(0.0F);
        float v1 = sprite.getV(1.0F);

        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) -> {
            // front: from the first end to the second, up the wall
            vertex(pose, buffer, wall.ax(), wall.yBottom(), wall.az(), u0, v1, color, light);
            vertex(pose, buffer, wall.bx(), wall.yBottom(), wall.bz(), u1, v1, color, light);
            vertex(pose, buffer, wall.bx(), wall.yTop(), wall.bz(), u1, v0, color, light);
            vertex(pose, buffer, wall.ax(), wall.yTop(), wall.az(), u0, v0, color, light);
            // back: the same quad in the opposite order
            vertex(pose, buffer, wall.ax(), wall.yTop(), wall.az(), u0, v0, color, light);
            vertex(pose, buffer, wall.bx(), wall.yTop(), wall.bz(), u1, v0, color, light);
            vertex(pose, buffer, wall.bx(), wall.yBottom(), wall.bz(), u1, v1, color, light);
            vertex(pose, buffer, wall.ax(), wall.yBottom(), wall.az(), u0, v1, color, light);
        });
    }

    /**
     * A vertical face of a liquid surface, see {@link #submitWall}.
     *
     * @param ax      the x of the first end, in blocks.
     * @param az      the z of the first end, in blocks.
     * @param bx      the x of the second end, in blocks.
     * @param bz      the z of the second end, in blocks.
     * @param yBottom the height of the bottom edge, in blocks.
     * @param yTop    the height of the top edge, in blocks.
     */
    public record Wall(float ax, float az, float bx, float bz, float yBottom, float yTop) {
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light) {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setLight(light);
    }
}
