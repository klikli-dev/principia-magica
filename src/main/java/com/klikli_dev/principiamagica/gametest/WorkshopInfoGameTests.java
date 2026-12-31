// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderStateText;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopInfoCache;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopInfoTiming;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfoBuilder;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfGeometry;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopInfoRequest;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * The snapshot the crosshair HUD and Jade share: every variant survives the wire, a bad variant is rejected, and a hit on a tablet
 * shelf finds the slot it falls in for every facing.
 */
public final class WorkshopInfoGameTests {

    private WorkshopInfoGameTests() {
    }

    public static void codecRoundTripsEveryVariant(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<WorkshopInfo> infos = List.of(
                new WorkshopInfo.Unlinked(),
                new WorkshopInfo.OrderBoard(Optional.of(new WorkshopInfo.FirstOrder(new ItemStack(Items.CHEST, 1), 2, 5,
                        OrderAccounting.State.CRAFTING, true, 3, Optional.of(new WorkshopInfo.Progress(1, 4)))), 2, 3,
                        new MachineCounts(2, 1)),
                new WorkshopInfo.OrderBoard(Optional.empty(), 0, 0, new MachineCounts(0, 0)),
                new WorkshopInfo.Orrery(1, 4, 5, 5, false, 2, 1, 1),
                new WorkshopInfo.WaterClock(false, Optional.empty(), 0.0F),
                new WorkshopInfo.WaterClock(true, Optional.empty(), 0.0F),
                new WorkshopInfo.WaterClock(true, Optional.of(new ItemStack(Items.CHEST, 1)), 0.4F),
                new WorkshopInfo.WorkMat(Optional.of(new WorkshopInfo.MatHolder("Kli", Optional.of(new ItemStack(Items.OAK_PLANKS, 1))))),
                new WorkshopInfo.WorkMat(Optional.empty()),
                new WorkshopInfo.TabletShelf(3, 9, 4, new ItemStack(Items.CHEST, 1)),
                new WorkshopInfo.TabletShelf(0, 9, -1, ItemStack.EMPTY),
                new WorkshopInfo.Archive(true, true, 3, 2, 12, 54, 2, ArchiveStructure.Reason.NONE),
                new WorkshopInfo.Archive(false, false, 0, 0, 0, 0, 0, ArchiveStructure.Reason.NEEDS_RECTANGLE),
                new WorkshopInfo.Seal(true, SealKind.ATTRIBUTES, 2, false, true),
                new WorkshopInfo.Machine(Optional.of(new WorkshopInfo.MachineBatchInfo(new ItemStack(Items.IRON_INGOT, 1), 3, 8))),
                new WorkshopInfo.Machine(Optional.empty()));
        for (WorkshopInfo info : infos) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            WorkshopInfo.STREAM_CODEC.encode(buf, info);
            WorkshopInfo decoded = WorkshopInfo.STREAM_CODEC.decode(buf);
            // Compared by text, not by record equality: ItemStack equality is not a wire check, the printed form lists every field.
            helper.assertTrue(decoded.getClass() == info.getClass() && decoded.toString().equals(info.toString()),
                    "The snapshot round-trips, got " + decoded + " for " + info);
        }
        RegistryFriendlyByteBuf bad = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        ByteBufCodecs.VAR_INT.encode(bad, 99);
        boolean rejected = false;
        try {
            WorkshopInfo.STREAM_CODEC.decode(bad);
        } catch (RuntimeException ignored) {
            rejected = true;
        }
        helper.assertTrue(rejected, "A variant that is no snapshot is rejected");
        helper.succeed();
    }

    public static void slotAtFollowsTheFacing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(10, 20, 30);
        // Slot 0 is the top right seen from the front: model x 12.4, y 12.8, on the tablets' plane (model z 11).
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.775, 20.8, 30.6875), pos).equals(OptionalInt.of(0)),
                "North: the top right slot");
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.SOUTH, new Vec3(10.225, 20.8, 30.3125), pos).equals(OptionalInt.of(0)),
                "South: the top right slot");
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.EAST, new Vec3(10.3125, 20.8, 30.225), pos).equals(OptionalInt.of(0)),
                "East: the top right slot");
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.WEST, new Vec3(10.6875, 20.8, 30.775), pos).equals(OptionalInt.of(0)),
                "West: the top right slot");
        // Slot 4 is the middle: model x 8.0, y 7.8.
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.5, 20.4875, 30.6875), pos).equals(OptionalInt.of(4)),
                "North: the middle slot");
        // The cells cover the whole opening without gaps: a hit between two slots, or over a board, takes the nearest slot.
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.65625, 20.8, 30.6875), pos).equals(OptionalInt.of(0)),
                "Between the top row slots the nearer (right) slot answers");
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.775, 20.65625, 30.6875), pos).equals(OptionalInt.of(0)),
                "Over the board between the rows the nearer (top) slot answers");
        // A hit on the front face of the plate, or outside the opening, is no slot.
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.775, 20.8, 30.5), pos).isEmpty(),
                "A front-face hit is not on the tablets' plane");
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.03125, 20.8, 30.6875), pos).isEmpty(),
                "A hit on the plate's side is outside the opening");
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.5, 20.03125, 30.6875), pos).isEmpty(),
                "A hit on the plate's bottom is outside the opening");
        helper.succeed();
    }

    /**
     * Projecting the view ray from above to the tablets' plane moves the hit from the top row the front face shows into the middle row
     * the player actually sees; from the side, the same shelf's top row is unchanged.
     */
    public static void shelfProjectionFromAbove(GameTestHelper helper) {
        BlockPos pos = new BlockPos(10, 20, 30);
        // From above: the front-face hit sits over slot 1 (model x 8.0, y 12.8), but the ray continued three pixels deeper lands
        // over slot 4 (model x 8.0, y 9.2).
        Vec3 projected = TabletShelfGeometry.projectToTabletPlane(Direction.NORTH,
                new Vec3(10.5, 22.0, 29.5), new Vec3(10.5, 20.8, 30.5), pos);
        helper.assertTrue(Math.abs(projected.z - 30.6875) < 1.0E-9 && Math.abs(projected.y - 20.575) < 1.0E-9
                        && Math.abs(projected.x - 10.5) < 1.0E-9,
                "The ray lands on the tablets' plane, it is " + projected);
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, projected, pos).equals(OptionalInt.of(4)),
                "From above, the projected hit takes the middle slot the player sees");
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, new Vec3(10.5, 20.8, 30.5), pos).isEmpty(),
                "The unprojected front-face hit takes no slot");
        // From the side: a level ray through the front face, aimed at slot 1 (model x 8.0, y 12.8), lands on that slot on the plane.
        Vec3 sideProjected = TabletShelfGeometry.projectToTabletPlane(Direction.NORTH,
                new Vec3(13.5, 20.8, 27.6875), new Vec3(10.6875, 20.8, 30.5), pos);
        helper.assertTrue(sideProjected.distanceTo(new Vec3(10.5, 20.8, 30.6875)) < 1.0E-9,
                "A level ray lands on the slot centre it aims at, it is " + sideProjected);
        helper.assertTrue(TabletShelfGeometry.slotAt(Direction.NORTH, sideProjected, pos).equals(OptionalInt.of(1)),
                "From the side, the projected hit keeps the top row");
        helper.succeed();
    }

    /**
     * For every facing, a ray in front of the shelf through the front face meets the tablets' plane exactly at the slot centre it aims
     * for; a hit on a side, the back or the top is never projected.
     */
    public static void shelfProjectionForAllFacings(GameTestHelper helper) {
        BlockPos pos = new BlockPos(10, 20, 30);
        for (Direction facing : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
            // Slot 0 centre on the plane, built from the model axes the way slotAt reads them.
            double modelX = TabletShelfGeometry.slotX(0);
            double modelY = TabletShelfGeometry.slotY(0);
            double axis = TabletShelfGeometry.tabletPlaneLocal(facing);
            Vec3 planePoint = switch (facing) {
                case NORTH -> new Vec3(pos.getX() + modelX / 16.0D, pos.getY() + modelY / 16.0D, pos.getZ() + axis);
                case SOUTH -> new Vec3(pos.getX() + (1.0D - modelX / 16.0D), pos.getY() + modelY / 16.0D, pos.getZ() + axis);
                case EAST -> new Vec3(pos.getX() + axis, pos.getY() + modelY / 16.0D, pos.getZ() + (1.0D - modelX / 16.0D));
                case WEST -> new Vec3(pos.getX() + axis, pos.getY() + modelY / 16.0D, pos.getZ() + modelX / 16.0D);
                default -> throw new IllegalStateException("No plane point for " + facing);
            };
            // The into-block direction, three blocks in front of the plane for the eye and just in front of the front face for the hit.
            Vec3 into = switch (facing) {
                case NORTH -> new Vec3(0.0, 0.0, 1.0);
                case SOUTH -> new Vec3(0.0, 0.0, -1.0);
                case EAST -> new Vec3(-1.0, 0.0, 0.0);
                case WEST -> new Vec3(1.0, 0.0, 0.0);
                default -> throw new IllegalStateException("No into direction for " + facing);
            };
            Vec3 eye = planePoint.subtract(into.scale(3.0));
            Vec3 hit = planePoint.subtract(into.scale(3.0D / 16.0D));
            Vec3 projected = TabletShelfGeometry.projectToTabletPlane(facing, eye, hit, pos);
            helper.assertTrue(projected.distanceTo(planePoint) < 1.0E-9,
                    facing + ": the projection meets the plane at the aimed slot centre, it is " + projected);
            helper.assertTrue(TabletShelfGeometry.slotAt(facing, projected, pos).equals(OptionalInt.of(0)),
                    facing + ": the projected hit takes slot 0");
            // A side hit (front-face depth is not the hit's axis coordinate) is returned unchanged and gives no slot.
            Vec3 sideHit = planePoint.add(new Vec3(0.25, 0.0, 0.0));
            helper.assertTrue(TabletShelfGeometry.projectToTabletPlane(facing, eye, sideHit, pos).equals(sideHit),
                    facing + ": a side hit is not projected");
        }
        helper.succeed();
    }

    /**
     * The client asks again on the timing of {@link WorkshopInfoTiming}: a snapshot every 10 ticks, an empty answer every 40, an unanswered
     * request after 10, and a new target only once the 4-tick minimum gap is over. A game time that went backwards counts as due.
     */
    public static void timingRules(GameTestHelper helper) {
        helper.assertTrue(WorkshopInfoTiming.interval(false, true) == 10, "An unanswered request repeats after 10 ticks");
        helper.assertTrue(WorkshopInfoTiming.interval(true, true) == 10, "A target with a snapshot refreshes after 10 ticks");
        helper.assertTrue(WorkshopInfoTiming.interval(true, false) == 40, "A target answered with nothing is asked again after 40 ticks");
        helper.assertTrue(!WorkshopInfoTiming.due(109, 100, true, true), "A snapshot target is not due before 10 ticks");
        helper.assertTrue(WorkshopInfoTiming.due(110, 100, true, true), "A snapshot target is due after 10 ticks");
        helper.assertTrue(!WorkshopInfoTiming.due(139, 100, true, false), "An empty target is not due before 40 ticks");
        helper.assertTrue(WorkshopInfoTiming.due(140, 100, true, false), "An empty target is due after 40 ticks");
        helper.assertTrue(WorkshopInfoTiming.due(99, 100, true, true), "A game time that went backwards is due");
        helper.assertTrue(WorkshopInfoTiming.gapOver(0, Long.MIN_VALUE), "The first ask has no last ask to wait out");
        helper.assertTrue(!WorkshopInfoTiming.gapOver(103, 100), "A new target waits out the 4-tick minimum gap");
        helper.assertTrue(WorkshopInfoTiming.gapOver(104, 100), "A new target goes out once the minimum gap is over");
        helper.assertTrue(WorkshopInfoTiming.gapOver(99, 100), "A game time that went backwards is over the gap");
        helper.assertTrue(!WorkshopInfoTiming.slotChanged(2, 2), "Same shelf slot is not changed");
        helper.assertTrue(WorkshopInfoTiming.slotChanged(3, 2), "Different shelf slot is changed");
        helper.assertTrue(!WorkshopInfoTiming.shouldAskSameTarget(103, 100, true, true, 3, 2),
                "A changed shelf slot waits out the 4-tick minimum gap");
        helper.assertTrue(WorkshopInfoTiming.shouldAskSameTarget(104, 100, true, true, 3, 2),
                "A changed shelf slot asks as soon as the 4-tick minimum gap is over");
        helper.assertTrue(!WorkshopInfoTiming.shouldAskSameTarget(105, 100, true, true, 2, 2),
                "An unchanged shelf slot still waits for the 10-tick refresh");
        helper.assertTrue(WorkshopInfoTiming.shouldAskSameTarget(110, 100, true, true, 2, 2),
                "An unchanged shelf slot refreshes after 10 ticks");
        helper.succeed();
    }

    /**
     * The cache drops the previous answer when the target changes, keeps it when the same target is asked again, and an answered empty
     * result is not a snapshot.
     */
    public static void cacheRules(GameTestHelper helper) {
        BlockPos first = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(3, 2, 3);
        WorkshopInfoCache.drop();
        WorkshopInfoCache.markAsked(first, 100);
        WorkshopInfoCache.answer(first, Optional.of(new WorkshopInfo.Unlinked()));
        helper.assertTrue(WorkshopInfoCache.hasSnapshot() && WorkshopInfoCache.snapshotAt(first).isPresent(),
                "An answered target has its snapshot");
        WorkshopInfoCache.markAsked(first, 110);
        helper.assertTrue(WorkshopInfoCache.snapshotAt(first).isPresent(), "Asking the same target again keeps its snapshot");
        WorkshopInfoCache.markAsked(second, 120);
        helper.assertTrue(!WorkshopInfoCache.answered() && WorkshopInfoCache.snapshotAt(first).isEmpty(),
                "A new target drops the previous answer");
        WorkshopInfoCache.answer(second, Optional.empty());
        helper.assertTrue(WorkshopInfoCache.answered() && !WorkshopInfoCache.hasSnapshot(),
                "An answered empty result is not a snapshot");
        WorkshopInfoCache.drop();
        WorkshopInfoCache.markAsked(first, 200, 1);
        WorkshopInfoCache.answer(first, Optional.of(new WorkshopInfo.TabletShelf(5, 9, 1, new ItemStack(Items.TORCH))));
        WorkshopInfoCache.clearShelfAim(first, 2);
        WorkshopInfo.TabletShelf cleared = (WorkshopInfo.TabletShelf) WorkshopInfoCache.snapshotAt(first).orElseThrow();
        helper.assertTrue(cleared.count() == 5 && cleared.capacity() == 9, "Clearing shelf aim keeps count and capacity");
        helper.assertTrue(cleared.aimedSlot() == -1 && cleared.aimedResult().isEmpty(), "Clearing shelf aim drops stale slot and result");
        WorkshopInfoCache.drop();
        helper.succeed();
    }

    /**
     * The server answers at most once per player per minimum gap, and a game time that went backwards counts as expired. The hit the client
     * sends is clamped onto the block it names, and a non-finite hit is rejected.
     */
    public static void requestGuards(GameTestHelper helper) {
        helper.assertTrue(MessageWorkshopInfoRequest.answerAllowed(100, null, 4), "The first answer is always allowed");
        helper.assertTrue(!MessageWorkshopInfoRequest.answerAllowed(103, 100L, 4), "An answer inside the minimum gap is refused");
        helper.assertTrue(MessageWorkshopInfoRequest.answerAllowed(104, 100L, 4), "An answer once the minimum gap is over is allowed");
        helper.assertTrue(MessageWorkshopInfoRequest.answerAllowed(99, 100L, 4), "A game time that went backwards counts as expired");

        BlockPos pos = new BlockPos(10, 20, 30);
        helper.assertTrue(MessageWorkshopInfoRequest.clampHit(pos, new Vec3(10.5, 20.5, 30.5)).equals(new Vec3(10.5, 20.5, 30.5)),
                "A hit inside the block is kept");
        helper.assertTrue(MessageWorkshopInfoRequest.clampHit(pos, new Vec3(9.5, 21.5, 30.5)).equals(new Vec3(10.0, 21.0, 30.5)),
                "A hit outside the block is pulled onto it");
        helper.assertTrue(MessageWorkshopInfoRequest.clampHit(pos, new Vec3(Double.NaN, 20.5, 30.5)) == null,
                "A non-finite hit is rejected");
        helper.assertTrue(MessageWorkshopInfoRequest.clampHit(pos, new Vec3(10.5, Double.POSITIVE_INFINITY, 30.5)) == null,
                "An infinite hit is rejected");
        helper.succeed();
    }

    /**
     * The handler's answer: a valid request for an unlinked board answers with it, a second request in the same game time is rate-limited
     * (no answer at all), and a request out of range, with a non-finite hit, or in an unloaded chunk answers with nothing - the unloaded
     * chunk stays unloaded, since answering never loads it.
     */
    public static void requestHandlerGuards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, new BlockPos(4, 2, 0));
        BlockPos board = helper.absolutePos(new BlockPos(4, 2, 0));
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.teleportTo(level, board.getX() + 0.5, board.getY(), board.getZ() + 1.5, Set.of(), 0.0F, 0.0F, false);

        Optional<Optional<WorkshopInfo>> valid = MessageWorkshopInfoRequest.answer(level, player, board,
                new Vec3(board.getX() + 0.5, board.getY() + 0.5, board.getZ() + 0.5));
        helper.assertTrue(valid.isPresent() && valid.get().equals(Optional.of(new WorkshopInfo.Unlinked())),
                "A valid request answers with the unlinked board, it is " + valid);
        helper.assertTrue(MessageWorkshopInfoRequest.answer(level, player, board,
                        new Vec3(board.getX() + 0.5, board.getY() + 0.5, board.getZ() + 0.5)).isEmpty(),
                "A second request in the same game time is rate-limited: no answer");

        ServerPlayer outOfRange = MockPlayers.serverPlayer(helper);
        outOfRange.teleportTo(level, board.getX() + 0.5, board.getY(), board.getZ() + 1.5, Set.of(), 0.0F, 0.0F, false);
        BlockPos far = board.offset(50, 0, 0);
        helper.assertTrue(MessageWorkshopInfoRequest.answer(level, outOfRange, far,
                        new Vec3(far.getX() + 0.5, far.getY() + 0.5, far.getZ() + 0.5)).equals(Optional.of(Optional.empty())),
                "A request out of range answers with nothing");

        ServerPlayer badHit = MockPlayers.serverPlayer(helper);
        badHit.teleportTo(level, board.getX() + 0.5, board.getY(), board.getZ() + 1.5, Set.of(), 0.0F, 0.0F, false);
        helper.assertTrue(MessageWorkshopInfoRequest.answer(level, badHit, board,
                        new Vec3(Double.NaN, board.getY() + 0.5, board.getZ() + 0.5)).equals(Optional.of(Optional.empty())),
                "A non-finite hit answers with nothing");

        ServerPlayer unloaded = MockPlayers.serverPlayer(helper);
        unloaded.teleportTo(level, board.getX() + 0.5, board.getY(), board.getZ() + 1.5, Set.of(), 0.0F, 0.0F, false);
        BlockPos away = new BlockPos(10000, 2, 10000);
        helper.assertTrue(MessageWorkshopInfoRequest.answer(level, unloaded, away,
                        new Vec3(away.getX() + 0.5, away.getY() + 0.5, away.getZ() + 0.5)).equals(Optional.of(Optional.empty())),
                "A request in an unloaded chunk answers with nothing");
        helper.assertTrue(!level.hasChunkAt(away), "Answering does not load the chunk");
        helper.succeed();
    }

    /**
     * The short label of an order's state, shared by the queue and the HUD, and which states need the player's action: the working states
     * and the ones that only move stay neutral, the rest are shown in the problem colour.
     */
    public static void orderStateLabelsAndNeedsAction(GameTestHelper helper) {
        String key = "gui.principiamagica.workshop.board.queue.";
        helper.assertTrue(OrderStateText.shortLabel(OrderAccounting.State.CRAFTING, true, 2, 4, 0)
                        .equals(Component.translatable(key + "short.crafting_of", 2, 4)),
                "A crafting production shows its progress");
        helper.assertTrue(OrderStateText.shortLabel(OrderAccounting.State.COLLECTING, true, 1, 3, 0)
                        .equals(Component.translatable(key + "short.collecting_of", 1, 3)),
                "A collecting order shows its progress");
        helper.assertTrue(OrderStateText.shortLabel(OrderAccounting.State.WAITING_INGREDIENTS, true, 0, 0, 5)
                        .equals(Component.translatable(key + "short.waiting_items", 5)),
                "A waiting order shows what it is missing");
        helper.assertTrue(OrderStateText.shortLabel(OrderAccounting.State.RETURNING, true, 3, 0, 0)
                        .equals(Component.translatable(key + "short.returning", 3)),
                "A returning production shows how much is still to return");
        helper.assertTrue(OrderStateText.shortLabel(OrderAccounting.State.NO_GOLEM, false, 0, 0, 0)
                        .equals(Component.translatable(key + "short.no_golem")),
                "A state without progress shows the label of its state");

        Set<OrderAccounting.State> neutral = Set.of(OrderAccounting.State.FINISHED, OrderAccounting.State.IN_PROGRESS,
                OrderAccounting.State.QUEUED, OrderAccounting.State.CRAFTING, OrderAccounting.State.PROCESSING,
                OrderAccounting.State.COLLECTING, OrderAccounting.State.ON_THE_WAY, OrderAccounting.State.RETURNING,
                OrderAccounting.State.ASLEEP);
        for (OrderAccounting.State state : OrderAccounting.State.values()) {
            helper.assertTrue(state.needsAction() == !neutral.contains(state),
                    "The state " + state + " needs the player's action: " + state.needsAction());
        }
        helper.succeed();
    }

    /**
     * The first-order row is red only for states needing the player's action, the empty-shelf hint shows only when the shelf holds no
     * tablet, and a running machine is shown in the text colour.
     */
    public static void rowsColourFirstOrderByNeed(GameTestHelper helper) {
        WorkshopInfo.FirstOrder blocked = new WorkshopInfo.FirstOrder(new ItemStack(Items.CHEST, 1), 0, 1,
                OrderAccounting.State.NO_GOLEM, false, 0, Optional.empty());
        List<InfoRow> blockedRows = WorkshopInfo.rows(
                new WorkshopInfo.OrderBoard(Optional.of(blocked), 1, 0, new MachineCounts(0, 0)), true);
        helper.assertTrue(blockedRows.get(1).color() == InfoRow.PROBLEM_COLOR,
                "A state needing the player's action is shown in the problem colour");

        WorkshopInfo.FirstOrder working = new WorkshopInfo.FirstOrder(new ItemStack(Items.CHEST, 1), 0, 1,
                OrderAccounting.State.CRAFTING, false, 0, Optional.of(new WorkshopInfo.Progress(1, 4)));
        List<InfoRow> workingRows = WorkshopInfo.rows(
                new WorkshopInfo.OrderBoard(Optional.of(working), 1, 0, new MachineCounts(0, 0)), true);
        helper.assertTrue(workingRows.get(1).color() == InfoRow.NEUTRAL_COLOR, "A working state stays neutral");

        helper.assertTrue(WorkshopInfo.rows(new WorkshopInfo.TabletShelf(0, 9, 0, ItemStack.EMPTY), false).size() == 2,
                "An aimed empty shelf hints to add a tablet");
        helper.assertTrue(WorkshopInfo.rows(new WorkshopInfo.TabletShelf(1, 9, 0, ItemStack.EMPTY), false).size() == 1,
                "A shelf that holds a tablet does not hint to add one");

        List<InfoRow> making = WorkshopInfo.rows(new WorkshopInfo.Machine(
                Optional.of(new WorkshopInfo.MachineBatchInfo(new ItemStack(Items.IRON_INGOT, 1), 0, 8))), false);
        helper.assertTrue(making.getFirst().color() == InfoRow.TEXT_COLOR, "A running machine is shown in the text colour");
        helper.succeed();
    }

    /**
     * An unmarked machine is not a workshop block yet and gets no snapshot, an unlinked order board says it is not linked, and a block in
     * an unloaded chunk gets no snapshot without loading its chunk.
     */
    public static void builderUnmarkedMachineAndUnlinkedBoard(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos furnace = new BlockPos(2, 2, 0);
        helper.setBlock(furnace, Blocks.FURNACE);
        helper.assertTrue(WorkshopInfoBuilder.of(helper.getLevel(), helper.absolutePos(furnace), new Vec3(2.5, 2.5, 0.5)).isEmpty(),
                "An unmarked machine gets no snapshot");

        WorkshopLinkGameTests.placeBoard(helper, new BlockPos(4, 2, 0));
        helper.assertTrue(WorkshopInfoBuilder.of(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 0)), new Vec3(4.5, 2.5, 0.5))
                        .equals(Optional.of(new WorkshopInfo.Unlinked())),
                "An unlinked order board says it is not linked");
        helper.assertTrue(WorkshopInfoBuilder.of(helper.getLevel(), new BlockPos(10000, 2, 10000), new Vec3(10000.5, 2.5, 10000.5)).isEmpty(),
                "A block in an unloaded chunk gets no snapshot");
        helper.succeed();
    }

    /**
     * A placed seal shows its kind and settings, whatever workshop links there are.
     */
    public static void builderSeal(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos seal = new BlockPos(5, 2, 0);
        SealGameTests.seal(helper, seal, Direction.EAST, SealGameTests.itemsConfig(Items.COBBLESTONE));
        WorkshopInfo info = WorkshopInfoBuilder.of(helper.getLevel(), helper.absolutePos(seal), new Vec3(5.5, 2.5, 0.5)).orElseThrow();
        helper.assertTrue(info instanceof WorkshopInfo.Seal found && found.kind() == SealKind.ITEMS && !found.deny() && !found.respectData(),
                "A placed seal shows its kind and settings, it is " + info);
        helper.succeed();
    }

    /**
     * A linked tablet shelf shows its count, and a hit on a slot names the result of the tablet in that slot.
     */
    public static void builderLinkedShelfAimedSlot(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 0));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopRecipeGameTests.workshopWithShelf(helper, golem, player);
        WorkshopRecipeGameTests.shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));
        BlockPos shelf = helper.absolutePos(new BlockPos(6, 2, 0));

        WorkshopInfo.TabletShelf info = (WorkshopInfo.TabletShelf) WorkshopInfoBuilder.of(helper.getLevel(), shelf,
                new Vec3(shelf.getX() + 0.775, shelf.getY() + 0.8, shelf.getZ() + 0.6875)).orElseThrow();
        helper.assertTrue(info.count() == 1 && info.aimedSlot() == 0 && info.aimedResult().is(Items.TORCH),
                "A hit on the first slot names the torch tablet, it is " + info);
        helper.succeed();
    }

    /**
     * A linked scribal orrery says it is not linked before it links, and a linked work mat is free until a golem holds it, when it shows
     * what the golem crafts.
     */
    public static void builderLinkedDeskAndMat(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, new BlockPos(4, 2, 0));
        BlockPos mat = new BlockPos(6, 2, 2);
        BlockPos desk = new BlockPos(6, 2, 4);
        helper.setBlock(mat, BlockRegistry.WORK_MAT.get());
        helper.setBlock(desk, BlockRegistry.SCRIBAL_ORRERY.get());
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(new BlockPos(4, 2, 0));
        BlockPos matAbs = helper.absolutePos(mat);
        BlockPos deskAbs = helper.absolutePos(desk);

        helper.assertTrue(WorkshopInfoBuilder.of(level, deskAbs, new Vec3(6.5, 2.5, 4.5))
                        .equals(Optional.of(new WorkshopInfo.Unlinked())),
                "An unlinked scribal orrery says it is not linked");

        GolemEntity golem = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 0));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, matAbs, golem) == WorkshopBoards.PartResult.LINKED,
                "The work mat links");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, deskAbs, golem) == WorkshopBoards.PartResult.LINKED,
                "The scribal orrery links");

        WorkshopInfo.Orrery orrery = (WorkshopInfo.Orrery) WorkshopInfoBuilder.of(level, deskAbs, new Vec3(6.5, 2.5, 4.5)).orElseThrow();
        helper.assertTrue(orrery.usedOrders() == 0 && orrery.totalOrders() == 1 && orrery.depth() == 3 && orrery.depthCap() == 3
                        && !orrery.depthCapped() && orrery.clocks() == 0 && orrery.rings() == 0 && orrery.mirroredPairs() == 0,
                "A linked orrery shows its plan numbers, it is " + orrery);
        helper.assertTrue(WorkshopInfoBuilder.of(level, matAbs, new Vec3(6.5, 2.5, 2.5))
                        .equals(Optional.of(new WorkshopInfo.WorkMat(Optional.empty()))),
                "A linked work mat with no golem on it is free");

        helper.assertTrue(WorkReservations.tryReserve(level, matAbs, golem.getUUID(), 100), "The golem holds the mat");
        golem.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(board), WorkshopRecipes.sourceFor(level, golem).orElseThrow().recipe(), 1));
        WorkshopInfo.WorkMat held = (WorkshopInfo.WorkMat) WorkshopInfoBuilder.of(level, matAbs, new Vec3(6.5, 2.5, 2.5)).orElseThrow();
        helper.assertTrue(held.holder().isPresent() && held.holder().get().crafting().isPresent()
                        && held.holder().get().crafting().get().is(Items.TORCH),
                "A held mat shows the golem's craft, it is " + held);
        helper.succeed();
    }

    public static void rowsOfAnUnlinkedBlock(GameTestHelper helper) {
        helper.assertTrue(WorkshopInfo.rows(new WorkshopInfo.Unlinked(), false).size() == 2,
                "Without a stylus the unlinked block shows the link hint too");
        helper.assertTrue(WorkshopInfo.rows(new WorkshopInfo.Unlinked(), true).size() == 1,
                "With a stylus the hint is dropped");
        helper.assertTrue(WorkshopInfo.rows(new WorkshopInfo.OrderBoard(Optional.empty(), 0, 0, new MachineCounts(0, 0)), true).size() == 2,
                "An empty board shows its open orders and its golems");
        helper.succeed();
    }

    // --- builder: archives, machines, board, production mat, first-order cache ---

    /**
     * The orrery rows show parallel orders in use and total, depth, water clocks, rings and mirrored pairs, and a research cap row only when the
     * research lowers the depth.
     */
    public static void orreryRowsShowCapacityAndResearchCap(GameTestHelper helper) {
        List<InfoRow> capped = WorkshopInfo.rows(new WorkshopInfo.Orrery(2, 4, 5, 5, true, 3, 2, 1), true);
        helper.assertTrue(capped.size() == 6, "An orrery capped by research has six rows including the cap, got " + capped);
        for (String key : List.of("hud.principiamagica.workshop.orrery.orders", "hud.principiamagica.workshop.orrery.depth",
                "hud.principiamagica.workshop.orrery.depth_capped", "hud.principiamagica.workshop.orrery.clocks",
                "hud.principiamagica.workshop.orrery.rings", "hud.principiamagica.workshop.orrery.pairs")) {
            helper.assertTrue(capped.stream().anyMatch(row -> row.text().getContents() instanceof TranslatableContents text && text.getKey().equals(key)),
                    "The orrery rows show " + key + ", got " + capped);
        }
        List<InfoRow> uncapped = WorkshopInfo.rows(new WorkshopInfo.Orrery(1, 2, 3, 5, false, 1, 0, 0), true);
        helper.assertTrue(uncapped.size() == 5
                        && uncapped.stream().noneMatch(row -> row.text().getContents() instanceof TranslatableContents text
                        && text.getKey().equals("hud.principiamagica.workshop.orrery.depth_capped")),
                "An uncapped orrery does not show the research cap row, got " + uncapped);
        helper.succeed();
    }

    /**
     * The water clock rows say that no orrery is in range, that it is idle, or show the tracked item with its progress bar.
     */
    public static void waterClockRowsShowStates(GameTestHelper helper) {
        List<InfoRow> noOrrery = WorkshopInfo.rows(new WorkshopInfo.WaterClock(false, Optional.empty(), 0.0F), true);
        helper.assertTrue(noOrrery.size() == 1 && hasKey(noOrrery.getFirst(), "hud.principiamagica.workshop.water_clock.no_orrery"),
                "A clock without an orrery says so, got " + noOrrery);
        List<InfoRow> idle = WorkshopInfo.rows(new WorkshopInfo.WaterClock(true, Optional.empty(), 0.0F), true);
        helper.assertTrue(idle.size() == 1 && hasKey(idle.getFirst(), "hud.principiamagica.workshop.water_clock.idle"),
                "A clock with an orrery and no order is idle, got " + idle);
        List<InfoRow> tracking = WorkshopInfo.rows(
                new WorkshopInfo.WaterClock(true, Optional.of(new ItemStack(Items.CHEST, 1)), 0.4F), true);
        helper.assertTrue(tracking.size() == 1 && tracking.getFirst().hasItem() && tracking.getFirst().item().is(Items.CHEST)
                        && tracking.getFirst().hasBar() && Math.abs(tracking.getFirst().barFraction() - 0.4F) < 1.0E-5F
                        && hasKey(tracking.getFirst(), "hud.principiamagica.workshop.water_clock.tracking"),
                "A tracking clock shows its item and progress, got " + tracking);
        helper.succeed();
    }

    private static boolean hasKey(InfoRow row, String key) {
        return row.text().getContents() instanceof TranslatableContents text && text.getKey().equals(key);
    }

    private static WorkshopInfo.Archive archiveAt(GameTestHelper helper, BlockPos asked) {
        return (WorkshopInfo.Archive) WorkshopInfoBuilder.of(helper.getLevel(), asked,
                new Vec3(asked.getX() + 0.5, asked.getY() + 0.5, asked.getZ() + 0.5)).orElseThrow();
    }

    /**
     * A linked archive wall of a started chest production: the index and a slate answer the same formed size, capacity and order count.
     */
    public static void builderArchiveHalvesWithOrder(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, order);
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest production starts");
        BlockPos index = helper.absolutePos(new BlockPos(8, 2, 0));
        WorkshopInfo.Archive fromIndex = archiveAt(helper, index);
        WorkshopInfo.Archive fromSlate = archiveAt(helper, index.above());
        helper.assertTrue(fromIndex.formed() && fromIndex.linked() && fromIndex.width() == 2 && fromIndex.height() == 2
                        && fromIndex.capacity() == 27 && fromIndex.orders() == 1 && fromIndex.used() == fromSlate.used()
                        && fromSlate.equals(fromIndex),
                "The index and the slate answer the same wall with one order, they are " + fromIndex + " and " + fromSlate);
        helper.succeed();
    }

    /**
     * A linked archive wall with no order using it answers with no orders.
     */
    public static void builderArchiveWithoutOrder(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        WorkshopInfo.Archive info = archiveAt(helper, helper.absolutePos(new BlockPos(8, 2, 0)));
        helper.assertTrue(info.formed() && info.linked() && info.orders() == 0 && info.used() == 0,
                "An archive wall without an order has no order and no used slots, it is " + info);
        helper.succeed();
    }

    /**
     * An archive wall that no workshop links answers with its formed size and not linked.
     */
    public static void builderArchiveNotLinked(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, new BlockPos(6, 2, 0));
        WorkshopInfo.Archive info = archiveAt(helper, helper.absolutePos(new BlockPos(6, 2, 0)));
        helper.assertTrue(info.formed() && !info.linked() && info.width() == 2 && info.height() == 2 && info.capacity() == 27,
                "An unlinked archive wall still shows its formed size and says it is not linked, it is " + info);
        helper.succeed();
    }

    private record FurnaceScene(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos board, BlockPos furnace, UUID workshop) {
    }

    private static FurnaceScene markedFurnace(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, new BlockPos(4, 2, 0));
        WorkshopMachineGameTests.placeFurnace(helper, new BlockPos(6, 2, 0));
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 0));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        BlockPos board = helper.absolutePos(new BlockPos(4, 2, 0));
        BlockPos furnace = helper.absolutePos(new BlockPos(6, 2, 0));
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, furnace, golem) == WorkshopBoards.PartResult.LINKED,
                "The furnace is marked");
        return new FurnaceScene(level, player, golem, board, furnace, WorkshopBoards.at(level, board).orElseThrow().id());
    }

    private static WorkshopInfo.Machine machineAt(GameTestHelper helper, BlockPos furnace) {
        return (WorkshopInfo.Machine) WorkshopInfoBuilder.of(helper.getLevel(), furnace,
                new Vec3(furnace.getX() + 0.5, furnace.getY() + 0.5, furnace.getZ() + 0.5)).orElseThrow();
    }

    private static MachineRecipe glassRecipe() {
        return new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), new ItemStack(Items.GLASS),
                Optional.empty(), Optional.empty());
    }

    private static void putBatch(GameTestHelper helper, FurnaceScene scene, MachineBatch batch) {
        Workshops.of(scene.level()).putBatch(batch);
    }

    private static MachineBatch glassBatch(FurnaceScene scene, int crafts) {
        return MachineBatch.started(scene.workshop(), GlobalPos.of(scene.level().dimension(), scene.furnace()),
                new CraftPurpose.Stock(scene.board()), glassRecipe(), crafts);
    }

    private static void furnaceSet(FurnaceScene scene, int slot, ItemStack stack) {
        ((AbstractFurnaceBlockEntity) scene.level().getBlockEntity(scene.furnace())).setItem(slot, stack);
    }

    /**
     * A marked furnace with no batch answers with none.
     */
    public static void builderMachineIdle(GameTestHelper helper) {
        FurnaceScene scene = markedFurnace(helper);
        WorkshopInfo.Machine info = machineAt(helper, scene.furnace());
        helper.assertTrue(info.batch().isEmpty(), "An idle furnace answers with no batch, it is " + info);
        helper.succeed();
    }

    /**
     * A running batch: two crafts, one collected, the result named.
     */
    public static void builderMachineRunningBatch(GameTestHelper helper) {
        FurnaceScene scene = markedFurnace(helper);
        furnaceSet(scene, 0, new ItemStack(Items.SAND, 2));
        furnaceSet(scene, 1, new ItemStack(Items.COAL, 1));
        putBatch(helper, scene, glassBatch(scene, 2).withCollected(1, 10L));
        WorkshopInfo.MachineBatchInfo batch = machineAt(helper, scene.furnace()).batch().orElseThrow();
        helper.assertTrue(batch.result().is(Items.GLASS) && batch.collected() == 1 && batch.total() == 2,
                "A running batch shows its result, one collected of two, it is " + batch);
        helper.succeed();
    }

    /**
     * After unmarking, the furnace is no workshop block again and answers with nothing.
     */
    public static void builderMachineAfterUnmarking(GameTestHelper helper) {
        FurnaceScene scene = markedFurnace(helper);
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), scene.level(), scene.board(), scene.furnace(), scene.golem())
                        == WorkshopBoards.PartResult.UNLINKED, "The furnace unmarks");
        helper.assertTrue(WorkshopInfoBuilder.of(scene.level(), scene.furnace(),
                        new Vec3(scene.furnace().getX() + 0.5, scene.furnace().getY() + 0.5, scene.furnace().getZ() + 0.5)).isEmpty(),
                "After unmarking, the furnace gets no snapshot");
        helper.succeed();
    }

    /**
     * A linked board with a finished order first, then an active one: the first-order answer skips the finished order, the open count
     * counts only the active one, both golems count, and the marked furnace with a batch counts as making.
     */
    public static void builderBoardFirstActiveOrder(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, new BlockPos(4, 2, 0));
        WorkshopMachineGameTests.placeFurnace(helper, new BlockPos(6, 2, 0));
        GolemEntity first = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 0));
        GolemEntity second = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 2));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first, second);
        BlockPos board = helper.absolutePos(new BlockPos(4, 2, 0));
        BlockPos furnace = helper.absolutePos(new BlockPos(6, 2, 0));
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, first) == WorkshopBoards.ConnectResult.CONNECTED, "The first golem connects");
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, second) == WorkshopBoards.ConnectResult.CONNECTED, "The second golem connects");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, furnace, first) == WorkshopBoards.PartResult.LINKED, "The furnace is marked");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        Order finished = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 1, 1, Optional.empty(), Optional.empty(), 0L, false);
        Order active = new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 2, 0, Optional.empty(), Optional.empty(), 0L, false);
        Workshops.of(level).update(workshop, found -> found.withOrders(List.of(finished, active)));
        FurnaceScene scene = new FurnaceScene(level, player, first, board, furnace, workshop);
        furnaceSet(scene, 1, new ItemStack(Items.COAL, 1));
        putBatch(helper, scene, glassBatch(scene, 1).withLoadedTicks(2000L));
        WorkshopInfoBuilder.forget(active.id());
        WorkshopInfo.OrderBoard info = (WorkshopInfo.OrderBoard) WorkshopInfoBuilder.of(level, board,
                new Vec3(board.getX() + 0.5, board.getY() + 0.5, board.getZ() + 0.5)).orElseThrow();
        helper.assertTrue(info.first().isPresent() && info.first().get().result().is(Items.CHEST) && info.first().get().amount() == 2,
                "The first-order answer skips the finished order, it is " + info);
        helper.assertTrue(info.open() == 1 && info.golems() == 2, "One open order and two golems, it is " + info);
        helper.assertTrue(info.machines().equals(new MachineCounts(1, 1)), "One marked machine, making, it is " + info);
        helper.succeed();
    }

    /**
     * A golem on a production step at a work mat: the mat names the step's first produced item, not the golem's own tablet result.
     */
    public static void builderMatOnProductionStep(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, order);
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest production starts");
        Production production = Productions.of(scene.level(), order.id()).orElseThrow();
        BlockPos mat = helper.absolutePos(new BlockPos(8, 2, 2));
        helper.assertTrue(WorkReservations.tryReserve(scene.level(), mat, scene.golem().getUUID(), 100), "The golem holds the mat");
        Workshops.of(scene.level()).putProduction(production.withStage(Production.Stage.CRAFTING)
                .withWorking(List.of(new Work(scene.golem().getUUID(), mat, 0, 0, 0, 1, List.of(), List.of()))));
        WorkshopInfo.WorkMat info = (WorkshopInfo.WorkMat) WorkshopInfoBuilder.of(scene.level(), mat,
                new Vec3(mat.getX() + 0.5, mat.getY() + 0.5, mat.getZ() + 0.5)).orElseThrow();
        ItemStack expected = production.plan().steps().get(0).produces().getFirst().item().copyWithCount(1);
        helper.assertTrue(info.holder().isPresent() && info.holder().get().crafting().isPresent()
                        && ItemStack.isSameItemSameComponents(info.holder().get().crafting().get(), expected),
                "The mat names the production step's first produced item " + expected + ", it is " + info);
        helper.succeed();
    }

    /**
     * The first-order cache: linking a chest changes the order's state from NO_STORAGE to NO_RECIPE, but within 20 ticks the kept
     * answer is returned; after 20 ticks the order is evaluated again. The cache is checked before {@code stateOf} runs, so a hit
     * cannot re-evaluate.
     */
    public static void builderFirstOrderCacheTtl(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, new BlockPos(2, 2, 0));
        WorkshopLinkGameTests.placeBoard(helper, new BlockPos(4, 2, 0));
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 0));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        BlockPos board = helper.absolutePos(new BlockPos(4, 2, 0));
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 1, 0, Optional.empty(), Optional.empty(), 0L, false);
        Workshops.of(level).update(workshop, found -> found.withOrders(List.of(order)));
        WorkshopInfoBuilder.forget(order.id());
        helper.assertTrue(firstState(helper, board) == OrderAccounting.State.NO_STORAGE, "Without storage links the order has no storage");
        golem.updateWorkplace(current -> current.withLinks(List.of(CraftingGameTests.link(helper, new BlockPos(2, 2, 0), ContainerRole.BOTH)))
                .markInitialized());
        helper.runAfterDelay(10, () -> helper.assertTrue(firstState(helper, board) == OrderAccounting.State.NO_STORAGE,
                "Within 20 ticks the kept answer is returned, not a re-evaluation"));
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(firstState(helper, board) == OrderAccounting.State.NO_RECIPE,
                    "After 20 ticks the order is evaluated again");
            helper.succeed();
        });
    }

    private static OrderAccounting.State firstState(GameTestHelper helper, BlockPos board) {
        return ((WorkshopInfo.OrderBoard) WorkshopInfoBuilder.of(helper.getLevel(), board,
                new Vec3(board.getX() + 0.5, board.getY() + 0.5, board.getZ() + 0.5)).orElseThrow())
                .first().orElseThrow().state();
    }

    private static void addOrder(ProductionStartGameTests.Scene scene, Order order) {
        Workshops.of(scene.level()).update(scene.id(), workshop -> {
            List<Order> orders = new ArrayList<>(workshop.orders());
            orders.add(order);
            return workshop.withOrders(orders);
        });
    }
}
