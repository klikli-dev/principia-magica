// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedMembership;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorageActions;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.ConnectResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.LinkResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.RestoreOutcome;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.SavedBoardLinks;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests for PRINCIPIA-80: order board owns storage, crafting golems join individually and discard own links,
 * board container link editing, broken board link preservation with one-time restore tokens, pickup/re-place,
 * and legacy workshop migration.
 */
public final class BoardStorageGameTests {

    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CHEST_A = new BlockPos(2, 2, 0);
    private static final BlockPos CHEST_B = new BlockPos(2, 2, 2);
    private static final BlockPos MAT_POS = new BlockPos(3, 2, 2);
    private static final BlockPos FURNACE_POS = new BlockPos(5, 2, 2);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 2);

    private BoardStorageGameTests() {
    }

    /**
     * Joining a board discards the golem's own container links and workstation link, clears amount/unlimited
     * and releases any outstanding own machine batch (its items stay in the machine), returns CONNECTED_DISCARDED,
     * and keeps carried pouch items.
     */
    public static void joinDiscardsLinksAndKeepsItems(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        StorageGameTests.chest(helper, CHEST_B);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get().defaultBlockState());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE.defaultBlockState());

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        BlockPos chestB = helper.absolutePos(CHEST_B);
        BlockPos mat = helper.absolutePos(MAT_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);

        List<ContainerLink> ownLinks = List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.SUPPLY));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, ownLinks, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        golem.setWorkstation(mat);
        golem.setCraftTarget(16, true);
        golem.getPouch().insert(new ItemStack(Items.COAL, 5));

        MachineRecipe smeltIron = new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty());
        MachineBatch ownBatch = new MachineBatch(golem.getUUID(), GlobalPos.of(level.dimension(), furnace),
                new CraftPurpose.Self(chestA), smeltIron, 2, 0, 0L, 0L, 2);
        golem.setOwnBatch(ownBatch);

        Workshop boardWorkshop = WorkshopBoards.open(level, board).withOwner(Optional.of(owner.getUUID()))
                .withLinks(List.of(new ContainerLink(chestB, Direction.UP, ContainerRole.BOTH)));
        Workshops.of(level).put(boardWorkshop);

        ConnectResult result = WorkshopBoards.connect(owner, level, board, golem);
        helper.assertTrue(result == ConnectResult.CONNECTED_DISCARDED, "Expected CONNECTED_DISCARDED, got " + result);
        helper.assertTrue(golem.workshop().equals(Optional.of(boardWorkshop.id())), "Golem joined the board workshop");
        helper.assertTrue(golem.getWorkstation() == null, "Own workstation link is discarded");
        helper.assertTrue(golem.getCraftAmount() == 0 && !golem.isCraftUnlimited(), "Amount and unlimited are cleared");
        helper.assertTrue(golem.getOwnBatch() == null, "Outstanding machine batch is released, its items stay in the machine");
        helper.assertTrue(golem.getPouch().count(stack -> stack.is(Items.COAL)) == 5, "Carried pouch items are kept");

        List<ContainerLink> boardLinks = Workshops.of(level).links(boardWorkshop.id());
        helper.assertTrue(boardLinks.size() == 1 && boardLinks.getFirst().pos().equals(chestB),
                "Own links are NOT merged into the board");
        helper.assertTrue(golem.getWorkplace(level).orElseThrow().links().equals(boardLinks),
                "Board golem sees only the board's links");
        helper.succeed();
    }

    /**
     * Leaving a board leaves the golem with no chests while keeping its carried pouch items.
     */
    public static void leaveHasNoChestsAndKeepsCarried(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        golem.getPouch().insert(new ItemStack(Items.STICK, 7));

        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == ConnectResult.CONNECTED, "Golem joins cleanly");
        UUID workshopId = golem.workshop().orElseThrow();
        Workshops.of(level).setLinks(workshopId, List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)));

        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == ConnectResult.DISCONNECTED, "Golem leaves the board");
        helper.assertTrue(golem.workshop().isEmpty(), "Golem no longer belongs to a workshop");
        helper.assertTrue(golem.getWorkplace(level).orElseThrow().links().isEmpty(), "Golem has no chests after leaving");
        helper.assertTrue(golem.getPouch().count(stack -> stack.is(Items.STICK)) == 7, "Carried pouch items are preserved");
        helper.succeed();
    }

    /**
     * With a board selected on the Stylus, clicking a container cycles and removes its link on the workshop.
     * With a board golem selected, editing a container link edits the board's links.
     */
    public static void boardAndGolemEditWorkshopLinks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopBoards.connect(owner, level, board, golem);
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();

        // Edit via board selection
        WorkshopBoards.ContainerToggleOutcome first = WorkshopBoards.toggleContainer(owner, level, workshop, chestA, Direction.UP, false);
        helper.assertTrue(first.result() == LinkResult.SET && first.role() == ContainerRole.BOTH, "First click sets BOTH");
        WorkshopBoards.ContainerToggleOutcome second = WorkshopBoards.toggleContainer(owner, level,
                Workshops.of(level).get(workshop.id()).orElseThrow(), chestA, Direction.UP, false);
        helper.assertTrue(second.result() == LinkResult.SET && second.role() == ContainerRole.SUPPLY, "Second click sets SUPPLY");
        WorkshopBoards.ContainerToggleOutcome third = WorkshopBoards.toggleContainer(owner, level,
                Workshops.of(level).get(workshop.id()).orElseThrow(), chestA, Direction.UP, false);
        helper.assertTrue(third.result() == LinkResult.SET && third.role() == ContainerRole.DEPOSIT, "Third click sets DEPOSIT");

        // Edit via board golem updates the workshop itself
        helper.assertTrue(golem.getWorkplace(level).orElseThrow().links().getFirst().role() == ContainerRole.DEPOSIT,
                "Golem reads the workshop's updated role");
        golem.updateWorkplace(current -> current.withLinks(List.of()));
        helper.assertTrue(Workshops.of(level).links(workshop.id()).isEmpty(),
                "Editing through a board golem updates the workshop's links");

        // Sneak-remove via board selection
        WorkshopBoards.toggleContainer(owner, level, Workshops.of(level).get(workshop.id()).orElseThrow(), chestA, Direction.UP, false);
        WorkshopBoards.ContainerToggleOutcome removed = WorkshopBoards.toggleContainer(owner, level,
                Workshops.of(level).get(workshop.id()).orElseThrow(), chestA, Direction.UP, true);
        helper.assertTrue(removed.result() == LinkResult.REMOVED, "Remove unlinks the container from the board");
        helper.assertTrue(Workshops.of(level).links(workshop.id()).isEmpty(), "Workshop links are empty after removal");
        helper.succeed();
    }

    /**
     * Breaking a board drops an item with saved links, parts (mat, machine with side marks, shelf), and settings.
     * Placing it restores valid links for the original owner, rejects a second copy (same token), and rejects another owner.
     */
    public static void boardBreakAndRestoreLinks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        StorageGameTests.chest(helper, CHEST_B);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get().defaultBlockState());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE.defaultBlockState());
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        BlockPos chestB = helper.absolutePos(CHEST_B);
        BlockPos mat = helper.absolutePos(MAT_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        BlockPos shelf = helper.absolutePos(SHELF_POS);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        WorkshopBoards.connect(owner, level, board, golem);
        UUID workshopId = golem.workshop().orElseThrow();

        Machine machine = new Machine(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                Map.of(Direction.UP, MachineSide.INPUT, Direction.DOWN, MachineSide.OUTPUT));
        Workshop setup = Workshops.of(level).get(workshopId).orElseThrow()
                .withLinks(List.of(
                        new ContainerLink(chestA, Direction.UP, ContainerRole.SUPPLY),
                        new ContainerLink(chestB, Direction.UP, ContainerRole.DEPOSIT)))
                .withParts(List.of(
                        new WorkshopPart(mat, PartKind.MAT),
                        new WorkshopPart(furnace, PartKind.MACHINE, Optional.of(machine)),
                        new WorkshopPart(shelf, PartKind.SHELF)))
                .withSettings(WorkshopSettings.DEFAULT.withDelivery(Optional.of(chestB)).withOrdersFirst(false));
        Workshops.of(level).put(setup);

        // Break board and capture dropped item
        level.destroyBlock(board, true);
        helper.assertTrue(Workshops.of(level).get(workshopId).isEmpty(), "Workshop is dissolved on break");
        helper.assertTrue(golem.workshop().isEmpty(), "Golem loses workshop on break");
        helper.assertTrue(golem.getWorkplace(level).orElseThrow().links().isEmpty(), "Golem has no chests on break");

        ItemStack dropped = ItemStack.EMPTY;
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(board).inflate(3))) {
            if (entity.getItem().is(ItemRegistry.ORDER_BOARD.get())) {
                dropped = entity.getItem().copy();
                break;
            }
        }
        helper.assertTrue(!dropped.isEmpty(), "Breaking board drops the board item");
        SavedBoardLinks saved = dropped.get(DataComponentRegistry.ORDER_BOARD_LINKS.get());
        helper.assertTrue(saved != null && saved.links().size() == 2 && saved.parts().size() == 3,
                "Dropped item remembers containers and parts");

        // Save/reload round-trip of SavedBoardLinks
        Tag encoded = SavedBoardLinks.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        SavedBoardLinks decoded = SavedBoardLinks.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        helper.assertTrue(decoded.equals(saved), "SavedBoardLinks survives codec round-trip");

        // Other owner gets rejected
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopBoards.RestoreResult wrongOwner = WorkshopBoards.restore(stranger, level, board, saved);
        helper.assertTrue(wrongOwner.outcome() == RestoreOutcome.NOT_OWNER, "Another owner cannot restore links");

        // Replace chestB with stone so restoration is partial (4 restored, 1 skipped)
        helper.setBlock(CHEST_B, Blocks.STONE.defaultBlockState());
        WorkshopBoards.RestoreResult restored = WorkshopBoards.restore(owner, level, board, saved);
        helper.assertTrue(restored.outcome() == RestoreOutcome.RESTORED, "Original owner restores links");
        helper.assertTrue(restored.restored() == 4 && restored.skipped() == 1,
                "Expected 4 restored and 1 skipped, got " + restored);

        Workshop after = WorkshopBoards.at(level, board).orElseThrow();
        helper.assertTrue(after.links().size() == 1 && after.links().getFirst().pos().equals(chestA), "Valid chest link restored");
        helper.assertTrue(after.parts().size() == 3, "All valid parts restored");
        helper.assertTrue(after.partAt(furnace).flatMap(WorkshopPart::machine).orElseThrow().sideOf(Direction.UP) == MachineSide.INPUT,
                "Machine side marks restored");
        helper.assertTrue(after.settings().delivery().isEmpty(), "Invalid delivery chest cleared from settings");
        helper.assertTrue(!after.settings().ordersFirst(), "Other settings preserved");
        helper.assertTrue(after.members().isEmpty(), "Golems must be linked again");

        // Duplicated creative item (same token) must not restore twice
        BlockPos board2 = helper.absolutePos(new BlockPos(4, 2, 6));
        helper.setBlock(new BlockPos(4, 2, 6), BlockRegistry.ORDER_BOARD.get().defaultBlockState());
        WorkshopBoards.RestoreResult duplicate = WorkshopBoards.restore(owner, level, board2, saved);
        helper.assertTrue(duplicate.outcome() == RestoreOutcome.ALREADY_USED, "Duplicated board item cannot restore links twice");
        helper.succeed();
    }

    /**
     * Picking up a board golem and placing it back rejoins the workshop if it still exists.
     * If the board was broken meanwhile, the placed golem has no chests.
     */
    public static void pickupAndReplaceBoardGolem(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopBoards.connect(owner, level, board, golem);
        UUID workshopId = golem.workshop().orElseThrow();
        Workshops.of(level).setLinks(workshopId, List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)));

        helper.assertTrue(StylusItem.pickUp(owner, golem), "Owner picks up board golem");
        ItemStack item = ItemStack.EMPTY;
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            ItemStack candidate = owner.getInventory().getItem(i);
            if (candidate.is(ItemRegistry.GOLEM.get())) {
                item = candidate;
                break;
            }
        }
        helper.assertTrue(!item.isEmpty(), "Picked-up golem item is in inventory");
        helper.assertTrue(item.has(DataComponentRegistry.GOLEM_WORKSHOP.get()), "Golem item carries workshop membership");

        // Place back while workshop exists
        ItemStack copyForBroken = item.copy();
        owner.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 0));
        item.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
        List<GolemEntity> placed = level.getEntitiesOfClass(GolemEntity.class, new AABB(floor.above()).inflate(1));
        helper.assertTrue(placed.size() == 1 && placed.getFirst().workshop().equals(Optional.of(workshopId)),
                "Placed golem rejoined its workshop");

        // Now break the board and place the saved golem copy: it must have NO chests
        WorkshopBoards.dissolve(level, workshopId);
        owner.setItemInHand(InteractionHand.MAIN_HAND, copyForBroken);
        BlockPos floor2 = helper.absolutePos(new BlockPos(1, 1, 2));
        copyForBroken.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor2), Direction.UP, floor2, false)));
        List<GolemEntity> placedAfter = level.getEntitiesOfClass(GolemEntity.class, new AABB(floor2.above()).inflate(1));
        helper.assertTrue(placedAfter.size() == 1 && placedAfter.getFirst().workshop().isEmpty(),
                "Placed golem has no workshop after board break");
        helper.assertTrue(placedAfter.getFirst().getWorkplace(level).orElseThrow().links().isEmpty(),
                "Placed golem has no chests after board break");
        helper.succeed();
    }

    /**
     * Legacy world migration: a workshop saved with a legacy storage UUID adopts its container links and members on migration.
     */
    public static void legacyWorkshopMigratesLinks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        ServerLevel level = helper.getLevel();
        BlockPos chestA = helper.absolutePos(CHEST_A);

        UUID legacyStorage = UUID.randomUUID();
        UUID workshopId = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        List<ContainerLink> links = List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.SUPPLY));
        SharedStorages.of(level).create(legacyStorage, level.dimension(), links, member);
        Workshops.of(level).put(Workshop.empty(workshopId)
                .withBoard(Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(BOARD_POS))))
                .withStorage(Optional.of(legacyStorage)));

        Workshops.of(level).migrateLegacyStorages(level);
        Workshop migrated = Workshops.of(level).get(workshopId).orElseThrow();
        helper.assertTrue(migrated.links().equals(links), "Legacy links migrated onto workshop");
        helper.assertTrue(migrated.members().equals(List.of(member)), "Legacy members migrated onto workshop");

        SharedStorages.of(level).dissolve(legacyStorage);
        Workshops.of(level).remove(workshopId);
        helper.succeed();
    }

    /**
     * Simulated getDrops while the board still exists produces an item whose restore is refused with STILL_EXISTS
     * without burning the token. Breaking and restoring then works repeatedly across break-place-break-place cycles.
     */
    public static void simulatedDropRefusedWhileBoardExists(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        ServerPlayer owner = MockPlayers.serverPlayer(helper);

        Workshop setup = WorkshopBoards.open(level, board)
                .withOwner(Optional.of(owner.getUUID()))
                .withLinks(List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)));
        Workshops.of(level).put(setup);

        BlockState state = level.getBlockState(board);
        LootParams.Builder loot = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(board))
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, level.getBlockEntity(board));
        List<ItemStack> simulatedDrops = state.getDrops(loot);
        helper.assertTrue(!simulatedDrops.isEmpty(), "Simulated getDrops produces a board item");
        SavedBoardLinks simulated = simulatedDrops.getFirst().get(DataComponentRegistry.ORDER_BOARD_LINKS.get());
        helper.assertTrue(simulated != null && simulated.token().equals(setup.id()), "Simulated drop carries deterministic workshop token");

        // Trying to restore while the original board still exists must fail without consuming the token
        BlockPos board2 = helper.absolutePos(new BlockPos(4, 2, 6));
        helper.setBlock(new BlockPos(4, 2, 6), BlockRegistry.ORDER_BOARD.get().defaultBlockState());
        WorkshopBoards.RestoreResult whileAlive = WorkshopBoards.restore(owner, level, board2, simulated);
        helper.assertTrue(whileAlive.outcome() == RestoreOutcome.STILL_EXISTS, "Expected STILL_EXISTS, got " + whileAlive.outcome());
        level.destroyBlock(board2, false);

        // Now break the real board and restore (cycle 1)
        level.destroyBlock(board, true);
        ItemStack dropped1 = findDroppedBoard(level, board);
        helper.assertTrue(!dropped1.isEmpty(), "First break drops board item");
        SavedBoardLinks saved1 = dropped1.get(DataComponentRegistry.ORDER_BOARD_LINKS.get());
        helper.assertTrue(saved1 != null && saved1.token().equals(setup.id()), "Real drop shares token with simulated drop");

        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopBoards.RestoreResult r1 = WorkshopBoards.restore(owner, level, board, saved1);
        helper.assertTrue(r1.outcome() == RestoreOutcome.RESTORED && r1.restored() == 1, "Cycle 1 restores link");

        // Break and restore again (cycle 2) — new workshop id yields a new valid token
        level.destroyBlock(board, true);
        ItemStack dropped2 = findDroppedBoard(level, board);
        SavedBoardLinks saved2 = dropped2.get(DataComponentRegistry.ORDER_BOARD_LINKS.get());
        helper.assertTrue(saved2 != null && !saved2.token().equals(saved1.token()), "Cycle 2 gets a new token");

        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopBoards.RestoreResult r2 = WorkshopBoards.restore(owner, level, board, saved2);
        helper.assertTrue(r2.outcome() == RestoreOutcome.RESTORED && r2.restored() == 1, "Cycle 2 restores link");
        helper.succeed();
    }

    /**
     * Restoring saved links in another dimension returns OTHER_DIMENSION with 0 restored.
     * Restoring a machine that was linked to another workshop meanwhile skips it (one workshop per machine).
     */
    public static void restoreOtherDimensionAndConflictSkipped(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        helper.setBlock(FURNACE_POS, Blocks.FURNACE.defaultBlockState());
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos otherBoardRel = new BlockPos(5, 2, 4);
        WorkshopLinkGameTests.placeBoard(helper, otherBoardRel);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos otherBoard = helper.absolutePos(otherBoardRel);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        ServerPlayer owner = MockPlayers.serverPlayer(helper);

        // Wrong dimension check
        SavedBoardLinks wrongDim = new SavedBoardLinks(
                Optional.of(owner.getUUID()),
                UUID.randomUUID(),
                Level.NETHER,
                List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)),
                List.of(),
                WorkshopSettings.DEFAULT,
                false);
        WorkshopBoards.RestoreResult wrongDimResult = WorkshopBoards.restore(owner, level, board, wrongDim);
        helper.assertTrue(wrongDimResult.outcome() == RestoreOutcome.OTHER_DIMENSION
                && wrongDimResult.restored() == 0 && wrongDimResult.skipped() == 1,
                "Wrong dimension restores 0 and skips all, got " + wrongDimResult);

        // Machine linked to another workshop between break and place must be skipped
        Machine machine = new Machine(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), Map.of());
        Workshop other = WorkshopBoards.open(level, otherBoard)
                .withOwner(Optional.of(owner.getUUID()))
                .withParts(List.of(new WorkshopPart(furnace, PartKind.MACHINE, Optional.of(machine))));
        Workshops.of(level).put(other);

        SavedBoardLinks withConflict = new SavedBoardLinks(
                Optional.of(owner.getUUID()),
                UUID.randomUUID(),
                level.dimension(),
                List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)),
                List.of(new WorkshopPart(furnace, PartKind.MACHINE, Optional.of(machine))),
                WorkshopSettings.DEFAULT,
                false);
        WorkshopBoards.RestoreResult conflictResult = WorkshopBoards.restore(owner, level, board, withConflict);
        helper.assertTrue(conflictResult.outcome() == RestoreOutcome.RESTORED
                && conflictResult.restored() == 1 && conflictResult.skipped() == 1,
                "Conflicting machine skipped, valid chest restored: " + conflictResult);
        helper.assertTrue(WorkshopBoards.at(level, board).orElseThrow().parts().isEmpty(),
                "Restored workshop did not steal machine from the other workshop");
        helper.succeed();
    }

    /**
     * Once a legacy workshop has been migrated, intentionally removing its links and members must NOT cause
     * a subsequent migrateLegacyStorages run to refill them.
     */
    public static void legacyMigrationRunsOnce(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        ServerLevel level = helper.getLevel();
        BlockPos chestA = helper.absolutePos(CHEST_A);

        UUID legacyStorage = UUID.randomUUID();
        UUID workshopId = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        List<ContainerLink> links = List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.SUPPLY));
        SharedStorages.of(level).create(legacyStorage, level.dimension(), links, member);
        Workshops.of(level).put(Workshop.empty(workshopId)
                .withBoard(Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(BOARD_POS))))
                .withStorage(Optional.of(legacyStorage)));

        Workshops data = Workshops.of(level);
        data.migrateLegacyStorages(level);
        Workshop first = data.get(workshopId).orElseThrow();
        helper.assertTrue(first.links().equals(links) && first.members().equals(List.of(member)),
                "First migration copies links and members");

        // Player intentionally removes all links and members
        data.put(first.withLinks(List.of()).withMembers(List.of()));
        data.migrateLegacyStorages(level);
        Workshop second = data.get(workshopId).orElseThrow();
        helper.assertTrue(second.links().isEmpty() && second.members().isEmpty(),
                "Second migration must NOT refill intentionally cleared links or members");

        SharedStorages.of(level).dissolve(legacyStorage);
        data.remove(workshopId);
        helper.succeed();
    }

    /**
     * A crafting golem picked up before PRINCIPIA-80 (carrying GOLEM_SHARED_STORAGE) never rejoins SharedStorages.
     * If its legacy storage matches a board workshop it joins that board; otherwise it keeps its own links.
     */
    public static void legacyCraftingGolemItemMigrates(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        ServerPlayer owner = MockPlayers.serverPlayer(helper);

        UUID legacyBoardStorage = UUID.randomUUID();
        UUID oldMemberId = UUID.randomUUID();
        SharedStorages.of(level).create(legacyBoardStorage, level.dimension(),
                List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.SUPPLY)), oldMemberId);
        Workshop boardWorkshop = WorkshopBoards.open(level, board)
                .withOwner(Optional.of(owner.getUUID()))
                .withStorage(Optional.of(legacyBoardStorage))
                .withLinks(List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)));
        Workshops.of(level).put(boardWorkshop);

        GolemEntity template = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.SUPPLY)), CraftingGameTests.torchTablet(helper));
        template.setOwnerUUID(owner.getUUID());
        helper.assertTrue(StylusItem.pickUp(owner, template), "Pick up template golem");
        ItemStack boardItem = findGolemItemInInventory(owner);
        helper.assertTrue(!boardItem.isEmpty(), "Found picked-up golem item");
        boardItem.remove(DataComponentRegistry.GOLEM_WORKSHOP.get());
        boardItem.set(DataComponentRegistry.GOLEM_SHARED_STORAGE.get(), new SharedMembership(legacyBoardStorage, oldMemberId));

        ItemStack orphanItem = boardItem.copy();
        UUID orphanStorage = UUID.randomUUID();
        SharedStorages.of(level).create(orphanStorage, level.dimension(),
                List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.DEPOSIT)), oldMemberId);
        orphanItem.set(DataComponentRegistry.GOLEM_SHARED_STORAGE.get(), new SharedMembership(orphanStorage, oldMemberId));

        // Place the board-workshop legacy item -> joins board, NOT SharedStorages
        owner.setItemInHand(InteractionHand.MAIN_HAND, boardItem);
        BlockPos floor1 = helper.absolutePos(new BlockPos(1, 1, 0));
        boardItem.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor1), Direction.UP, floor1, false)));
        List<GolemEntity> placed1 = level.getEntitiesOfClass(GolemEntity.class, new AABB(floor1.above()).inflate(1));
        helper.assertTrue(placed1.size() == 1 && placed1.getFirst().workshop().equals(Optional.of(boardWorkshop.id()))
                && placed1.getFirst().sharedStorage().isEmpty(),
                "Legacy board crafting item joins board workshop and not SharedStorages");

        // Place the orphan legacy crafting item -> keeps own links, NOT SharedStorages
        owner.setItemInHand(InteractionHand.MAIN_HAND, orphanItem);
        BlockPos floor2 = helper.absolutePos(new BlockPos(1, 1, 2));
        orphanItem.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor2), Direction.UP, floor2, false)));
        List<GolemEntity> placed2 = level.getEntitiesOfClass(GolemEntity.class, new AABB(floor2.above()).inflate(1));
        helper.assertTrue(placed2.size() == 1 && placed2.getFirst().workshop().isEmpty()
                && placed2.getFirst().sharedStorage().isEmpty()
                && !placed2.getFirst().getWorkplace(level).orElseThrow().links().isEmpty(),
                "Legacy orphan crafting item keeps own links and does not rejoin SharedStorages");

        SharedStorages.of(level).dissolve(legacyBoardStorage);
        SharedStorages.of(level).dissolve(orphanStorage);
        helper.succeed();
    }

    /**
     * Storage golem regression: storage golems still share storage manually, merge links, leave keeping their own links,
     * and cannot join order boards. Crafting golems cannot share storage manually.
     */
    public static void storageGolemsUnchangedAndCannotJoinBoard(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        StorageGameTests.chest(helper, CHEST_B);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        BlockPos chestB = helper.absolutePos(CHEST_B);

        GolemEntity s1 = StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.SUPPLY)), 0);
        GolemEntity s2 = StorageGameTests.spawnStorage(helper, new BlockPos(0, 2, 2),
                List.of(new ContainerLink(chestB, Direction.UP, ContainerRole.DEPOSIT)), 0);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, s1, s2);

        // Storage golems can share manually
        InteractionResult join = SharedStorageActions.toggle(owner, s1, s2);
        helper.assertTrue(join == InteractionResult.SUCCESS, "Storage golems share manually");
        helper.assertTrue(s1.sharedStorage().isPresent() && s1.sharedStorage().equals(s2.sharedStorage()), "Both share one storage");
        helper.assertTrue(s1.getWorkplace(level).orElseThrow().links().size() == 2, "Links merged");

        // Storage golems cannot join an order board
        helper.assertTrue(WorkshopBoards.connect(owner, level, board, s1) == ConnectResult.NOT_CRAFTER,
                "Storage golem refused by order board");

        // Storage golem leaves keeping its own links
        SharedStorageActions.toggle(owner, s1, s2);
        helper.assertTrue(s2.sharedStorage().isEmpty(), "s2 left shared storage");
        helper.assertTrue(s2.getWorkplace(level).orElseThrow().links().size() == 2, "s2 kept links on leave");

        // Crafting golems cannot share storage manually
        GolemEntity c1 = CraftingGameTests.craftingGolem(helper, new BlockPos(1, 2, 0), List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity c2 = CraftingGameTests.craftingGolem(helper, new BlockPos(1, 2, 2), List.of(), CraftingGameTests.torchTablet(helper));
        c1.setOwnerUUID(owner.getUUID());
        c2.setOwnerUUID(owner.getUUID());
        helper.assertTrue(SharedStorageActions.toggle(owner, c1, c2) == InteractionResult.FAIL,
                "Crafting golems cannot share storage manually");
        helper.succeed();
    }

    /**
     * Connecting a crafting golem when the workshop already has MAX_MEMBERS returns ConnectResult.FULL
     * without leaving the golem in WorkplaceSource.Board.
     */
    public static void memberCapEnforced(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);

        List<UUID> fullMembers = new ArrayList<>();
        for (int i = 0; i < Workshop.MAX_MEMBERS; i++) {
            fullMembers.add(UUID.randomUUID());
        }
        Workshop full = WorkshopBoards.open(level, board)
                .withOwner(Optional.of(owner.getUUID()))
                .withMembers(fullMembers);
        Workshops.of(level).put(full);

        ConnectResult result = WorkshopBoards.connect(owner, level, board, golem);
        helper.assertTrue(result == ConnectResult.FULL, "Expected FULL when at MAX_MEMBERS, got " + result);
        helper.assertTrue(golem.workshop().isEmpty(), "Refused golem must not attach to the workshop");
        helper.succeed();
    }

    /**
     * Real-path test (no connectForTest): connect a golem with no links, then link chests and a work mat through the
     * board's toggleContainer / togglePart API, place an order, and verify crafting and balanced accounting.
     */
    public static void realPathOrderWithoutConnectForTest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A, new ItemStack(Items.COAL, 4), new ItemStack(Items.STICK, 4));
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get().defaultBlockState());

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        BlockPos mat = helper.absolutePos(MAT_POS);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);

        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == ConnectResult.CONNECTED, "Golem connects cleanly");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        helper.assertTrue(WorkshopBoards.toggleContainer(owner, level, workshop, chestA, Direction.UP, false).result() == LinkResult.SET,
                "Chest linked via board selection");
        helper.assertTrue(WorkshopBoards.togglePart(owner, level, board, mat, null) == PartResult.LINKED,
                "Work mat linked via board selection");

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4,
                Optional.of(chestA), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "Order placed");
        UUID orderId = placed.order().orElseThrow().id();

        helper.runAfterDelay(500, () -> {
            Workshop after = Workshops.of(level).get(workshop.id()).orElseThrow();
            helper.assertTrue(OrderAccounting.balanced(level, after), "Accounting is balanced");
            Order order = after.finished().stream().filter(o -> o.id().equals(orderId)).findFirst().orElse(null);
            helper.assertTrue(order != null && order.finished() && order.delivered() == 4, "Order delivered via real setup path");
            Container chest = (Container) level.getBlockEntity(chestA);
            int torches = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (chest.getItem(i).is(Items.TORCH)) {
                    torches += chest.getItem(i).getCount();
                }
            }
            helper.assertTrue(torches == 4, "Expected 4 torches in chest, found " + torches);
            helper.succeed();
        });
    }

    /**
     * Two board golems crafting an order in parallel on two linked work mats conserve items and keep accounting balanced.
     */
    public static void parallelCraftingOnTwoMats(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A, new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos mat1Rel = new BlockPos(3, 2, 2);
        BlockPos mat2Rel = new BlockPos(5, 2, 2);
        helper.setBlock(mat1Rel, BlockRegistry.WORK_MAT.get().defaultBlockState());
        helper.setBlock(mat2Rel, BlockRegistry.WORK_MAT.get().defaultBlockState());

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);

        GolemEntity g1 = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity g2 = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 2), List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, g1, g2);

        helper.assertTrue(WorkshopBoards.connect(owner, level, board, g1) == ConnectResult.CONNECTED, "g1 connects");
        helper.assertTrue(WorkshopBoards.connect(owner, level, board, g2) == ConnectResult.CONNECTED, "g2 connects");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        WorkshopBoards.toggleContainer(owner, level, workshop, chestA, Direction.UP, false);
        WorkshopBoards.togglePart(owner, level, board, helper.absolutePos(mat1Rel), null);
        WorkshopBoards.togglePart(owner, level, board, helper.absolutePos(mat2Rel), null);

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 16,
                Optional.of(chestA), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "Order placed");
        UUID orderId = placed.order().orElseThrow().id();

        for (int t = 1; t <= 700; t += 20) {
            int at = t;
            helper.runAfterDelay(t, () -> {
                Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
                helper.assertTrue(OrderAccounting.balanced(level, current), "Balanced at tick " + at);
            });
        }

        helper.runAfterDelay(700, () -> {
            Workshop after = Workshops.of(level).get(workshop.id()).orElseThrow();
            Order order = after.finished().stream().filter(o -> o.id().equals(orderId)).findFirst().orElse(null);
            helper.assertTrue(order != null && order.finished() && order.delivered() == 16,
                    "Parallel order of 16 torches finished, order=" + order);
            Container chest = (Container) level.getBlockEntity(chestA);
            int coal = 0;
            int torches = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                ItemStack s = chest.getItem(i);
                if (s.is(Items.COAL)) coal += s.getCount();
                if (s.is(Items.TORCH)) torches += s.getCount();
            }
            coal += g1.getPouch().count(s -> s.is(Items.COAL)) + g2.getPouch().count(s -> s.is(Items.COAL));
            torches += g1.getPouch().count(s -> s.is(Items.TORCH)) + g2.getPouch().count(s -> s.is(Items.TORCH));
            helper.assertTrue(coal == 4 && torches == 16, "No overproduction: coal=" + coal + ", torches=" + torches);
            helper.succeed();
        });
    }

    /**
     * Placing a saved board item where nothing can be restored (wrong dimension, original still exists, or nothing in range)
     * is refused with FAIL, keeping the item and its token. Another player still places an empty board. A valid spot places and restores.
     */
    public static void refusePlaceWhenNothingRestorable(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);

        Workshop setup = WorkshopBoards.open(level, board)
                .withOwner(Optional.of(owner.getUUID()))
                .withLinks(List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)));
        Workshops.of(level).put(setup);

        // 1. Wrong dimension: refused, item & token preserved
        SavedBoardLinks wrongDim = new SavedBoardLinks(
                Optional.of(owner.getUUID()), UUID.randomUUID(), Level.NETHER,
                List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)), List.of(), WorkshopSettings.DEFAULT, false);
        ItemStack wrongDimStack = new ItemStack(ItemRegistry.ORDER_BOARD.get());
        wrongDimStack.set(DataComponentRegistry.ORDER_BOARD_LINKS.get(), wrongDim);
        owner.setItemInHand(InteractionHand.MAIN_HAND, wrongDimStack);
        BlockPos placePos = helper.absolutePos(new BlockPos(4, 2, 6));
        InteractionResult rWrongDim = wrongDimStack.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(placePos.below()), Direction.UP, placePos.below(), false)));
        helper.assertTrue(rWrongDim == InteractionResult.FAIL, "Wrong dimension placement must be refused, got " + rWrongDim);
        helper.assertTrue(!owner.getMainHandItem().isEmpty() && owner.getMainHandItem().has(DataComponentRegistry.ORDER_BOARD_LINKS.get()),
                "Item and saved links must be kept on wrong dimension refusal");

        // 2. Nothing valid in range (chest replaced by stone): refused, item & token preserved
        SavedBoardLinks outOfRange = new SavedBoardLinks(
                Optional.of(owner.getUUID()), UUID.randomUUID(), level.dimension(),
                List.of(new ContainerLink(chestA.offset(200, 0, 200), Direction.UP, ContainerRole.BOTH)), List.of(), WorkshopSettings.DEFAULT, false);
        ItemStack oorStack = new ItemStack(ItemRegistry.ORDER_BOARD.get());
        oorStack.set(DataComponentRegistry.ORDER_BOARD_LINKS.get(), outOfRange);
        owner.setItemInHand(InteractionHand.MAIN_HAND, oorStack);
        InteractionResult rOor = oorStack.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(placePos.below()), Direction.UP, placePos.below(), false)));
        helper.assertTrue(rOor == InteractionResult.FAIL, "Out-of-range placement must be refused, got " + rOor);
        helper.assertTrue(!owner.getMainHandItem().isEmpty() && owner.getMainHandItem().has(DataComponentRegistry.ORDER_BOARD_LINKS.get()),
                "Item and saved links must be kept on out-of-range refusal");

        // 3. Original board still exists: refused, item & token preserved
        SavedBoardLinks stillAlive = SavedBoardLinks.capture(setup).orElseThrow();
        ItemStack aliveStack = new ItemStack(ItemRegistry.ORDER_BOARD.get());
        aliveStack.set(DataComponentRegistry.ORDER_BOARD_LINKS.get(), stillAlive);
        owner.setItemInHand(InteractionHand.MAIN_HAND, aliveStack);
        InteractionResult rAlive = aliveStack.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(placePos.below()), Direction.UP, placePos.below(), false)));
        helper.assertTrue(rAlive == InteractionResult.FAIL, "Placement while original board exists must be refused, got " + rAlive);

        // 4. Break real board, stranger still places an empty board
        level.destroyBlock(board, true);
        ItemStack dropped = findDroppedBoard(level, board);
        helper.assertTrue(!dropped.isEmpty(), "Real break drops saved board");
        ItemStack strangerStack = dropped.copy();
        stranger.setItemInHand(InteractionHand.MAIN_HAND, strangerStack);
        InteractionResult rStranger = strangerStack.useOn(new UseOnContext(stranger, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(placePos.below()), Direction.UP, placePos.below(), false)));
        helper.assertTrue(rStranger.consumesAction(), "Stranger still places an empty board");
        helper.assertTrue(WorkshopBoards.at(level, placePos).isEmpty(), "Stranger gets no restored workshop");

        // 5. Original owner places in valid range: succeeds and restores
        owner.setItemInHand(InteractionHand.MAIN_HAND, dropped);
        InteractionResult rOwner = dropped.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(board.below()), Direction.UP, board.below(), false)));
        helper.assertTrue(rOwner.consumesAction(), "Owner places saved board in valid range");
        helper.assertTrue(WorkshopBoards.at(level, board).map(w -> w.links().size()).orElse(0) == 1, "Owner restored the saved link");
        helper.succeed();
    }

    private static ItemStack findDroppedBoard(ServerLevel level, BlockPos board) {
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(board).inflate(3))) {
            if (entity.getItem().is(ItemRegistry.ORDER_BOARD.get())) {
                ItemStack copy = entity.getItem().copy();
                entity.discard();
                return copy;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack findGolemItemInInventory(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack candidate = player.getInventory().getItem(i);
            if (candidate.is(ItemRegistry.GOLEM.get())) {
                return candidate;
            }
        }
        return ItemStack.EMPTY;
    }
}
