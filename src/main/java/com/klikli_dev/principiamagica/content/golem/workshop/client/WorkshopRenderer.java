// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceRenderTypes;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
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
     * The colour of the glow and of the line: a warm gold. Drawn translucently, see {@link WorkplaceRenderTypes#WORKSHOP_GLOW_PIPELINE}, so it stays
     * gold on a bright sky; the deeper tone keeps it from reading as white.
     */
    public static final int GLOW_COLOR = 0xE8A922;
    /**
     * The alpha of the line of light, which is thin and so less bright than the glow.
     */
    public static final float LINE_ALPHA = 0.8F;
    /**
     * The glow is drawn for the workshop within this distance of the camera, squared, in blocks.
     */
    private static final double RANGE_SQR = 96.0 * 96.0;
    /**
     * The width of a face's shape across the face, in blocks, and its alpha.
     */
    private static final float FACE_SIZE = 0.5F;
    private static final float FACE_ALPHA = 0.9F;

    private MultiBufferSource.@Nullable BufferSource buffers;

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        Optional<BlockPos> board = level == null ? Optional.empty() : WorkshopHighlights.board(level.dimension());
        if (level == null || player == null || board.isEmpty() || !holdsSelectedStylus(player)) {
            return;
        }

        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partialTick;
        MultiBufferSource.BufferSource buffers = this.buffers();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);
        render(geometry, board.get(), WorkshopHighlights.parts(level.dimension()), camera, time);
        renderFaces(geometry, WorkshopHighlights.faces(level.dimension()), camera);
        buffers.endBatch();
    }

    /**
     * Draws the role of each face of the marked machines: a shape per role, see {@link WorkplaceGeometry#sideIcon}, in the role's colour. Faces out of
     * range are skipped.
     *
     * @param geometry the geometry to draw with
     * @param faces    the faces with their roles, see {@link WorkshopHighlights#faces}
     * @param camera   the camera, to measure the range from
     */
    public static void renderFaces(WorkplaceGeometry geometry, List<MessageWorkshopHighlights.Face> faces, Vec3 camera) {
        for (MessageWorkshopHighlights.Face face : faces) {
            if (WorkplaceGeometry.isWithin(Vec3.atCenterOf(face.machine()), camera, RANGE_SQR)) {
                geometry.sideIcon(face.machine(), face.side(), FACE_SIZE, face.role(), WorkplaceGeometry.argb(roleColour(face.role()), FACE_ALPHA));
            }
        }
    }

    /**
     * @return the colour of a role's shape: any is a cool grey, input blue, fuel orange and output green. The shape carries the role on its own, so the
     * colour is only a second cue.
     */
    public static int roleColour(MachineSide role) {
        return switch (role) {
            case ANY -> 0xC8C8C8;
            case INPUT -> 0x4DA6FF;
            case FUEL -> 0xFF9A3C;
            case OUTPUT -> 0x6BD96B;
        };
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
        geometry.glowBoxEdges(new AABB(board).inflate(0.02), glow);
        for (BlockPos part : parts) {
            Vec3 centre = Vec3.atCenterOf(part);
            if (!WorkplaceGeometry.isWithin(centre, camera, RANGE_SQR)) {
                continue;
            }

            geometry.glowBoxEdges(new AABB(part).inflate(0.02), glow);
            geometry.glowRibbon(centre, boardCentre, WorkplaceGeometry.argb(GLOW_COLOR, LINE_ALPHA));
        }
    }

    /**
     * @return true if the player holds a stylus with a workshop selected in a hand. A stylus in the pack does not count: the glow stops as soon as the
     * stylus leaves the hands, see {@link WorkshopSelection#holdsSelectedInHands}.
     */
    public static boolean holdsSelectedStylus(LocalPlayer player) {
        return WorkshopSelection.holdsSelectedInHands(player.getMainHandItem(), player.getOffhandItem());
    }

    private MultiBufferSource.BufferSource buffers() {
        if (this.buffers == null) {
            this.buffers = WorkplaceGeometry.newBufferSource();
        }
        return this.buffers;
    }
}
