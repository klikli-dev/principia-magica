// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.sight.SightEffect;
import com.klikli_dev.principiamagica.content.sight.SightSparkleShell;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Draws the sparkle shell of each Sight glint, see {@link SightSparkleShell}: a camera-facing sprite for each slot, in one buffer per frame, through
 * the cover, see {@link SightRenderTypes}.
 * <p>
 * A slot twinkles in a triangle over its life, and swells in a sine. The fade of the glint and the distance fade set the alpha of its sprite, so a
 * glint fades in and out, and the far ones thin out. The sparkles are tinted with the Sight blue, lightened toward white so their cores read as light.
 * <p>
 * Client only, and not covered by GameTests. The placement and the lifecycle are tested, see {@code SightGlintGameTests}.
 */
public final class SightSparkleRenderer {

    private static final int BUFFER_SIZE = 65536;

    /**
     * The half width of a sparkle, in blocks, at its respawn and at its end, and at the middle of its life, when it is largest.
     */
    private static final float BASE_HALF_SIZE = 0.035F;
    private static final float PEAK_HALF_SIZE = 0.06F;

    /**
     * The alpha of a sparkle at the middle of its life. Sparkles are faint, so they read through the cover without shouting.
     */
    private static final float PEAK_ALPHA = 0.8F;

    /**
     * The sparkles are fully bright up to this distance from the camera, and fade out to nothing at {@link #GONE_DISTANCE}. They show through the
     * cover, so the distance fade is what keeps far glints from crowding the view.
     */
    private static final double FULL_DISTANCE = 12.0D;
    private static final double GONE_DISTANCE = 28.0D;

    /**
     * How far the tint moves from the Sight blue toward white, 0 for the blue alone and 1 for white.
     */
    private static final float LIGHTEN = 0.45F;

    private static final float RED = lighten((SightEffect.COLOR >> 16) & 0xFF);
    private static final float GREEN = lighten((SightEffect.COLOR >> 8) & 0xFF);
    private static final float BLUE = lighten(SightEffect.COLOR & 0xFF);

    private MultiBufferSource.@Nullable BufferSource buffers;

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        int count = SightGlints.frameCount();
        Minecraft minecraft = Minecraft.getInstance();
        if (count == 0 || minecraft.level == null) {
            return;
        }

        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 position = camera.position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vector3fc left = camera.leftVector();
        Vector3fc up = camera.upVector();
        PoseStack.Pose pose = event.getPoseStack().last();
        VertexConsumer first = this.buffers().getBuffer(SightRenderTypes.SPARKLE_0);
        VertexConsumer second = this.buffers().getBuffer(SightRenderTypes.SPARKLE_1);
        for (int i = 0; i < count; i++) {
            SightGlints.Glint glint = SightGlints.frame(i);
            float alpha = glint.fade * distanceFade(glint.target, position);
            if (alpha > 0.0F) {
                this.shell(first, second, pose, glint, position, left, up, alpha, partialTick);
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
     * Draws the sparkles of one glint. The even slots use the first sprite and the odd slots the second, so the shell mixes both.
     */
    private void shell(VertexConsumer first, VertexConsumer second, PoseStack.Pose pose, SightGlints.Glint glint,
                       Vec3 camera, Vector3fc left, Vector3fc up, float alpha, float partialTick) {
        BlockPos pos = glint.target;
        SightSparkleShell shell = glint.shell;
        for (int slot = 0; slot < SightSparkleShell.SLOT_COUNT; slot++) {
            float progress = shell.progress(slot, partialTick);
            float sparkleAlpha = PEAK_ALPHA * SightSparkleShell.envelope(progress) * alpha;
            if (sparkleAlpha <= 0.0F) {
                continue;
            }

            float halfSize = Mth.lerp(SightSparkleShell.swell(progress), BASE_HALF_SIZE, PEAK_HALF_SIZE);
            double x = pos.getX() + shell.position(slot, 0) - camera.x;
            double y = pos.getY() + shell.position(slot, 1) + SightSparkleShell.rise(progress) - camera.y;
            double z = pos.getZ() + shell.position(slot, 2) - camera.z;
            int argb = ARGB.colorFromFloat(sparkleAlpha, RED, GREEN, BLUE);
            quad(slot % 2 == 0 ? first : second, pose, x, y, z, left, up, halfSize, argb);
        }
    }

    /**
     * A camera-facing quad of the sprite, centred on the point, in camera-relative coordinates, so the camera is the origin. The left and up
     * vectors of the camera turn it to face the camera.
     */
    private static void quad(VertexConsumer consumer, PoseStack.Pose pose, double x, double y, double z,
                             Vector3fc left, Vector3fc up, float halfSize, int argb) {
        double lx = left.x() * halfSize;
        double ly = left.y() * halfSize;
        double lz = left.z() * halfSize;
        double ux = up.x() * halfSize;
        double uy = up.y() * halfSize;
        double uz = up.z() * halfSize;
        vertex(consumer, pose, x + lx + ux, y + ly + uy, z + lz + uz, 0.0F, 0.0F, argb);
        vertex(consumer, pose, x + lx - ux, y + ly - uy, z + lz - uz, 0.0F, 1.0F, argb);
        vertex(consumer, pose, x - lx - ux, y - ly - uy, z - lz - uz, 1.0F, 1.0F, argb);
        vertex(consumer, pose, x - lx + ux, y - ly + uy, z - lz + uz, 1.0F, 0.0F, argb);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, double x, double y, double z, float u, float v, int argb) {
        consumer.addVertex(pose, (float) x, (float) y, (float) z)
                .setUv(u, v)
                .setColor(argb);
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

    /**
     * @return the channel of the Sight blue, 0 to 255, moved toward white by {@link #LIGHTEN}, as a float in [0, 1].
     */
    private static float lighten(int channel) {
        float value = channel / 255.0F;
        return value + (1.0F - value) * LIGHTEN;
    }
}
