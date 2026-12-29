// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.StockTarget;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopStock;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Fully simulated gametests for PRINCIPIA-82 (workshop-wide keep-in-stock on the order board).
 */
public final class WorkshopStockSimGameTests {

    private static final BlockPos BOARD = new BlockPos(4, 2, 4);
    private static final BlockPos SHELF = new BlockPos(5, 2, 4);
    private static final BlockPos SUPPLY = new BlockPos(2, 2, 0);
    private static final BlockPos DEPOSIT = new BlockPos(4, 2, 0);
    private static final BlockPos EXTRA_CHEST = new BlockPos(6, 2, 0);
    private static final BlockPos[] MATS = {
            new BlockPos(2, 2, 2),
            new BlockPos(4, 2, 2),
            new BlockPos(6, 2, 2)
    };
    private static final BlockPos[] GOLEMS = {
            new BlockPos(0, 2, 0),
            new BlockPos(0, 2, 2),
            new BlockPos(0, 2, 4)
    };

    private WorkshopStockSimGameTests() {
    }

    private record Sim(GameTestHelper helper, ServerLevel level, UUID workshop, ServerPlayer owner,
                       List<GolemEntity> golems, BlockPos board, BlockPos shelf) {
        Workshop get() {
            return Workshops.of(this.level).get(this.workshop).orElseThrow();
        }

        int count(BlockPos rel, Item item) {
            Container c = ContainerAccess.containerAt(this.level, this.helper.absolutePos(rel));
            return c == null ? 0 : c.countItem(item);
        }

        int total(Item item) {
            return WorkshopStock.countTotal(this.level, this.get(), new ItemStack(item));
        }

        WorkshopSnapshot snapshot() {
            return WorkshopSnapshot.build(this.level, this.get(), List.of(), List.of());
        }

        void link(BlockPos rel, ContainerRole role) {
            ContainerLink link = CraftingGameTests.link(this.helper, rel, role);
            Workshops.of(this.level).update(this.workshop, current -> {
                List<ContainerLink> links = new ArrayList<>(current.links());
                links.add(link);
                return current.withLinks(links);
            });
        }

        void addTablet(ItemStack tablet) {
            TabletShelfBlockEntity entity = (TabletShelfBlockEntity) this.level.getBlockEntity(this.shelf);
            this.helper.assertTrue(entity != null && entity.addTablet(tablet), "Tablet added to shelf");
        }
    }

    private static void setChest(GameTestHelper helper, BlockPos rel, ItemStack... items) {
        helper.setBlock(rel, Blocks.CHEST);
        Container c = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        for (int i = 0; i < items.length; i++) {
            c.setItem(i, items[i]);
        }
    }

