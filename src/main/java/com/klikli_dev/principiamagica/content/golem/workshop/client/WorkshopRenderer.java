// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.LinkRenderer;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.SelectedGolemRenderer;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceRenderTypes;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.MarkerRow;
import com.klikli_dev.principiamagica.content.golem.workshop.PlacePicking;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Single rendering path for the active workshop selected on a stylus (whether via its board or via one of its crafting golems):
 * the board (with a bolder outline and faint face tint so it stands out as the hub), each linked part (tinted red if unloaded or missing)
 * with a ribbon to the board, machine face role icons, all workshop container links with their {@link MarkerRow} sprite icons and
 * delivery/pickup markers, standalone delivery/pickup chests, and discreet amber rings under loaded member golems.
 * <p>
 * The highlights come from {@link WorkshopHighlights}, which the server sends only to players allowed to select the golem or board;
 * the renderer checks the holding again, so a dropped or unequipped stylus stops glowing at once.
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
     * Width multiplier for the board outline so the board reads clearly as the hub of the workshop.
     */
    private static final float BOARD_WIDTH_SCALE = 1.6F;
    /**
     * Faint fill alpha on the board box so it stands apart from linked parts.
     */
    private static final float BOARD_FILL_ALPHA = 0.08F;
    /**
     * The glow is drawn for the workshop within this distance of the camera, squared, in blocks.
     */
    private static final double RANGE_SQR = 96.0 * 96.0;
    /**
     * The width of a face's shape across the face, in blocks, and its alpha.
     */
    private static final float FACE_SIZE = 0.5F;
    private static final float FACE_ALPHA = 0.9F;

    /**
     * Reused per-frame list of container positions already drawn for this frame, avoiding per-frame allocations.
     */
    private final List<BlockPos> drawnContainers = new ArrayList<>();
    private MultiBufferSource.@Nullable BufferSource buffers;

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (WorldPickMode.isActive()) {
            return;
        }
        if (level == null || player == null || !holdsSelectedStylus(player)) {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        Optional<BlockPos> board = WorkshopHighlights.board(dimension);
        if (board.isEmpty()) {
            return;
        }

        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partialTick;
        MultiBufferSource.BufferSource buffers = this.buffers();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);

        render(geometry, level, board.get(), WorkshopHighlights.parts(dimension), camera, time);
        renderFaces(geometry, level, WorkshopHighlights.faces(dimension), camera);

        Optional<BlockPos> delivery = WorkshopHighlights.delivery(dimension);
        Optional<BlockPos> pickup = WorkshopHighlights.pickup(dimension);
        this.drawnContainers.clear();
        renderLinks(geometry, level, WorkshopHighlights.links(dimension), delivery, pickup, camera, time, this.drawnContainers);
        renderPlaceMarkers(geometry, level, delivery, pickup, camera, time, this.drawnContainers);

        ItemStack stylus = WorkplaceTargeting.heldStylus(player);
        UUID selectedGolem = stylus == null ? null : stylus.get(DataComponentRegistry.STYLUS_SELECTION.get());
        renderMembers(geometry, level, WorkshopHighlights.memberSet(dimension), selectedGolem, camera, partialTick, time);

        buffers.endBatch();
    }

    /**
     * Draws all container links owned by the workshop, collapsing double chests so each container gets one outline and one {@link MarkerRow}.
     * Unloaded chunks are not queried for block state or double-chest pairing and are tinted with {@link LinkRenderer#MISSING_COLOR}.
     */
    private static void renderLinks(WorkplaceGeometry geometry, ClientLevel level, List<ContainerLink> links,
                                    Optional<BlockPos> delivery, Optional<BlockPos> pickup, Vec3 camera, double time,
                                    List<BlockPos> drawn) {
        if (links.isEmpty()) {
            return;
        }

        BlockPos delPos = delivery.orElse(null);
        BlockPos pickPos = pickup.orElse(null);
        for (ContainerLink link : links) {
            BlockPos pos = link.pos();
            boolean loaded = level.isLoaded(pos);
            if (isAlreadyDrawn(level, loaded, drawn, pos)) {
                continue;
            }
            AABB box = loaded ? PlacePicking.containerBox(level, pos) : new AABB(pos);
            if (!WorkplaceGeometry.isWithin(box.getCenter(), camera, RANGE_SQR)) {
                continue;
            }
            drawn.add(pos);
            boolean missing = !loaded || level.getBlockEntity(pos) == null;
            boolean isDelivery = delPos != null && sameContainer(level, loaded, pos, delPos);
            boolean isPickup = pickPos != null && sameContainer(level, loaded, pos, pickPos);
            LinkRenderer.render(geometry, box, link, missing, isDelivery, isPickup, 1.0F, time);
        }
    }

    /**
     * Draws floating delivery and pickup symbols on chests that are not already covered by a linked container row,
     * so every chest gets a single non-overlapping centred row.
     */
    private static void renderPlaceMarkers(WorkplaceGeometry geometry, ClientLevel level, Optional<BlockPos> delivery,
                                           Optional<BlockPos> pickup, Vec3 camera, double time, List<BlockPos> drawn) {
        if (delivery.isEmpty() && pickup.isEmpty()) {
            return;
        }

        BlockPos delPos = delivery.orElse(null);
        BlockPos pickPos = pickup.orElse(null);
        if (delPos != null && pickPos != null) {
            boolean delLoaded = level.isLoaded(delPos);
            if (sameContainer(level, delLoaded, delPos, pickPos)) {
                if (!isAlreadyDrawn(level, delLoaded, drawn, delPos)) {
                    AABB box = delLoaded ? PlacePicking.containerBox(level, delPos) : new AABB(delPos);
                    if (WorkplaceGeometry.isWithin(box.getCenter(), camera, RANGE_SQR)) {
                        boolean missing = !delLoaded || level.getBlockEntity(delPos) == null;
                        drawPlaceRow(geometry, box.getCenter(), true, true, missing, time);
                    }
                }
                return;
            }
        }

        if (delPos != null) {
            boolean loaded = level.isLoaded(delPos);
            if (!isAlreadyDrawn(level, loaded, drawn, delPos)) {
                AABB box = loaded ? PlacePicking.containerBox(level, delPos) : new AABB(delPos);
                if (WorkplaceGeometry.isWithin(box.getCenter(), camera, RANGE_SQR)) {
                    boolean missing = !loaded || level.getBlockEntity(delPos) == null;
                    drawPlaceRow(geometry, box.getCenter(), true, false, missing, time);
                }
            }
        }
        if (pickPos != null) {
            boolean loaded = level.isLoaded(pickPos);
            if (!isAlreadyDrawn(level, loaded, drawn, pickPos)) {
                AABB box = loaded ? PlacePicking.containerBox(level, pickPos) : new AABB(pickPos);
                if (WorkplaceGeometry.isWithin(box.getCenter(), camera, RANGE_SQR)) {
                    boolean missing = !loaded || level.getBlockEntity(pickPos) == null;
                    drawPlaceRow(geometry, box.getCenter(), false, true, missing, time);
                }
            }
        }
    }

    private static boolean isAlreadyDrawn(ClientLevel level, boolean loaded, List<BlockPos> drawn, BlockPos pos) {
        for (BlockPos placed : drawn) {
            if (sameContainer(level, loaded, placed, pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameContainer(ClientLevel level, boolean posLoaded, BlockPos a, BlockPos b) {
        if (a.equals(b)) {
            return true;
        }
        if (!posLoaded || !level.isLoaded(a) || !level.isLoaded(b)) {
            return false;
        }
        return PlacePicking.sameContainer(level, a, b);
    }

    private static void drawPlaceRow(WorkplaceGeometry geometry, Vec3 baseCentre, boolean delivery, boolean pickup,
                                       boolean missing, double time) {
        int count = (delivery ? 1 : 0) + (pickup ? 1 : 0);
        Vec3 centre = baseCentre.add(0.0, MarkerRow.bobY(time), 0.0);
        Vec3 right = MarkerRow.cameraRight(geometry.camera(), centre);
        List<Vec3> positions = MarkerRow.positions(centre, right, count);
        int argb = WorkplaceGeometry.argb(missing ? LinkRenderer.MISSING_COLOR : 0xFFFFFF, 1.0F);
        int idx = 0;
        if (delivery) {
            geometry.placeIcon(positions.get(idx++), LinkRenderer.MODE_ICON_SIZE, false, argb, false);
        }
        if (pickup) {
            geometry.placeIcon(positions.get(idx), LinkRenderer.MODE_ICON_SIZE, true, argb, false);
        }
    }

    /**
     * Draws a discreet amber ring under each loaded member golem of the workshop, in a single pass over rendered entities.
     * Skips {@code selectedGolem}, which already has its own white selection ring from {@code WorkplaceOverlayRenderer}.
     */
    private static void renderMembers(WorkplaceGeometry geometry, ClientLevel level, Set<UUID> memberSet,
                                      @Nullable UUID selectedGolem, Vec3 camera, float partialTick, double time) {
        if (memberSet.isEmpty()) {
            return;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof GolemEntity golem)) {
                continue;
            }
            UUID id = golem.getUUID();
            if (id.equals(selectedGolem) || !memberSet.contains(id)) {
                continue;
            }
            Vec3 feet = golem.getPosition(partialTick);
            if (WorkplaceGeometry.isWithin(feet, camera, RANGE_SQR)) {
                SelectedGolemRenderer.renderMember(geometry, feet, golem.getBbWidth(), 1.0F, time);
            }
        }
    }

    /**
     * Draws the role of each face of the marked machines: a shape per role, see {@link WorkplaceGeometry#sideIcon}, in the role's colour. Faces out of
     * range, in unloaded chunks, or whose machine block entity is gone are skipped.
     *
     * @param geometry the geometry to draw with
     * @param level    the client level
     * @param faces    the faces with their roles, see {@link WorkshopHighlights#faces}
     * @param camera   the camera, to measure the range from
     */
    public static void renderFaces(WorkplaceGeometry geometry, ClientLevel level, List<MessageWorkshopHighlights.Face> faces, Vec3 camera) {
        BlockPos lastMachine = null;
        boolean lastValid = false;
        for (MessageWorkshopHighlights.Face face : faces) {
            BlockPos machine = face.machine();
            if (!machine.equals(lastMachine)) {
                lastMachine = machine;
                lastValid = WorkplaceGeometry.isWithin(Vec3.atCenterOf(machine), camera, RANGE_SQR)
                        && level.isLoaded(machine)
                        && level.getBlockEntity(machine) != null;
            }
            if (lastValid) {
                geometry.sideIcon(machine, face.side(), FACE_SIZE, face.role(), WorkplaceGeometry.argb(roleColour(face.role()), FACE_ALPHA));
            }
        }
    }

    /**
     * @return the colour of a role's shape: any is a cool grey, input blue, and output green. The shape carries the role on its own, so the
     * colour is only a second cue.
     */
    public static int roleColour(MachineSide role) {
        return switch (role) {
            case ANY -> 0xC8C8C8;
            case INPUT -> 0x4DA6FF;
            case OUTPUT -> 0x6BD96B;
        };
    }

    /**
     * Draws the glow of the board (bolder edges and faint fill so it reads as the hub) and of each part (tinted with
     * {@link LinkRenderer#MISSING_COLOR} if unloaded or air), plus a line of light from each part to the board. Parts out of range are skipped.
     *
     * @param geometry the geometry to draw with
     * @param level    the client level, to check whether parts are loaded and present
     * @param board    the board's position
     * @param parts    the linked parts' positions
     * @param camera   the camera, to measure the range from
     * @param time     the game time with its partial tick, for the pulse
     */
    public static void render(WorkplaceGeometry geometry, ClientLevel level, BlockPos board, List<BlockPos> parts, Vec3 camera, double time) {
        Vec3 boardCentre = Vec3.atCenterOf(board);
        float pulse = WorkplaceGeometry.pulse(time, 0.2, 0.5F);
        boolean boardMissing = !level.isLoaded(board) || level.getBlockState(board).isAir();
        int boardColor = boardMissing ? LinkRenderer.MISSING_COLOR : GLOW_COLOR;
        int boardGlow = WorkplaceGeometry.argb(boardColor, pulse);
        AABB boardBox = new AABB(board).inflate(0.03);
        geometry.boxFaces(boardBox, WorkplaceGeometry.argb(boardColor, BOARD_FILL_ALPHA * pulse));
        geometry.glowBoxEdges(boardBox, boardGlow, BOARD_WIDTH_SCALE);

        int partGlow = WorkplaceGeometry.argb(GLOW_COLOR, pulse);
        int partLine = WorkplaceGeometry.argb(GLOW_COLOR, LINE_ALPHA);
        int missingGlow = WorkplaceGeometry.argb(LinkRenderer.MISSING_COLOR, pulse);
        int missingLine = WorkplaceGeometry.argb(LinkRenderer.MISSING_COLOR, LINE_ALPHA);

        for (BlockPos part : parts) {
            Vec3 centre = Vec3.atCenterOf(part);
            if (!WorkplaceGeometry.isWithin(centre, camera, RANGE_SQR)) {
                continue;
            }
            boolean missing = !level.isLoaded(part) || level.getBlockState(part).isAir();
            geometry.glowBoxEdges(new AABB(part).inflate(0.02), missing ? missingGlow : partGlow);
            geometry.glowRibbon(centre, boardCentre, missing ? missingLine : partLine);
        }
    }

    /**
     * @return true if the player holds a stylus with a workshop or golem selected in a hand. A stylus in the pack does not count: the glow stops as
     * soon as the stylus leaves the hands, see {@link WorkshopSelection#holdsSelectedInHands}.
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
