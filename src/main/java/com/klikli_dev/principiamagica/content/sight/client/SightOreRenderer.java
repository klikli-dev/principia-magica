// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.content.sight.OreSense;
import com.klikli_dev.principiamagica.content.sight.SightEffect;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

/**
 * Draws the sensed ores of the Silt perk, see {@link SightOres}: a translucent box over each ore, through the cover, see
 * {@link SightRenderTypes}. The boxes are tinted with the Sight blue, lightened toward white like the sparkles.
 * <p>
 * Client only, and not covered by GameTests. The scan that feeds it is tested, see {@link OreSense}.
 */
public final class SightOreRenderer {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int BUFFER_SIZE = 65536;

    /**
     * The alpha of a box face. Two faces stack along any view ray, front and back, so the boxes read as a glow.
     */
    private static final float ALPHA = 0.25F;

    /**
     * How far the box grows past the block on each side, so its faces do not z-fight a visible ore.
     */
    private static final double EXPAND = 0.002D;

    /**
     * How far the tint moves from the Sight blue toward white, as for the sparkles.
     */
    private static final float LIGHTEN = 0.45F;

    private static final int COLOR = ARGB.colorFromFloat(ALPHA,
            lighten((SightEffect.COLOR >> 16) & 0xFF),
            lighten((SightEffect.COLOR >> 8) & 0xFF),
            lighten(SightEffect.COLOR & 0xFF));

    private MultiBufferSource.@Nullable BufferSource buffers;

    /**
     * Set after an unexpected error while drawing, so the highlight stops for the rest of the session instead of crashing the game.
     */
    private boolean disabled;

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (this.disabled) {
            return;
        }

        try {
            this.render(event);
        } catch (RuntimeException e) {
            this.disabled = true;
            LOGGER.error("Disabled the ore sense highlight for this session after an unexpected error while drawing it.", e);
        }
    }

    private void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        List<BlockPos> ores = SightOres.positions();
        Minecraft minecraft = Minecraft.getInstance();
        if (ores.isEmpty() || !ClientSight.isActive() || minecraft.level == null) {
            return;
        }

        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 position = camera.position();
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = this.buffers();
        VertexConsumer consumer = buffers.getBuffer(SightRenderTypes.ORE_HIGHLIGHT);
        for (BlockPos ore : ores) {
            this.box(consumer, pose, ore, position);
        }
        buffers.endBatch();
    }

    /**
     * Buffer source with a fixed buffer for the highlight render type, so drawing does not flush the shared buffer, as for the
     * sparkles.
     */
    private MultiBufferSource.BufferSource buffers() {
        if (this.buffers == null) {
            SequencedMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
            fixed.put(SightRenderTypes.ORE_HIGHLIGHT, new ByteBufferBuilder(BUFFER_SIZE));
            this.buffers = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(BUFFER_SIZE));
        }
        return this.buffers;
    }

    /**
     * Draws the six faces of the box over the ore, in camera-relative coordinates.
     */
    private void box(VertexConsumer consumer, PoseStack.Pose pose, BlockPos pos, Vec3 camera) {
        double x0 = pos.getX() - camera.x - EXPAND;
        double y0 = pos.getY() - camera.y - EXPAND;
        double z0 = pos.getZ() - camera.z - EXPAND;
        double x1 = pos.getX() + 1.0D - camera.x + EXPAND;
        double y1 = pos.getY() + 1.0D - camera.y + EXPAND;
        double z1 = pos.getZ() + 1.0D - camera.z + EXPAND;

        quad(consumer, pose, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        quad(consumer, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(consumer, pose, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(consumer, pose, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1);
        quad(consumer, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(consumer, pose, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
    }

    private static void quad(VertexConsumer consumer, PoseStack.Pose pose,
                             double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4) {
        vertex(consumer, pose, x1, y1, z1);
        vertex(consumer, pose, x2, y2, z2);
        vertex(consumer, pose, x3, y3, z3);
        vertex(consumer, pose, x4, y4, z4);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, double x, double y, double z) {
        consumer.addVertex(pose, (float) x, (float) y, (float) z).setColor(COLOR);
    }

    /**
     * @return the channel of the Sight blue, 0 to 255, moved toward white by {@link #LIGHTEN}, as a float in [0, 1].
     */
    private static float lighten(int channel) {
        float value = channel / 255.0F;
        return value + (1.0F - value) * LIGHTEN;
    }
}
