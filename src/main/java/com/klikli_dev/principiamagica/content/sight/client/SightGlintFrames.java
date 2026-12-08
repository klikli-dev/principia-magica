// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.sight.SightEffect;
import com.klikli_dev.principiamagica.content.sight.SightGlintFrame;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/**
 * Draws the frame of each Sight glint, see {@link SightGlintFrame}: the twelve edges of the suspicious block as camera-facing ribbons, in one
 * buffer per frame, through the cover, see {@link SightRenderTypes}.
 * <p>
 * The frame is faint at rest and breathes. A bright pulse runs round its edges once in three seconds, and the pulse phase differs per block, see
 * {@link SightGlintFrame#loopPhase}. The fade of the glint and the distance fade set the alpha of the vertices, and the shader does the rest.
 * <p>
 * Client only, and not covered by GameTests. The geometry is tested, see {@code SightGlintGameTests}.
 */
public final class SightGlintFrames {

    private static final int BUFFER_SIZE = 65536;

    /**
     * The width of an edge of the frame, in blocks.
     */
    private static final double LINE_WIDTH = 0.035D;

    /**
     * How far the frame sits outside the block, so it does not touch the block faces.
     */
    private static final double FRAME_INFLATE = 0.02D;

    /**
     * The frame is fully bright up to this distance from the camera, and fades out to nothing at {@link #GONE_DISTANCE}. The frame shows through
     * the cover, so the distance fade is what keeps far glints from crowding the view.
     */
    private static final double FULL_DISTANCE = 12.0D;
    private static final double GONE_DISTANCE = 28.0D;

    private static final float RED = ((SightEffect.COLOR >> 16) & 0xFF) / 255.0F;
    private static final float GREEN = ((SightEffect.COLOR >> 8) & 0xFF) / 255.0F;
    private static final float BLUE = (SightEffect.COLOR & 0xFF) / 255.0F;

    /**
     * Below this length the side vector of a ribbon is degenerate, see {@link #ribbon}.
     */
    private static final double DEGENERATE_LENGTH = 1.0E-9D;

    private MultiBufferSource.@Nullable BufferSource buffers;

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        int count = SightGlints.frameCount();
        Minecraft minecraft = Minecraft.getInstance();
        if (count == 0 || minecraft.level == null) {
            return;
        }

        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        PoseStack.Pose pose = event.getPoseStack().last();
        VertexConsumer consumer = this.buffers().getBuffer(SightRenderTypes.FRAME);
        for (int i = 0; i < count; i++) {
            SightGlints.Glint glint = SightGlints.frame(i);
            float alpha = glint.fade * distanceFade(glint.target, camera);
            if (alpha > 0.0F) {
                this.frame(consumer, pose, glint, camera, alpha);
            }
        }
        this.buffers().endBatch();
    }

    private MultiBufferSource.BufferSource buffers() {
        if (this.buffers == null) {
            this.buffers = MultiBufferSource.immediate(new ByteBufferBuilder(BUFFER_SIZE));
        }
        return this.buffers;
    }

    /**
     * Draws the twelve edges of the frame of one glint. Each edge carries the edge phase at its ends, see {@link SightGlintFrame#edgePhase}, in the
     * uv of its vertices.
     */
    private void frame(VertexConsumer consumer, PoseStack.Pose pose, SightGlints.Glint glint, Vec3 camera, float alpha) {
        BlockPos pos = glint.target;
        double minX = pos.getX() - FRAME_INFLATE - camera.x;
        double minY = pos.getY() - FRAME_INFLATE - camera.y;
        double minZ = pos.getZ() - FRAME_INFLATE - camera.z;
        double maxX = pos.getX() + 1.0D + FRAME_INFLATE - camera.x;
        double maxY = pos.getY() + 1.0D + FRAME_INFLATE - camera.y;
        double maxZ = pos.getZ() + 1.0D + FRAME_INFLATE - camera.z;
        int argb = ARGB.colorFromFloat(alpha, RED, GREEN, BLUE);

        for (int edge = 0; edge < SightGlintFrame.EDGE_COUNT; edge++) {
            int start = SightGlintFrame.startCorner(edge);
            int end = SightGlintFrame.endCorner(edge);
            ribbon(consumer, pose,
                    corner(minX, maxX, start & 1), corner(minY, maxY, (start >> 1) & 1), corner(minZ, maxZ, (start >> 2) & 1),
                    corner(minX, maxX, end & 1), corner(minY, maxY, (end >> 1) & 1), corner(minZ, maxZ, (end >> 2) & 1),
                    SightGlintFrame.edgePhase(glint.loopPhase, edge, 0.0F),
                    SightGlintFrame.edgePhase(glint.loopPhase, edge, 1.0F),
                    argb);
        }
    }

    /**
     * A camera-facing ribbon from a to b, in camera-relative coordinates, so the camera is the origin. The side vector is perpendicular to the edge
     * and to the view ray through the middle of it, so the ribbon always faces the camera. Only if the edge points straight at the camera is the side
     * degenerate, and then a fixed reference direction gives one.
     */
    private static void ribbon(VertexConsumer consumer, PoseStack.Pose pose,
                               double ax, double ay, double az, double bx, double by, double bz,
                               float uStart, float uEnd, int argb) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double mx = (ax + bx) * 0.5D;
        double my = (ay + by) * 0.5D;
        double mz = (az + bz) * 0.5D;

        double sx = my * dz - mz * dy;
        double sy = mz * dx - mx * dz;
        double sz = mx * dy - my * dx;
        double length = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (length < DEGENERATE_LENGTH) {
            // The edge points at the camera. The side is the cross of the edge with a fixed reference, which is not along the edge.
            double rx = 0.0D;
            double ry = 1.0D;
            if (Math.abs(dy) > Math.abs(dx) + Math.abs(dz)) {
                rx = 1.0D;
                ry = 0.0D;
            }
            sx = dy * 0.0D - dz * ry;
            sy = dz * rx - dx * 0.0D;
            sz = dx * ry - dy * rx;
            length = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (length < DEGENERATE_LENGTH) {
                return;
            }
        }

        double scale = LINE_WIDTH * 0.5D / length;
        sx *= scale;
        sy *= scale;
        sz *= scale;
        vertex(consumer, pose, ax - sx, ay - sy, az - sz, uStart, 0.0F, argb);
        vertex(consumer, pose, ax + sx, ay + sy, az + sz, uStart, 1.0F, argb);
        vertex(consumer, pose, bx + sx, by + sy, bz + sz, uEnd, 1.0F, argb);
        vertex(consumer, pose, bx - sx, by - sy, bz - sz, uEnd, 0.0F, argb);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, double x, double y, double z, float u, float v, int argb) {
        consumer.addVertex(pose, (float) x, (float) y, (float) z)
                .setUv(u, v)
                .setColor(argb);
    }

    private static double corner(double min, double max, int bit) {
        return bit == 0 ? min : max;
    }

    /**
     * @return 1 within {@link #FULL_DISTANCE} of the camera, fading to 0 at {@link #GONE_DISTANCE}.
     */
    private static float distanceFade(BlockPos pos, Vec3 camera) {
        double dx = pos.getX() + 0.5D - camera.x;
        double dy = pos.getY() + 0.5D - camera.y;
        double dz = pos.getZ() + 0.5D - camera.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return 1.0F - Mth.clamp((float) ((distance - FULL_DISTANCE) / (GONE_DISTANCE - FULL_DISTANCE)), 0.0F, 1.0F);
    }
}