    private static Sim setup(GameTestHelper helper, int golemCount, int matCount, List<ItemStack> tablets,
                             ItemStack... supplyItems) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        setChest(helper, SUPPLY, supplyItems);
        setChest(helper, DEPOSIT);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, SUPPLY, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, DEPOSIT, ContainerRole.DEPOSIT));

        WorkshopLinkGameTests.placeBoard(helper, BOARD);
        BlockPos boardPos = helper.absolutePos(BOARD);
        helper.setBlock(SHELF, BlockRegistry.TABLET_SHELF.get());
        BlockPos shelfPos = helper.absolutePos(SHELF);

        List<GolemEntity> golems = new ArrayList<>();
        ServerPlayer owner = null;
        for (int i = 0; i < golemCount; i++) {
            ItemStack tablet = tablets.isEmpty() ? ItemStack.EMPTY : tablets.getFirst().copy();
            GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEMS[i], links, tablet);
            if (owner == null) {
                owner = WorkshopLinkGameTests.owner(helper, golem);
            } else {
                golem.setOwnerUUID(owner.getUUID());
            }
            helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, boardPos, golem)
                    == WorkshopBoards.ConnectResult.CONNECTED, "Golem " + i + " connects to board");
            golems.add(golem);
        }

        UUID workshop = WorkshopBoards.at(level, boardPos).orElseThrow().id();
        helper.assertTrue(WorkshopBoards.togglePart(owner, level, boardPos, shelfPos, golems.getFirst())
                == WorkshopBoards.PartResult.LINKED, "Shelf links");
        for (int i = 0; i < matCount; i++) {
            WorkshopLinkGameTests.addMat(helper, boardPos, MATS[i]);
        }
        Sim sim = new Sim(helper, level, workshop, owner, golems, boardPos, shelfPos);
        for (ItemStack tablet : tablets) {
            sim.addTablet(tablet.copy());
        }
        return sim;
    }

    private static ItemStack stickTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null);
    }

    private static ItemStack ironBlockTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT);
    }

    private static ItemStack ironIngotFromBlockTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper,
                Items.IRON_BLOCK, null, null, null, null, null, null, null, null);
    }

    /**
     * Two golems on two mats refill one target (10 torches, 4 per craft) without overproducing beyond one craft's rounding (at most 13, 3 crafts).
     */
    public static void twoGolemsRefillOneTarget(GameTestHelper helper) {
        refillWithGolems(helper, 2);
    }

    /**
     * Three golems on three mats refill one target (10 torches, 4 per craft) without overproducing beyond one craft's rounding (at most 13, 3 crafts).
     */
    public static void threeGolemsRefillOneTarget(GameTestHelper helper) {
        refillWithGolems(helper, 3);
    }

    private static void refillWithGolems(GameTestHelper helper, int count) {
        Sim sim = setup(helper, count, count, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        Workshops.of(sim.level()).update(sim.workshop(), w -> w.withStockTarget(new ItemStack(Items.TORCH), 10));

        helper.runAfterDelay(500, () -> {
            int torches = sim.total(Items.TORCH);
            int coal = sim.total(Items.COAL);
            helper.assertTrue(torches >= 10 && torches <= 13,
                    count + " golems must end with 10..13 torches (1 craft rounding), got " + torches);
            helper.assertTrue(coal == 13,
                    count + " golems must use exactly 3 coal (3 crafts of 4 = 12), coal left: " + coal);
            helper.succeed();
        });
    }

    /**
     * A kept item (sticks, target 4) is used as an ingredient for a torch order and refilled afterwards.
     */
    public static void keptItemUsedAsIngredientAndRefilled(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(stickTablet(helper), CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 4), new ItemStack(Items.OAK_PLANKS, 8));
        Workshops.of(sim.level()).update(sim.workshop(), w -> w
                .withSettings(WorkshopSettings.DEFAULT.withOrdersFirst(true))
                .withStockTarget(new ItemStack(Items.STICK), 4));
        WorkshopOrders.place(sim.level(), sim.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.of(sim.owner().getUUID()));

        helper.runAfterDelay(650, () -> {
            int torches = sim.total(Items.TORCH);
            int sticks = sim.total(Items.STICK);
            helper.assertTrue(torches >= 4, "Torch order must have consumed a stick and crafted 4 torches, got " + torches);
            helper.assertTrue(sticks >= 4, "Kept sticks must be refilled to at least 4 afterwards, got " + sticks);
            helper.succeed();
        });
    }

    /**
     * A real double chest linked on both halves counts once, so 6 torches inside is counted as 6 (not 12), and target 8 crafts once to 10.
     */
    public static void realDoubleChestCountsOnce(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos rightRel = new BlockPos(2, 2, 0);
        BlockPos leftRel = new BlockPos(3, 2, 0);
        helper.setBlock(rightRel, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.setBlock(leftRel, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        Container doubleChest = ContainerAccess.containerAt(level, helper.absolutePos(rightRel));
        doubleChest.setItem(0, new ItemStack(Items.TORCH, 6));
        doubleChest.setItem(1, new ItemStack(Items.COAL, 8));
        doubleChest.setItem(2, new ItemStack(Items.STICK, 8));

        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, rightRel, ContainerRole.BOTH),
                CraftingGameTests.link(helper, leftRel, ContainerRole.BOTH));
        WorkshopLinkGameTests.placeBoard(helper, BOARD);
        BlockPos boardPos = helper.absolutePos(BOARD);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEMS[0], links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, boardPos, golem)
                == WorkshopBoards.ConnectResult.CONNECTED, "Golem connects");
        UUID workshop = WorkshopBoards.at(level, boardPos).orElseThrow().id();
        WorkshopLinkGameTests.addMat(helper, boardPos, MATS[0]);
        Workshops.of(level).update(workshop, w -> w.withStockTarget(new ItemStack(Items.TORCH), 8));

        int startCount = WorkshopStock.countTotal(level, Workshops.of(level).get(workshop).orElseThrow(), new ItemStack(Items.TORCH));
        helper.assertTrue(startCount == 6, "Double chest linked on both halves must count 6 torches once, got " + startCount);

        helper.runAfterDelay(400, () -> {
            int endCount = WorkshopStock.countTotal(level, Workshops.of(level).get(workshop).orElseThrow(), new ItemStack(Items.TORCH));
            helper.assertTrue(endCount == 10, "Target 8 with 6 in double chest must craft once (+4) to 10, got " + endCount);
            helper.succeed();
        });
    }

    /**
     * While a linked chest is unloaded, the target pauses with zero crafting and PAUSED status; once reachable again, it resumes and stops at target.
     */
    public static void unloadedChestPausesThenResumes(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        BlockPos farUnloaded = new BlockPos(100_000, 64, 100_000);
        ContainerLink farLink = new ContainerLink(farUnloaded, Direction.UP, ContainerRole.BOTH);
        Workshops.of(sim.level()).update(sim.workshop(), w -> {
            List<ContainerLink> links = new ArrayList<>(w.links());
            links.add(farLink);
            return w.withLinks(links).withStockTarget(new ItemStack(Items.TORCH), 8);
        });

        helper.runAfterDelay(150, () -> {
            helper.assertTrue(sim.count(DEPOSIT, Items.TORCH) == 0, "No crafting while linked chest is unloaded");
            WorkshopSnapshot.StandingRow row = sim.snapshot().standing().getFirst();
            helper.assertTrue(row.status() == WorkshopSnapshot.StandingRow.Status.PAUSED,
                    "Status must be PAUSED while unloaded, got " + row.status());
            Workshops.of(sim.level()).update(sim.workshop(), w -> w.withLinks(
                    w.links().stream().filter(link -> !link.pos().equals(farUnloaded)).toList()));
        });

        helper.runAfterDelay(550, () -> {
            int torches = sim.total(Items.TORCH);
            helper.assertTrue(torches == 8, "After resuming, golems must craft up to target 8 and stop, got " + torches);
            helper.succeed();
        });
    }

    /**
     * With ordersFirst ON, the player order gets the only coal/stick craft before stock.
     */
    public static void ordersBeforeStockOn(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 1), new ItemStack(Items.STICK, 1));
        setChest(helper, EXTRA_CHEST);
        sim.link(EXTRA_CHEST, ContainerRole.DEPOSIT);
        Workshops.of(sim.level()).update(sim.workshop(), w -> w
                .withSettings(WorkshopSettings.DEFAULT.withOrdersFirst(true))
                .withStockTarget(new ItemStack(Items.TORCH), 8));
        Order order = WorkshopOrders.place(sim.level(), sim.workshop(), new ItemStack(Items.TORCH), 4,
                Optional.of(helper.absolutePos(EXTRA_CHEST)), Optional.of(sim.owner().getUUID())).order().orElseThrow();

        helper.runAfterDelay(400, () -> {
            boolean done = sim.get().finished().stream().anyMatch(f -> f.id().equals(order.id()));
            helper.assertTrue(done, "With ordersFirst=true, the player order must be fulfilled before stock");
            helper.assertTrue(sim.count(EXTRA_CHEST, Items.TORCH) == 4, "Order chest must receive 4 torches");
            helper.succeed();
        });
    }

    /**
     * With ordersFirst OFF, stock target is allowed to run and fills stock before the order.
     */
    public static void ordersBeforeStockOff(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 1), new ItemStack(Items.STICK, 1));
        setChest(helper, EXTRA_CHEST);
        sim.link(EXTRA_CHEST, ContainerRole.DEPOSIT);
        Workshops.of(sim.level()).update(sim.workshop(), w -> w
                .withSettings(WorkshopSettings.DEFAULT.withOrdersFirst(false))
                .withStockTarget(new ItemStack(Items.TORCH), 8));
        WorkshopOrders.place(sim.level(), sim.workshop(), new ItemStack(Items.TORCH), 4,
                Optional.of(helper.absolutePos(EXTRA_CHEST)), Optional.of(sim.owner().getUUID()));

        helper.runAfterDelay(400, () -> {
            int total = sim.total(Items.TORCH);
            helper.assertTrue(total == 4, "With ordersFirst=false, the single craft must complete, got " + total);
            helper.assertTrue(sim.count(DEPOSIT, Items.TORCH) == 4,
                    "With ordersFirst=false, stock should take the craft into DEPOSIT first");
            helper.succeed();
        });
    }

    /**
     * When the destination container is full, status is FULL and golems wait; once space opens, they resume and reach the target.
     */
    public static void destinationFullWaitsThenResumes(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        Container deposit = ContainerAccess.containerAt(sim.level(), helper.absolutePos(DEPOSIT));
        for (int slot = 0; slot < deposit.getContainerSize(); slot++) {
            deposit.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        Workshops.of(sim.level()).update(sim.workshop(), w -> w.withStockTarget(new ItemStack(Items.TORCH), 8));

        helper.runAfterDelay(150, () -> {
            helper.assertTrue(sim.total(Items.TORCH) == 0, "No torches crafted while destination is full");
            WorkshopSnapshot.StandingRow row = sim.snapshot().standing().getFirst();
            helper.assertTrue(row.status() == WorkshopSnapshot.StandingRow.Status.FULL,
                    "Status must be FULL when destination has no room, got " + row.status());
            deposit.setItem(0, ItemStack.EMPTY);
        });

        helper.runAfterDelay(550, () -> {
            int torches = sim.total(Items.TORCH);
            helper.assertTrue(torches == 8, "Once room opens, golems must resume and reach target 8, got " + torches);
            helper.succeed();
        });
    }

    /**
     * When the explicit delivery place is not a linked container, golems do not craft endlessly and the Stock page reports NO_DESTINATION.
     * Resetting the delivery place resumes crafting to the target.
     */
    public static void unlinkedDeliveryPlaceStopsAndShowsStatus(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        setChest(helper, EXTRA_CHEST); // intentionally NOT linked
        Workshops.of(sim.level()).update(sim.workshop(), w -> w
                .withSettings(WorkshopSettings.DEFAULT.withDelivery(Optional.of(helper.absolutePos(EXTRA_CHEST))))
                .withStockTarget(new ItemStack(Items.TORCH), 8));

        helper.runAfterDelay(180, () -> {
            helper.assertTrue(sim.total(Items.TORCH) == 0 && sim.count(EXTRA_CHEST, Items.TORCH) == 0,
                    "No endless crafting when explicit delivery place is unlinked");
            WorkshopSnapshot.StandingRow row = sim.snapshot().standing().getFirst();
            helper.assertTrue(row.status() == WorkshopSnapshot.StandingRow.Status.NO_DESTINATION,
                    "Stock page must show NO_DESTINATION for unlinked delivery place, got " + row.status());
            Workshops.of(sim.level()).update(sim.workshop(), w -> w
                    .withSettings(WorkshopSettings.DEFAULT.withDelivery(Optional.empty())));
        });

        helper.runAfterDelay(600, () -> {
            int torches = sim.total(Items.TORCH);
            helper.assertTrue(torches == 8, "After clearing invalid delivery place, target 8 completes, got " + torches);
            helper.succeed();
        });
    }

    /**
     * Removing the recipe tablet while a target exists pauses crafting and shows NO_RECIPE; putting it back resumes crafting to the target.
     */
    public static void tabletRemovedThenRestored(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) sim.level().getBlockEntity(sim.shelf());
        ItemStack removed = shelf.takeLastTablet();
        sim.golems().getFirst().setTablet(ItemStack.EMPTY);
        Workshops.of(sim.level()).update(sim.workshop(), w -> w.withStockTarget(new ItemStack(Items.TORCH), 8));

        helper.runAfterDelay(150, () -> {
            helper.assertTrue(sim.total(Items.TORCH) == 0, "No crafting while recipe tablet is gone");
            WorkshopSnapshot.StandingRow row = sim.snapshot().standing().getFirst();
            helper.assertTrue(row.status() == WorkshopSnapshot.StandingRow.Status.NO_RECIPE,
                    "Status must be NO_RECIPE after tablet removal, got " + row.status());
            shelf.addTablet(removed);
        });

        helper.runAfterDelay(550, () -> {
            int torches = sim.total(Items.TORCH);
            helper.assertTrue(torches == 8, "After restoring recipe tablet, golems must reach target 8, got " + torches);
            helper.succeed();
        });
    }

    /**
     * Permissions (non-owner), limits (amount bounds, MAX_TARGETS), and unmakeable items are enforced both at the board and via the portable board.
     */
    public static void permissionsLimitsAndUnmakeableAlsoPortable(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        sim.owner().teleportTo(sim.level(), sim.board().getX() + 0.5, sim.board().getY(), sim.board().getZ() + 1.5,
                Set.of(), 0F, 0F, false);
        stranger.teleportTo(sim.level(), sim.board().getX() + 0.5, sim.board().getY(), sim.board().getZ() + 1.5,
                Set.of(), 0F, 0F, false);
        GlobalPos bound = GlobalPos.of(sim.level().dimension(), sim.board());

        ItemStack portable = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        portable.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), new BoardBinding(sim.workshop(), bound));
        sim.owner().setItemInHand(InteractionHand.MAIN_HAND, portable.copy());
        stranger.setItemInHand(InteractionHand.MAIN_HAND, portable.copy());
        BoardBinding binding = new BoardBinding(sim.workshop(), bound);
        BoardAccess ownerPortable = BoardAccess.carried(binding);
        BoardAccess strangerPortable = BoardAccess.carried(binding);

        // Non-owner refused at board and via portable board
        helper.assertTrue(WorkshopBoardActions.apply(stranger, sim.board(),
                WorkshopAction.stockTarget(new ItemStack(Items.TORCH), 8)) == WorkshopBoardActions.Outcome.NOT_OWNER,
                "Non-owner refused at board");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, strangerPortable,
                WorkshopAction.stockTarget(new ItemStack(Items.TORCH), 8)) == WorkshopBoardActions.Outcome.NOT_OWNER,
                "Non-owner refused via portable board");

        // Unmakeable item refused at board and via portable board
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), sim.board(),
                WorkshopAction.stockTarget(new ItemStack(Items.DIAMOND), 8)) == WorkshopBoardActions.Outcome.NO_RECIPE,
                "Unmakeable item refused at board");
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), ownerPortable,
                WorkshopAction.stockTarget(new ItemStack(Items.DIAMOND), 8)) == WorkshopBoardActions.Outcome.NO_RECIPE,
                "Unmakeable item refused via portable board");

        // Amount limits
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), sim.board(),
                WorkshopAction.stockTarget(new ItemStack(Items.TORCH), -1)) == WorkshopBoardActions.Outcome.REFUSED,
                "Negative amount refused");
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), ownerPortable,
                WorkshopAction.stockTarget(new ItemStack(Items.TORCH), StockTarget.MAX_AMOUNT + 1)) == WorkshopBoardActions.Outcome.REFUSED,
                "Over MAX_AMOUNT refused via portable board");

        // Owner via portable board succeeds adding and removing
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), ownerPortable,
                WorkshopAction.stockTarget(new ItemStack(Items.TORCH), 8)) == WorkshopBoardActions.Outcome.DONE,
                "Owner adds craftable stock target via portable board");
        helper.assertTrue(sim.get().stockTargetOf(new ItemStack(Items.TORCH)) == 8, "Target saved as 8");
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), ownerPortable,
                WorkshopAction.stockTarget(new ItemStack(Items.TORCH), 0)) == WorkshopBoardActions.Outcome.DONE,
                "Owner removes stock target via portable board");
        helper.assertTrue(sim.get().stockTargetOf(new ItemStack(Items.TORCH)) == 0, "Target removed");

        // MAX_TARGETS cap: 64 existing entries -> 65th refused as FULL, updating existing still allowed
        List<StockTarget> full = new ArrayList<>();
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && item != Items.TORCH).limit(StockTarget.MAX_TARGETS).toList();
        for (Item item : items) {
            full.add(new StockTarget(new ItemStack(item), 1));
        }
        Workshops.of(sim.level()).update(sim.workshop(), w -> w.withStockTargets(full));
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), ownerPortable,
                WorkshopAction.stockTarget(new ItemStack(Items.TORCH), 4)) == WorkshopBoardActions.Outcome.FULL,
                "65th target refused as FULL");
        helper.assertTrue(WorkshopBoardActions.apply(sim.owner(), ownerPortable,
                WorkshopAction.stockTarget(full.getFirst().item(), 2)) == WorkshopBoardActions.Outcome.DONE,
                "Updating existing target succeeds even at MAX_TARGETS");
        helper.succeed();
    }

    /**
     * Two conflicting targets (iron ingot <-> iron block): warning is present on snapshot, nothing crashes, total iron is conserved every tick,
     * and a player order for torches still completes.
     */
    public static void conflictingTargetsWarnConserveAndOrdersFinish(GameTestHelper helper) {
        Sim sim = setup(helper, 2, 2,
                List.of(ironBlockTablet(helper), ironIngotFromBlockTablet(helper), CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.IRON_INGOT, 18), new ItemStack(Items.COAL, 4), new ItemStack(Items.STICK, 4));
        Workshops.of(sim.level()).update(sim.workshop(), w -> w
                .withSettings(WorkshopSettings.DEFAULT.withOrdersFirst(true))
                .withStockTarget(new ItemStack(Items.IRON_INGOT), 18)
                .withStockTarget(new ItemStack(Items.IRON_BLOCK), 2));
        Order torchOrder = WorkshopOrders.place(sim.level(), sim.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.of(sim.owner().getUUID())).order().orElseThrow();

        WorkshopSnapshot snap = sim.snapshot();
        helper.assertTrue(!snap.stockConflicts().isEmpty(), "Conflict warning must be present for iron ingot <-> iron block");
        helper.assertTrue(snap.standing().stream().allMatch(WorkshopSnapshot.StandingRow::conflict),
                "Both conflicting targets must be flagged");

        for (int tick = 1; tick < 450; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                int ingots = WorkshopLedgerGameTests.everywhere(helper, sim.golems(), List.of(sim.owner()), sim.workshop(), Items.IRON_INGOT);
                int blocks = WorkshopLedgerGameTests.everywhere(helper, sim.golems(), List.of(sim.owner()), sim.workshop(), Items.IRON_BLOCK);
                helper.assertTrue(ingots + 9 * blocks == 18,
                        "Iron must be conserved during conflict at tick " + at + ": " + ingots + " ingots + 9*" + blocks + " blocks");
            });
        }

        helper.runAfterDelay(450, () -> {
            boolean done = sim.get().finished().stream().anyMatch(f -> f.id().equals(torchOrder.id()));
            helper.assertTrue(done, "Player torch order must still finish during stock conflict");
            helper.succeed();
        });
    }

    /**
     * Lowering or removing a stock target mid-craft trims/stops crafting so golems do not keep crafting all the way to the old target.
     */
    public static void lowerOrRemoveTargetMidCraft(GameTestHelper helper) {
        Sim sim = setup(helper, 1, 1, List.of(CraftingGameTests.torchTablet(helper)),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        Workshops.of(sim.level()).update(sim.workshop(), w -> w.withStockTarget(new ItemStack(Items.TORCH), 16));

        boolean[] lowered = {false};
        for (int tick = 1; tick < 450; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (!lowered[0] && sim.golems().getFirst().getCraftRun() != null) {
                    lowered[0] = true;
                    WorkshopStock.setTarget(sim.level(), sim.get(), new ItemStack(Items.TORCH), 4);
                }
            });
        }

        helper.runAfterDelay(500, () -> {
            helper.assertTrue(lowered[0], "Golems must have started crafting torches");
            int torches = sim.total(Items.TORCH);
            helper.assertTrue(torches <= 8,
                    "After lowering target from 16 to 4 mid-craft, torches must stop well below 16, got " + torches);
            helper.succeed();
        });
    }
}
