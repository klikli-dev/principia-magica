// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.GlyphTargeting;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.MarkerRow;
import com.klikli_dev.principiamagica.content.golem.workshop.PlacePicking;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSync;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.PickFeedback;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.network.messages.MessageOpenOrderBoard;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPlace;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPlaceResult;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests for choosing an order board's delivery and pickup chest in the world:
 * server validation, unchanged reach for ordinary board actions, pure aiming, marker row layout, highlights and codec round trips.
 */
public class WorkshopPlacePickGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(2, 2, 2);
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 2);
    private static final BlockPos UNLINKED_POS = new BlockPos(6, 2, 2);

    /**
     * Checks every server refusal and success condition for world picking, and verifies ordinary board actions do not accept afar reach.
     */
    public static void serverChecksAndOrdinaryReach(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(CHEST_POS, Blocks.CHEST.defaultBlockState());
        helper.setBlock(UNLINKED_POS, Blocks.CHEST.defaultBlockState());

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), ItemStack.EMPTY);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);

        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chest = helper.absolutePos(CHEST_POS);
        BlockPos unlinked = helper.absolutePos(UNLINKED_POS);

        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        UUID workshopId = WorkshopBoards.at(level, board).orElseThrow().id();
        BoardAccess atBoard = BoardAccess.atBoard(board);

        // Stand 20 blocks from the board: ordinary board action must refuse, world pick must succeed.
        Vec3 afar = Vec3.atCenterOf(board).add(20.0, 0.0, 0.0);
        owner.setPos(afar.x, afar.y, afar.z);
        stranger.setPos(afar.x, afar.y, afar.z);

        helper.assertTrue(WorkshopBoardActions.apply(owner, atBoard, WorkshopAction.delivery(Optional.of(chest)))
                == WorkshopBoardActions.Outcome.NO_BOARD, "Ordinary board action still refuses beyond 8 blocks");

        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(chest))
                == WorkshopBoardActions.Outcome.DONE, "Owner can set delivery chest from 20 blocks away");
        helper.assertTrue(Workshops.of(level).get(workshopId).orElseThrow().settings().delivery().equals(Optional.of(chest)),
                "Delivery chest is saved");

        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.PICKUP, Optional.of(chest))
                == WorkshopBoardActions.Outcome.DONE, "Owner can set pickup chest from 20 blocks away");
        helper.assertTrue(Workshops.of(level).get(workshopId).orElseThrow().settings().pickup().equals(Optional.of(chest)),
                "Pickup chest is saved");

        // Automatic clears the setting.
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.empty())
                == WorkshopBoardActions.Outcome.DONE, "Automatic delivery succeeds");
        helper.assertTrue(Workshops.of(level).get(workshopId).orElseThrow().settings().delivery().isEmpty(),
                "Delivery chest is cleared to automatic");
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.PICKUP, Optional.empty())
                == WorkshopBoardActions.Outcome.DONE, "Automatic pickup succeeds");
        helper.assertTrue(Workshops.of(level).get(workshopId).orElseThrow().settings().pickup().isEmpty(),
                "Pickup chest is cleared to same chest");

        // Not the owner.
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(stranger, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(chest))
                == WorkshopBoardActions.Outcome.NOT_OWNER, "Non-owner is refused");

        // Not linked.
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(unlinked))
                == WorkshopBoardActions.Outcome.BAD_TARGET, "Unlinked chest is refused");

        // Unloaded chunk.
        BlockPos farUnloaded = board.offset(4000, 0, 4000);
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(farUnloaded))
                == WorkshopBoardActions.Outcome.UNLOADED, "Unloaded container is refused");

        // Container out of GlyphTargeting reach while still within 64 blocks of the board.
        Vec3 nearBoardLimit = Vec3.atCenterOf(board).add(60.0, 0.0, 0.0);
        owner.setPos(nearBoardLimit.x, nearBoardLimit.y, nearBoardLimit.z);
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(chest))
                == WorkshopBoardActions.Outcome.REFUSED, "Container beyond GlyphTargeting reach is refused");

        // Too far from the board (>64 blocks).
        Vec3 beyondBoardLimit = Vec3.atCenterOf(board).add(66.0, 0.0, 0.0);
        owner.setPos(beyondBoardLimit.x, beyondBoardLimit.y, beyondBoardLimit.z);
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.empty())
                == WorkshopBoardActions.Outcome.NO_BOARD, "More than 64 blocks from board is refused");

        // Portable board: not carried refused, carried succeeds.
        owner.setPos(afar.x, afar.y, afar.z);
        BoardBinding binding = new BoardBinding(workshopId, GlobalPos.of(level.dimension(), board));
        BoardAccess carried = BoardAccess.carried(binding);
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, carried, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(chest))
                == WorkshopBoardActions.Outcome.NOT_CARRIED, "Without portable board in inventory, carried access is refused");

        ItemStack portable = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        portable.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), binding);
        owner.getInventory().setItem(0, portable);
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, carried, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(chest))
                == WorkshopBoardActions.Outcome.DONE, "With bound portable board carried, pick succeeds");

        // Board gone.
        level.setBlockAndUpdate(board, Blocks.AIR.defaultBlockState());
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.empty())
                == WorkshopBoardActions.Outcome.NO_BOARD, "Removed board is refused");
        helper.succeed();
    }

    /**
     * Pure aiming: picks nearest target, works through blocks (no occlusion), enforces MAX_RANGE, treats a double chest as one target,
     * and inflates the box slightly for far targets.
     */
    public static void pureAimingFunction(GameTestHelper helper) {
        BlockPos nearPos = new BlockPos(10, 10, 10);
        BlockPos farPos = new BlockPos(20, 10, 10);
        PlacePicking.Candidate near = new PlacePicking.Candidate(nearPos, PlacePicking.boxOf(nearPos, Optional.empty()));
        PlacePicking.Candidate far = new PlacePicking.Candidate(farPos, PlacePicking.boxOf(farPos, Optional.empty()));

        Vec3 eye = new Vec3(0.5, 10.5, 10.5);
        Vec3 end = eye.add(GlyphTargeting.MAX_RANGE, 0.0, 0.0);

        // Nearest first (also through blocks: no terrain check exists).
        Optional<PlacePicking.Hit> hit = PlacePicking.pick(eye, end, List.of(far, near));
        helper.assertTrue(hit.isPresent() && hit.get().candidate().pos().equals(nearPos), "Nearest candidate wins");

        // Range limit.
        BlockPos beyondPos = new BlockPos(60, 10, 10);
        PlacePicking.Candidate beyond = new PlacePicking.Candidate(beyondPos, PlacePicking.boxOf(beyondPos, Optional.empty()));
        helper.assertTrue(PlacePicking.pick(eye, eye.add(100.0, 0.0, 0.0), List.of(beyond)).isEmpty(),
                "Candidate beyond MAX_RANGE is not picked");

        // Slightly inflated box hits just outside 1x1x1.
        Vec3 slightlyHigh = new Vec3(0.5, 11.05, 10.5);
        helper.assertTrue(PlacePicking.pick(slightlyHigh, slightlyHigh.add(20.0, 0.0, 0.0), List.of(near)).isPresent(),
                "Inflated box catches near-miss rays");

        // Double chest is a single target covering both halves.
        BlockPos halfA = new BlockPos(10, 10, 10);
        BlockPos halfB = new BlockPos(10, 10, 11);
        AABB doubleBox = PlacePicking.boxOf(halfA, Optional.of(halfB));
        PlacePicking.Candidate doubleChest = new PlacePicking.Candidate(halfA, doubleBox);
        Vec3 aimAtHalfB = new Vec3(0.5, 10.5, 11.5);
        Optional<PlacePicking.Hit> doubleHit = PlacePicking.pick(aimAtHalfB, aimAtHalfB.add(20.0, 0.0, 0.0), List.of(doubleChest));
        helper.assertTrue(doubleHit.isPresent() && doubleHit.get().candidate().pos().equals(halfA),
                "Double chest responds to rays hitting either half as one target");
        helper.succeed();
    }

    /**
     * Pure floating symbol row layout: non-overlapping with exact 0.1 gap, centred, both on one chest, none when automatic, and expected bob height.
     */
    public static void markerRowLayout(GameTestHelper helper) {
        Vec3 centre = new Vec3(5.5, 10.9, 5.5);
        Vec3 right = new Vec3(1.0, 0.0, 0.0);

        helper.assertTrue(MarkerRow.positions(centre, right, 0).isEmpty(), "Automatic / zero symbols produce no positions");

        List<Vec3> one = MarkerRow.positions(centre, right, 1);
        helper.assertTrue(one.size() == 1 && one.get(0).distanceTo(centre) < 1.0E-6, "Single symbol sits at the centre");

        List<Vec3> two = MarkerRow.positions(centre, right, 2);
        helper.assertTrue(two.size() == 2, "Two symbols (both on one chest) produce two positions");
        helper.assertTrue(two.get(0).add(two.get(1)).scale(0.5).distanceTo(centre) < 1.0E-6, "Two symbols are centred");
        double gapTwo = two.get(1).x - two.get(0).x - MarkerRow.ICON_SIZE;
        helper.assertTrue(Math.abs(gapTwo - MarkerRow.GAP) < 1.0E-6, "Two symbols have exactly 0.1 block gap");

        List<Vec3> three = MarkerRow.positions(centre, right, 3);
        helper.assertTrue(three.size() == 3, "Role plus delivery plus pickup produce three positions");
        for (int i = 0; i < three.size() - 1; i++) {
            double gap = three.get(i + 1).x - three.get(i).x - MarkerRow.ICON_SIZE;
            helper.assertTrue(gap >= MarkerRow.GAP - 1.0E-6, "Adjacent symbols never overlap");
        }

        helper.assertTrue(Math.abs(MarkerRow.bobY(0.0) - MarkerRow.HEIGHT) < 1.0E-6, "Bob height matches base height at time 0");

        // Every role maps to one or more sprite icons, with BOTH showing supply + deposit side by side.
        helper.assertTrue(MarkerRow.roleIcons(ContainerRole.SUPPLY).equals(List.of(MarkerRow.RoleIcon.SUPPLY)), "SUPPLY maps to supply icon");
        helper.assertTrue(MarkerRow.roleIcons(ContainerRole.DEPOSIT).equals(List.of(MarkerRow.RoleIcon.DEPOSIT)), "DEPOSIT maps to deposit icon");
        helper.assertTrue(MarkerRow.roleIcons(ContainerRole.BOTH).equals(List.of(MarkerRow.RoleIcon.SUPPLY, MarkerRow.RoleIcon.DEPOSIT)),
                "BOTH maps to supply and deposit icons side by side");
        helper.assertTrue(MarkerRow.roleIcons(ContainerRole.SORTED).equals(List.of(MarkerRow.RoleIcon.SORTED)), "SORTED maps to sorted icon");
        helper.assertTrue(MarkerRow.roleIcons(ContainerRole.CATCH_ALL).equals(List.of(MarkerRow.RoleIcon.CATCH_ALL)), "CATCH_ALL maps to catch-all icon");
        helper.assertTrue(MarkerRow.roleIcons(ContainerRole.INTAKE).equals(List.of(MarkerRow.RoleIcon.INTAKE)), "INTAKE maps to intake icon");

        for (ContainerRole role : ContainerRole.values()) {
            List<MarkerRow.RoleIcon> icons = MarkerRow.roleIcons(role);
            helper.assertTrue(!icons.isEmpty(), "Role " + role + " has at least one sprite icon");
            int expectedBase = role == ContainerRole.BOTH ? 2 : 1;
            helper.assertTrue(MarkerRow.slotCount(role, false, false) == expectedBase, "Slot count for " + role + " alone");
            helper.assertTrue(MarkerRow.slotCount(role, true, false) == expectedBase + 1, "Slot count for " + role + " with delivery");
            helper.assertTrue(MarkerRow.slotCount(role, false, true) == expectedBase + 1, "Slot count for " + role + " with pickup");
            helper.assertTrue(MarkerRow.slotCount(role, true, true) == expectedBase + 2, "Slot count for " + role + " with delivery and pickup");
        }

        List<Vec3> four = MarkerRow.positions(centre, right, MarkerRow.slotCount(ContainerRole.BOTH, true, true));
        helper.assertTrue(four.size() == 4, "BOTH plus delivery plus pickup produce four positions");
        helper.assertTrue(four.get(0).add(four.get(3)).scale(0.5).distanceTo(centre) < 1.0E-6, "Four symbols are centred");
        for (int i = 0; i < four.size() - 1; i++) {
            double gap = four.get(i + 1).x - four.get(i).x - MarkerRow.ICON_SIZE;
            helper.assertTrue(gap >= MarkerRow.GAP - 1.0E-6, "Four adjacent symbols never overlap");
        }

        for (MarkerRow.RoleIcon icon : MarkerRow.RoleIcon.values()) {
            String path = "assets/" + icon.texture().getNamespace() + "/" + icon.texture().getPath();
            helper.assertTrue(MarkerRow.class.getClassLoader().getResource(path) != null, "Sprite texture exists for " + icon + ": " + path);
        }

        helper.succeed();
    }

    /**
     * Highlights carry delivery and pickup places and are cleared or hidden in another dimension.
     */
    public static void highlightsCarryPlaces(GameTestHelper helper) {
        BlockPos board = new BlockPos(1, 2, 3);
        BlockPos delivery = new BlockPos(4, 2, 3);
        BlockPos pickup = new BlockPos(5, 2, 3);
        GlobalPos globalBoard = GlobalPos.of(Level.OVERWORLD, board);

        Workshop workshop = Workshop.empty(UUID.randomUUID()).withBoard(Optional.of(globalBoard));
        workshop = workshop.withSettings(workshop.settings().withDelivery(Optional.of(delivery)).withPickup(Optional.of(pickup)));
        MessageWorkshopHighlights msg = WorkshopSelection.highlight(workshop);
        helper.assertTrue(msg.delivery().equals(Optional.of(delivery)), "Highlight message carries delivery chest");
        helper.assertTrue(msg.pickup().equals(Optional.of(pickup)), "Highlight message carries pickup chest");

        WorkshopHighlights.receive(msg.board(), msg.parts(), msg.faces(), msg.delivery(), msg.pickup(), msg.links(), msg.members());
        helper.assertTrue(WorkshopHighlights.delivery(Level.OVERWORLD).equals(Optional.of(delivery)), "Client reads delivery in board dimension");
        helper.assertTrue(WorkshopHighlights.pickup(Level.OVERWORLD).equals(Optional.of(pickup)), "Client reads pickup in board dimension");
        helper.assertTrue(WorkshopHighlights.delivery(Level.NETHER).isEmpty(), "Client hides delivery in another dimension");
        helper.assertTrue(WorkshopHighlights.pickup(Level.NETHER).isEmpty(), "Client hides pickup in another dimension");

        WorkshopHighlights.clear();
        helper.assertTrue(WorkshopHighlights.delivery(Level.OVERWORLD).isEmpty(), "Clear removes delivery");
        helper.assertTrue(WorkshopHighlights.pickup(Level.OVERWORLD).isEmpty(), "Clear removes pickup");
        helper.succeed();
    }

    /**
     * StreamCodec round trips for BoardAccess, MessageWorkshopPlace, MessageOpenOrderBoard and MessageWorkshopHighlights.
     */
    public static void codecRoundTrips(GameTestHelper helper) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        BlockPos board = new BlockPos(12, 64, -8);
        BlockPos chest = new BlockPos(15, 64, -5);
        BoardBinding binding = new BoardBinding(UUID.randomUUID(), GlobalPos.of(Level.OVERWORLD, board));

        BoardAccess atBoard = BoardAccess.atBoard(board);
        BoardAccess.STREAM_CODEC.encode(buf, atBoard);
        helper.assertTrue(BoardAccess.STREAM_CODEC.decode(buf).equals(atBoard), "BoardAccess AT_BOARD round trips");

        BoardAccess carried = BoardAccess.carried(binding);
        BoardAccess.STREAM_CODEC.encode(buf, carried);
        helper.assertTrue(BoardAccess.STREAM_CODEC.decode(buf).equals(carried), "BoardAccess CARRIED round trips");

        MessageWorkshopPlace placeMsg = new MessageWorkshopPlace(carried, WorkshopBoardActions.PlaceKind.PICKUP, Optional.of(chest));
        MessageWorkshopPlace.STREAM_CODEC.encode(buf, placeMsg);
        helper.assertTrue(MessageWorkshopPlace.STREAM_CODEC.decode(buf).equals(placeMsg), "MessageWorkshopPlace round trips");

        MessageWorkshopPlace clearMsg = new MessageWorkshopPlace(atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.empty());
        MessageWorkshopPlace.STREAM_CODEC.encode(buf, clearMsg);
        helper.assertTrue(MessageWorkshopPlace.STREAM_CODEC.decode(buf).equals(clearMsg), "MessageWorkshopPlace automatic round trips");

        MessageOpenOrderBoard openMsg = new MessageOpenOrderBoard(carried);
        MessageOpenOrderBoard.STREAM_CODEC.encode(buf, openMsg);
        helper.assertTrue(MessageOpenOrderBoard.STREAM_CODEC.decode(buf).equals(openMsg), "MessageOpenOrderBoard round trips");

        MessageWorkshopHighlights hlMsg = new MessageWorkshopHighlights(
                Optional.of(GlobalPos.of(Level.OVERWORLD, board)),
                List.of(chest),
                List.of(new MessageWorkshopHighlights.Face(chest, Direction.NORTH, MachineSide.INPUT)),
                Optional.of(chest),
                Optional.of(board),
                List.of(),
                List.of(UUID.randomUUID()));
        MessageWorkshopHighlights.STREAM_CODEC.encode(buf, hlMsg);
        helper.assertTrue(MessageWorkshopHighlights.STREAM_CODEC.decode(buf).equals(hlMsg), "MessageWorkshopHighlights round trips");

        MessageWorkshopPlaceResult resultMsg = new MessageWorkshopPlaceResult(WorkshopBoardActions.Outcome.BAD_TARGET);
        MessageWorkshopPlaceResult.STREAM_CODEC.encode(buf, resultMsg);
        helper.assertTrue(MessageWorkshopPlaceResult.STREAM_CODEC.decode(buf).equals(resultMsg), "MessageWorkshopPlaceResult round trips");

        buf.release();
        helper.succeed();
    }

    /**
     * Pure decision logic for the server's answer to a world pick: sound/overlay/board refusal/deferred refusal/late answer.
     */
    public static void pickFeedbackDecisions(GameTestHelper helper) {
        Component summary = Component.literal("Deliver to: Chest, 24 m");
        PickFeedback.Pending reopen = new PickFeedback.Pending(Level.OVERWORLD, true, 100L, summary);
        PickFeedback.Pending staysClosed = new PickFeedback.Pending(Level.OVERWORLD, false, 100L, summary);

        // Accepted, board already open (answer after screen opens): sound, no overlay, no refusal.
        PickFeedback.Action a1 = PickFeedback.resolve(reopen, WorkshopBoardActions.Outcome.DONE, Level.OVERWORLD, 105L, true);
        helper.assertTrue(a1.playSound() && a1.overlay().isEmpty() && a1.boardRefusal().isEmpty() && a1.deferBoardRefusal().isEmpty(),
                "Accepted with board open plays sound only");

        // Accepted, board will reopen, answer arrives before screen opens: sound, no overlay.
        PickFeedback.Action a2 = PickFeedback.resolve(reopen, WorkshopBoardActions.Outcome.DONE, Level.OVERWORLD, 105L, false);
        helper.assertTrue(a2.playSound() && a2.overlay().isEmpty() && a2.boardRefusal().isEmpty() && a2.deferBoardRefusal().isEmpty(),
                "Accepted expecting reopen plays sound without overlay");

        // Accepted, board stays closed: sound and success summary overlay.
        PickFeedback.Action a3 = PickFeedback.resolve(staysClosed, WorkshopBoardActions.Outcome.DONE, Level.OVERWORLD, 105L, false);
        helper.assertTrue(a3.playSound() && a3.overlay().equals(Optional.of(summary)),
                "Accepted while staying closed plays sound and shows summary overlay");

        // Refused, board already open: board refusal, no sound, no overlay.
        PickFeedback.Action r1 = PickFeedback.resolve(reopen, WorkshopBoardActions.Outcome.NOT_OWNER, Level.OVERWORLD, 105L, true);
        helper.assertTrue(!r1.playSound() && r1.overlay().isEmpty()
                && r1.boardRefusal().equals(Optional.of(WorkshopBoardActions.Outcome.NOT_OWNER)),
                "Refused with board open shows refusal on the board");

        // Refused, answer arrives before reopened board opens: deferred board refusal, no sound, no overlay.
        PickFeedback.Action r2 = PickFeedback.resolve(reopen, WorkshopBoardActions.Outcome.BAD_TARGET, Level.OVERWORLD, 105L, false);
        helper.assertTrue(!r2.playSound() && r2.overlay().isEmpty()
                && r2.deferBoardRefusal().equals(Optional.of(WorkshopBoardActions.Outcome.BAD_TARGET)),
                "Refused before reopen defers refusal for the board screen");

        // Refused, board stays closed: overlay with existing gui...board.refused.* text, no sound.
        PickFeedback.Action r3 = PickFeedback.resolve(staysClosed, WorkshopBoardActions.Outcome.NO_BOARD, Level.OVERWORLD, 105L, false);
        helper.assertTrue(!r3.playSound() && r3.overlay().equals(Optional.of(PickFeedback.refusalComponent(WorkshopBoardActions.Outcome.NO_BOARD)))
                && r3.boardRefusal().isEmpty() && r3.deferBoardRefusal().isEmpty(),
                "Refused while staying closed shows existing refusal overlay");

        // Late/expired answer: ignored.
        PickFeedback.Action late = PickFeedback.resolve(reopen, WorkshopBoardActions.Outcome.DONE, Level.OVERWORLD,
                100L + PickFeedback.EXPIRE_TICKS + 1L, false);
        helper.assertTrue(!late.playSound() && late.overlay().isEmpty() && late.boardRefusal().isEmpty() && late.deferBoardRefusal().isEmpty(),
                "Late answer is ignored");

        // Wrong dimension or no pending: ignored.
        PickFeedback.Action wrongDim = PickFeedback.resolve(reopen, WorkshopBoardActions.Outcome.DONE, Level.NETHER, 105L, false);
        PickFeedback.Action noPending = PickFeedback.resolve(null, WorkshopBoardActions.Outcome.NOT_OWNER, Level.OVERWORLD, 105L, false);
        helper.assertTrue(!wrongDim.playSound() && wrongDim.overlay().isEmpty() && !noPending.playSound() && noPending.overlay().isEmpty(),
                "Wrong dimension and absent pending pick are ignored");

        helper.succeed();
    }

    /**
     * Double chest halves match as the same container both purely and in a real level.
     */
    public static void doubleChestSameContainer(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos b = new BlockPos(2, 2, 1);
        BlockPos c = new BlockPos(5, 2, 1);

        helper.assertTrue(PlacePicking.sameContainer(a, Optional.of(b), b, Optional.of(a)), "Opposite halves match");
        helper.assertTrue(PlacePicking.sameContainer(a, Optional.of(b), b, Optional.empty()), "Half matches known double");
        helper.assertTrue(!PlacePicking.sameContainer(a, Optional.of(b), c, Optional.empty()), "Unrelated chest does not match");

        StorageGameTests.buildFloor(helper);
        BlockPos leftRel = new BlockPos(2, 2, 2);
        BlockPos rightRel = new BlockPos(3, 2, 2);
        helper.setBlock(leftRel, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(rightRel, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        BlockPos left = helper.absolutePos(leftRel);
        BlockPos right = helper.absolutePos(rightRel);
        helper.assertTrue(PlacePicking.sameContainer(helper.getLevel(), left, right), "World double chest halves match");
        helper.assertTrue(!PlacePicking.sameContainer(helper.getLevel(), left, helper.absolutePos(new BlockPos(5, 2, 2))),
                "World unrelated block does not match double chest");
        helper.succeed();
    }

    /**
     * The whole-container box of a double chest spans both halves, so a link outline and its symbol row centre over the chest, not one half.
     */
    public static void doubleChestContainerBox(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos leftRel = new BlockPos(2, 2, 2);
        BlockPos rightRel = new BlockPos(3, 2, 2);
        helper.setBlock(leftRel, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(rightRel, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        BlockPos left = helper.absolutePos(leftRel);
        AABB box = PlacePicking.containerBox(helper.getLevel(), left);
        helper.assertTrue(box.minX == left.getX() && box.maxX == left.getX() + 2.0
                        && box.minZ == left.getZ() && box.maxZ == left.getZ() + 1.0,
                "The box spans both halves, it is " + box);
        helper.assertTrue(box.getCenter().x == left.getX() + 1.0 && box.getCenter().z == left.getZ() + 0.5,
                "The box centre sits over both halves, it is " + box.getCenter());
        helper.succeed();
    }

    /**
     * A far, unloaded board position is refused without loading its chunk, while a board within normal reach still opens.
     */
    public static void farUnloadedBoardStaysUnloaded(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerPlayer player = MockPlayers.serverPlayer(helper);

        BlockPos board = helper.absolutePos(BOARD_POS);
        Vec3 near = Vec3.atCenterOf(board).add(2.0, 0.0, 0.0);
        player.setPos(near.x, near.y, near.z);
        helper.assertTrue(BoardAccess.atBoard(board).refusal(player).isEmpty(),
                "A board within normal reach is accepted");

        BlockPos farBoard = board.offset(4000, 0, 4000);
        helper.assertTrue(!level.hasChunkAt(farBoard), "Far board chunk starts unloaded");
        BoardAccess farAccess = BoardAccess.atBoard(farBoard);
        helper.assertTrue(farAccess.refusal(player).equals(Optional.of(WorkshopBoardActions.Outcome.NO_BOARD)),
                "Far unloaded board position is refused");
        helper.assertTrue(farAccess.workshop(level).isEmpty(),
                "Far unloaded board workshop lookup is empty");
        helper.assertTrue(!level.hasChunkAt(farBoard),
                "Checking refusal and workshop on a far unloaded board never loads its chunk");
        helper.succeed();
    }

    /**
     * Client timestamp freshness check rejects both expired requests and timestamps from an older world with a larger game time.
     */
    public static void requestFreshnessChecks(GameTestHelper helper) {
        helper.assertTrue(PickFeedback.isFresh(100L, 100L, PickFeedback.EXPIRE_TICKS), "Same tick is fresh");
        helper.assertTrue(PickFeedback.isFresh(100L + PickFeedback.EXPIRE_TICKS, 100L, PickFeedback.EXPIRE_TICKS),
                "Boundary tick is fresh");
        helper.assertTrue(!PickFeedback.isFresh(100L + PickFeedback.EXPIRE_TICKS + 1L, 100L, PickFeedback.EXPIRE_TICKS),
                "Past expiry is stale");
        helper.assertTrue(!PickFeedback.isFresh(50L, 100L, PickFeedback.EXPIRE_TICKS),
                "Younger world time (future timestamp) is rejected");
        helper.assertTrue(!PickFeedback.isFresh(0L, 1L, PickFeedback.EXPIRE_TICKS),
                "World time zero against non-zero timestamp is rejected");
        helper.succeed();
    }

    /**
     * Setting and then clearing the delivery chest via world pick immediately invalidates the snapshot on the same tick.
     */
    public static void clearByWorldPickUpdatesSnapshot(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(CHEST_POS, Blocks.CHEST.defaultBlockState());

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), ItemStack.EMPTY);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chest = helper.absolutePos(CHEST_POS);

        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        UUID workshopId = WorkshopBoards.at(level, board).orElseThrow().id();
        BoardAccess atBoard = BoardAccess.atBoard(board);
        Vec3 stand = Vec3.atCenterOf(board).add(2.0, 0.0, 0.0);
        owner.setPos(stand.x, stand.y, stand.z);

        BoardSync sync = new BoardSync();
        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(chest))
                == WorkshopBoardActions.Outcome.DONE, "Setting delivery via world pick succeeds");
        Workshop afterSet = Workshops.of(level).get(workshopId).orElseThrow();
        BoardSnapshots.Built setSnap = BoardSnapshots.current(level, afterSet);
        helper.assertTrue(setSnap.snapshot().settings().delivery().equals(Optional.of(chest)),
                "Snapshot after setting contains delivery chest");
        helper.assertTrue(sync.update(setSnap.encoded(), true), "Sync sees set snapshot");

        helper.assertTrue(WorkshopBoardActions.setPlaceFromWorld(owner, atBoard, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.empty())
                == WorkshopBoardActions.Outcome.DONE, "Clearing delivery via world pick succeeds");
        Workshop afterClear = Workshops.of(level).get(workshopId).orElseThrow();
        BoardSnapshots.Built clearSnap = BoardSnapshots.current(level, afterClear);
        helper.assertTrue(clearSnap.snapshot().settings().delivery().isEmpty(),
                "Snapshot after clearing on the same tick is automatic");
        helper.assertTrue(sync.update(clearSnap.encoded(), true), "Sync sees cleared snapshot as changed");
        helper.succeed();
    }

    /**
     * Pure update of the client's cached snapshot when MessageWorkshopPlaceResult says DONE for the same board.
     */
    public static void applyAcceptedPlaceUpdatesSnapshot(GameTestHelper helper) {
        GlobalPos boardA = GlobalPos.of(Level.OVERWORLD, new BlockPos(10, 64, 10));
        GlobalPos boardB = GlobalPos.of(Level.OVERWORLD, new BlockPos(20, 64, 20));
        BlockPos chestA = new BlockPos(12, 64, 10);
        BlockPos chestB = new BlockPos(14, 64, 10);
        Component summary = Component.literal("ok");

        WorkshopSnapshot.Settings baseSettings = new WorkshopSnapshot.Settings(Optional.of(chestA), true, List.of(), Optional.empty());
        WorkshopSnapshot.Info info = new WorkshopSnapshot.Info(List.of(), new WorkshopSnapshot.PartCounts(0, 0, 0, 0),
                1, true, List.of(), 0, false, -1L);
        WorkshopSnapshot base = new WorkshopSnapshot(baseSettings, info, List.of(), List.of(), 0, 0, List.of());

        // Delivery set.
        PickFeedback.Pending setDelivery = new PickFeedback.Pending(Level.OVERWORLD, true, 10L, summary,
                boardA, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.of(chestB));
        WorkshopSnapshot afterSet = PickFeedback.applyAcceptedPlace(Optional.of(base), Optional.of(boardA),
                setDelivery, WorkshopBoardActions.Outcome.DONE).orElseThrow();
        helper.assertTrue(afterSet.settings().delivery().equals(Optional.of(chestB)), "Delivery chest is set");
        helper.assertTrue(afterSet.settings().pickup().isEmpty(), "Pickup chest is untouched");

        // Delivery cleared.
        PickFeedback.Pending clearDelivery = new PickFeedback.Pending(Level.OVERWORLD, true, 10L, summary,
                boardA, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.empty());
        WorkshopSnapshot afterClear = PickFeedback.applyAcceptedPlace(Optional.of(afterSet), Optional.of(boardA),
                clearDelivery, WorkshopBoardActions.Outcome.DONE).orElseThrow();
        helper.assertTrue(afterClear.settings().delivery().isEmpty(), "Delivery chest is cleared to automatic");

        // Pickup set.
        PickFeedback.Pending setPickup = new PickFeedback.Pending(Level.OVERWORLD, true, 10L, summary,
                boardA, WorkshopBoardActions.PlaceKind.PICKUP, Optional.of(chestA));
        WorkshopSnapshot afterPickup = PickFeedback.applyAcceptedPlace(Optional.of(afterClear), Optional.of(boardA),
                setPickup, WorkshopBoardActions.Outcome.DONE).orElseThrow();
        helper.assertTrue(afterPickup.settings().pickup().equals(Optional.of(chestA)), "Pickup chest is set");
        helper.assertTrue(afterPickup.settings().delivery().isEmpty(), "Delivery chest remains automatic");

        // Refused changes nothing.
        WorkshopSnapshot afterRefused = PickFeedback.applyAcceptedPlace(Optional.of(base), Optional.of(boardA),
                clearDelivery, WorkshopBoardActions.Outcome.NOT_OWNER).orElseThrow();
        helper.assertTrue(afterRefused.settings().delivery().equals(Optional.of(chestA)), "Refused outcome changes nothing");

        // Other board changes nothing.
        WorkshopSnapshot afterOtherBoard = PickFeedback.applyAcceptedPlace(Optional.of(base), Optional.of(boardB),
                clearDelivery, WorkshopBoardActions.Outcome.DONE).orElseThrow();
        helper.assertTrue(afterOtherBoard.settings().delivery().equals(Optional.of(chestA)), "Different board snapshot changes nothing");

        helper.succeed();
    }
}
