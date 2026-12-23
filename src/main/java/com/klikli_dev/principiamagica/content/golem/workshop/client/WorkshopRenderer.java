// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Draws the workshop a stylus has selected: each linked part glows, and a thin line of light runs from each part to the board, which glows too. It
 * uses the workplace overlay's geometry, so it looks like the golems' zones. The highlights come from {@link WorkshopHighlights}, which the server sends
 * only to holders of a stylus with the workshop selected; the renderer checks the holding again, so a dropped stylus stops glowing at once.
 */
public class WorkshopRenderer {

    /**
     * The colour of the glow and of the line: a warm gold.
     */
    public static final int GLOW_COLOR = 0xFFD76A;
    /**
     * The alpha of the line of light, which is thin and so less bright than the glow.
     */
    public static final float LINE_ALPHA = 0.8F;
    /**
     * The glow is drawn for the workshop within this distance of the camera, squared, in blocks.
     */
    private static final double RANGE_SQR = 96.0 * 96.0;

    private MultiBufferSource.@Nullable BufferSource buffers;

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        Optional<BlockPos> board = WorkshopHighlights.board();
        if (level == null || player == null || board.isEmpty() || !holdsSelectedStylus(player)) {
            return;
        }

        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partialTick;
        MultiBufferSource.BufferSource buffers = this.buffers();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);
        render(geometry, board.get(), WorkshopHighlights.parts(), camera, time);
        buffers.endBatch();
    }

    /**
     * Draws the glow of the board and of each part, and a line of light from each part to the board. Parts out of range are skipped.
     *
     * @param geometry the geometry to draw with
     * @param board    the board's position
     * @param parts    the linked parts' positions
     * @param camera   the camera, to measure the range from
     * @param time     the game time with its partial tick, for the pulse
     */
    public static void render(WorkplaceGeometry geometry, BlockPos board, List<BlockPos> parts, Vec3 camera, double time) {
        Vec3 boardCentre = Vec3.atCenterOf(board);
        int glow = WorkplaceGeometry.argb(GLOW_COLOR, WorkplaceGeometry.pulse(time, 0.2, 0.5F));
        geometry.boxEdges(new AABB(board).inflate(0.02), glow);
        for (BlockPos part : parts) {
            Vec3 centre = Vec3.atCenterOf(part);
            if (!WorkplaceGeometry.isWithin(centre, camera, RANGE_SQR)) {
                continue;
            }

            geometry.boxEdges(new AABB(part).inflate(0.02), glow);
            geometry.ribbon(centre, boardCentre, WorkplaceGeometry.argb(GLOW_COLOR, LINE_ALPHA));
        }
    }

    /**
     * @return true if the player carries a stylus with a workshop selected, in any slot of the inventory
     */
    public static boolean holdsSelectedStylus(LocalPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof StylusItem && stack.get(DataComponentRegistry.STYLUS_WORKSHOP.get()) != null) {
                return true;
            }
        }
        return false;
    }

    private MultiBufferSource.BufferSource buffers() {
        if (this.buffers == null) {
            this.buffers = WorkplaceGeometry.newBufferSource();
        }
        return this.buffers;
    }
}
