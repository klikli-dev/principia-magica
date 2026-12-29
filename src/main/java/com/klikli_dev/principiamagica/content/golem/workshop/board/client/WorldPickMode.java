// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.golem.workplace.GlyphTargeting;
import com.klikli_dev.principiamagica.content.golem.workshop.MarkerRow;
import com.klikli_dev.principiamagica.content.golem.workshop.PlacePicking;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopRenderer;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageOpenOrderBoard;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPlace;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Client-side world picking mode for choosing an order board's delivery or pickup chest directly in the world.
 * Takes its own snapshot copy of the board's linked containers when started (since closing the board ends the menu),
 * glows every loaded linked container in gold through blocks, aims up to {@link GlyphTargeting#MAX_RANGE} through blocks,
 * claims right-click and Escape, and never survives logout, dimension change, death, another screen or walking more than 64 blocks from the board.
 */
public final class WorldPickMode {

    private static final int AIMED_COLOR = 0xFFE38A;
    private static final float NORMAL_GLOW_MIN = 0.4F;
    private static final float CURRENT_GLOW_MIN = 0.8F;
    private static final float AIMED_GLOW_MIN = 0.8F;
    private static final float NORMAL_FILL_ALPHA = 0.15F;
    private static final float CURRENT_FILL_ALPHA = 0.25F;
    private static final float AIMED_FILL_ALPHA = 0.35F;
    /** The ribbons of the pick-mode glow are this many times as wide as the ordinary glow ribbons. */
    private static final float GLOW_WIDTH_SCALE = 2.0F;
    /** The fill box sits this much outside the edge box, so its faces never share a plane with the chest. */
    private static final double FILL_EXTRA_INFLATE = 0.01;
    private static final double NORMAL_INFLATE = 0.02;
    private static final double CURRENT_INFLATE = 0.035;
    private static final double AIMED_INFLATE = 0.06;

    /**
     * One resolved candidate container with its world box (covering both halves of a double chest) and display name.
     */
    public record Target(BlockPos pos, AABB box, Component name, int distance) {
    }

    private static final class Session {
        final BoardAccess access;
        final GlobalPos board;
        final WorkshopBoardActions.PlaceKind kind;
        final Optional<BlockPos> current;
        final List<WorkshopSnapshot.LinkRow> linked;
        List<Target> targets = List.of();
        @Nullable Target aimed;

        Session(BoardAccess access, GlobalPos board, WorkshopBoardActions.PlaceKind kind,
                Optional<BlockPos> current, List<WorkshopSnapshot.LinkRow> linked) {
            this.access = access;
            this.board = board;
            this.kind = kind;
            this.current = current;
            this.linked = List.copyOf(linked);
        }
    }

    private static @Nullable Session active;
    private static MultiBufferSource.@Nullable BufferSource buffers;

    private WorldPickMode() {
    }

    /**
     * Closes the order board screen and begins picking a delivery or pickup chest in the world.
     */
    public static void start(OrderBoardScreen screen, WorkshopSnapshot snapshot, boolean pickup) {
        BoardAccess access = screen.getMenu().access();
        GlobalPos board = screen.board();
        Optional<BlockPos> current = pickup ? snapshot.settings().pickup() : snapshot.settings().delivery();
        WorkshopBoardActions.PlaceKind kind = pickup ? WorkshopBoardActions.PlaceKind.PICKUP : WorkshopBoardActions.PlaceKind.DELIVERY;
        active = new Session(access, board, kind, current, snapshot.info().linked());
        // Build the targets at once, so the first rendered frame already glows; the client tick only refreshes from here on.
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.level != null) {
            active.targets = buildTargets(minecraft.level, active, board.pos());
            active.aimed = findAimed(minecraft, minecraft.player, active.targets);
        }
        screen.onClose();
    }

    /**
     * @return whether world pick mode is active right now
     */
    public static boolean isActive() {
        return active != null;
    }

    /**
     * @return whether the active session is picking the pickup chest rather than the delivery chest
     */
    public static boolean isPickup() {
        return active != null && active.kind == WorkshopBoardActions.PlaceKind.PICKUP;
    }

    /**
     * @return the currently aimed linked container, or null if none is under the crosshair
     */
    public static @Nullable Target aimed() {
        return active == null ? null : active.aimed;
    }

    /**
     * Ends the pick mode immediately without sending anything or reopening the board.
     */
    public static void cancel() {
        active = null;
    }

    private static void cancelAndReopen() {
        Session session = active;
        active = null;
        if (session == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.level != null && canReopen(minecraft.player, minecraft.level, session)) {
            ClientOrderBoard.requestTab(OrderBoardUi.SETTINGS);
            Networking.sendToServer(new MessageOpenOrderBoard(session.access));
        }
    }

    private static void finishWith(Minecraft minecraft, Session session, Optional<BlockPos> chosen, Component summary) {
        active = null;
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return;
        }

        boolean reopen = canReopen(player, level, session);
        ClientOrderBoard.expectPickResult(session.board, session.kind, chosen, reopen, summary);
        Networking.sendToServer(new MessageWorkshopPlace(session.access, session.kind, chosen));

        if (reopen) {
            ClientOrderBoard.requestTab(OrderBoardUi.SETTINGS);
            Networking.sendToServer(new MessageOpenOrderBoard(session.access));
        }
    }

    private static boolean canReopen(LocalPlayer player, ClientLevel level, Session session) {
        if (!level.dimension().equals(session.board.dimension())) {
            return false;
        }
        if (session.access.source() == BoardAccess.Source.AT_BOARD) {
            BlockPos boardPos = session.board.pos();
            return level.hasChunkAt(boardPos)
                    && level.getBlockEntity(boardPos) instanceof OrderBoardBlockEntity
                    && player.distanceToSqr(Vec3.atCenterOf(boardPos)) <= WorkshopBoardActions.MAX_DISTANCE_SQR;
        }
        Optional<BoardBinding> binding = session.access.binding();
        if (binding.isEmpty()) {
            return false;
        }
        for (ItemStack stack : player.getInventory()) {
            if (stack.is(ItemRegistry.PORTABLE_ORDER_BOARD.get())
                    && binding.get().equals(stack.get(DataComponentRegistry.ORDER_BOARD_BINDING.get()))) {
                return true;
            }
        }
        return false;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player != null && level != null) {
            ClientOrderBoard.tickPickState(level, player);
        }

        Session session = active;
        if (session == null) {
            return;
        }

        if (player == null || level == null || !level.dimension().equals(session.board.dimension())
                || player.isDeadOrDying() || minecraft.screen != null) {
            cancel();
            return;
        }

        if (session.access.source() == BoardAccess.Source.AT_BOARD
                && player.distanceToSqr(Vec3.atCenterOf(session.board.pos())) > WorkshopBoardActions.PICK_BOARD_DISTANCE_SQR) {
            cancel();
            return;
        }

        session.targets = buildTargets(level, session, session.board.pos());
        session.aimed = findAimed(minecraft, player, session.targets);
    }

    /**
     * Claims right-click (and sneak+right-click) while picking: opens no block, uses no item, swings no hand.
     * Left-click and movement remain untouched.
     */
    public static void onInteractionKeyMapping(InputEvent.InteractionKeyMappingTriggered event) {
        Session session = active;
        if (session == null || !event.isUseItem()) {
            return;
        }

        event.setCanceled(true);
        event.setSwingHand(false);

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            cancel();
            return;
        }

        boolean pickup = session.kind == WorkshopBoardActions.PlaceKind.PICKUP;
        if (player.isShiftKeyDown()) {
            Component summary = Component.translatable(pickup
                    ? "message.principiamagica.workshop.pick.set_pickup_same"
                    : "message.principiamagica.workshop.pick.set_delivery_auto");
            finishWith(minecraft, session, Optional.empty(), summary);
            return;
        }

        Target aimed = session.aimed;
        if (aimed == null) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.pick.only_linked"));
            return;
        }

        Component summary = Component.translatable(pickup
                        ? "message.principiamagica.workshop.pick.set_pickup"
                        : "message.principiamagica.workshop.pick.set_delivery",
                aimed.name(), aimed.distance());
        finishWith(minecraft, session, Optional.of(aimed.pos()), summary);
    }

    /**
     * Intercepts Escape (which opens {@link PauseScreen}) to cancel pick mode and reopen the board instead of pausing.
     * Any other screen cancels pick mode without reopening the board.
     */
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (active == null) {
            return;
        }
        Screen next = event.getNewScreen();
        if (next == null) {
            return;
        }
        if (next instanceof PauseScreen) {
            event.setCanceled(true);
            cancelAndReopen();
        } else {
            cancel();
        }
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        cancel();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Session session = active;
        if (session == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || !level.dimension().equals(session.board.dimension())) {
            return;
        }

        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partialTick;
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource bufferSource = buffers();
        WorkplaceGeometry geometry = new WorkplaceGeometry(bufferSource, event.getPoseStack().last(), camera);

        for (Target target : session.targets) {
            boolean isAimed = session.aimed != null && session.aimed.pos().equals(target.pos());
            boolean isCurrent = session.current.isPresent() && PlacePicking.sameContainer(level, session.current.get(), target.pos());
            // Wide gold ribbons plus a translucent gold fill of the faces, through blocks; the fill pulses with the lines.
            double inflate;
            float pulse;
            float fillAlpha;
            int color;
            if (isAimed) {
                inflate = AIMED_INFLATE;
                pulse = WorkplaceGeometry.pulse(time, 0.25, AIMED_GLOW_MIN);
                fillAlpha = AIMED_FILL_ALPHA;
                color = AIMED_COLOR;
            } else if (isCurrent) {
                inflate = CURRENT_INFLATE;
                pulse = WorkplaceGeometry.pulse(time, 0.25, CURRENT_GLOW_MIN);
                fillAlpha = CURRENT_FILL_ALPHA;
                color = WorkshopRenderer.GLOW_COLOR;
            } else {
                inflate = NORMAL_INFLATE;
                pulse = WorkplaceGeometry.pulse(time, 0.2, NORMAL_GLOW_MIN);
                fillAlpha = NORMAL_FILL_ALPHA;
                color = WorkshopRenderer.GLOW_COLOR;
            }
            geometry.boxFacesXray(target.box().inflate(inflate + FILL_EXTRA_INFLATE), WorkplaceGeometry.argb(color, fillAlpha * pulse));
            geometry.glowBoxEdgesXray(target.box().inflate(inflate), WorkplaceGeometry.argb(color, pulse), GLOW_WIDTH_SCALE);

            if (isCurrent) {
                Vec3 iconCentre = target.box().getCenter().add(0.0, MarkerRow.bobY(time), 0.0);
                geometry.placeIcon(iconCentre, MarkerRow.ICON_SIZE, session.kind == WorkshopBoardActions.PlaceKind.PICKUP,
                        WorkplaceGeometry.argb(0xFFFFFF, 1.0F), true);
            }
        }
        bufferSource.endBatch();
    }

    private static @Nullable Target findAimed(Minecraft minecraft, LocalPlayer player, List<Target> targets) {
        if (targets.isEmpty()) {
            return null;
        }
        List<PlacePicking.Candidate> candidates = new ArrayList<>(targets.size());
        for (Target target : targets) {
            candidates.add(new PlacePicking.Candidate(target.pos(), target.box()));
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 from = player.getEyePosition(partialTick);
        Vec3 to = from.add(player.getViewVector(partialTick).scale(GlyphTargeting.MAX_RANGE));
        Optional<PlacePicking.Hit> hit = PlacePicking.pick(from, to, candidates);
        if (hit.isEmpty()) {
            return null;
        }
        BlockPos pos = hit.get().candidate().pos();
        return targets.stream().filter(t -> t.pos().equals(pos)).findFirst().orElse(null);
    }

    private static List<Target> buildTargets(ClientLevel level, Session session, BlockPos boardPos) {
        List<Target> result = new ArrayList<>();
        for (WorkshopSnapshot.LinkRow row : session.linked) {
            if (!level.isLoaded(row.pos()) || level.getBlockState(row.pos()).isAir()) {
                continue;
            }
            if (result.stream().anyMatch(existing -> PlacePicking.sameContainer(level, existing.pos(), row.pos()))) {
                continue;
            }
            AABB box = PlacePicking.containerBox(level, row.pos());
            int distance = (int) Math.round(Math.sqrt(row.pos().distSqr(boardPos)));
            result.add(new Target(row.pos(), box, row.icon().getHoverName(), distance));
        }
        return result;
    }

    private static MultiBufferSource.BufferSource buffers() {
        if (buffers == null) {
            buffers = WorkplaceGeometry.newBufferSource();
        }
        return buffers;
    }
}
