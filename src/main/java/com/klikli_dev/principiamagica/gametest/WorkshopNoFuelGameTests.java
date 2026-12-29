// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderMessages;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.BatchRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.MachineRow;
import com.klikli_dev.principiamagica.network.messages.MessageSetCraftTarget;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of machines without fuel and their time limits: golems never fuel a machine, a furnace without fuel keeps its batch until fuel comes from
 * anywhere and then finishes, fuel items in a furnace's fuel slot or in the golem's pouch stay untouched, and a tablet's time limit interrupts a
 * stalled batch, returns its ingredients and backs the recipe off.
 */
public class WorkshopNoFuelGameTests {

    /** The hopper beside the furnace, which feeds it from the chest above the hopper. */
    static final BlockPos HOPPER_POS = new BlockPos(5, 2, 0);
    static final BlockPos HOPPER_CHEST_POS = new BlockPos(5, 3, 0);

    /** The lone crafting golem's scene, side by side with the board's scene in the bucket test. */
    static final BlockPos SELF_SUPPLY_POS = new BlockPos(10, 2, 0);
    static final BlockPos SELF_GOLEM_POS = new BlockPos(11, 2, 0);
    static final BlockPos SELF_DEPOSIT_POS = new BlockPos(12, 2, 0);
    static final BlockPos SELF_FURNACE_POS = new BlockPos(11, 2, 2);

    /** The roles a face takes in turn in the side test. */
    private static final MachineSide[] ROLES = {MachineSide.ANY, MachineSide.INPUT, MachineSide.OUTPUT};

    static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);

    /**
     * The board, the furnaces placed, the golems connected to it, and the machines marked in the given order. The first golem marks them.
     */
    static Workshop board(GameTestHelper helper, ServerPlayer player, List<GolemEntity> golems, BlockPos... marked) {
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, WorkshopMachineRunGameTests.BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        for (GolemEntity golem : golems) {
            helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "The golem connects to the board");
        }
        for (BlockPos pos : marked) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(pos), golems.get(0)) == WorkshopBoards.PartResult.LINKED,
                    "The machine at " + pos + " is marked");
        }
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    static AbstractFurnaceBlockEntity second(GameTestHelper helper) {
        return (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(WorkshopMachineRunGameTests.SECOND_FURNACE_POS));
    }

    /**
     * A golem with the machine tablet of the recipe, so it can craft for the workshop once it is connected.
     */
    static GolemEntity golemWith(GameTestHelper helper, BlockPos rel, List<ContainerLink> links, MachineRecipe recipe) {
        return CraftingGameTests.craftingGolem(helper, rel, links, WorkshopMachineFlowGameTests.tablet(helper, recipe));
    }

    /**
     * The items of the kind that the chest, the pouch of the golem and the furnace hold together: what is stored, carried or smelted.
     */
    private static int countAll(GameTestHelper helper, GolemEntity golem, AbstractFurnaceBlockEntity furnace, Item item) {
        int count = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, item) + golem.getPouch().count(stack -> stack.is(item));
        for (int slot = 0; slot < furnace.getContainerSize(); slot++) {
            count += furnace.getItem(slot).is(item) ? furnace.getItem(slot).getCount() : 0;
        }
        return count;
    }

    /**
     * @return true if the order is finished, or it is gone from the workshop
     */
    private static boolean done(ServerLevel level, UUID workshop, UUID order) {
        if (order == null) {
            return false;
        }
        return Workshops.of(level).get(workshop).flatMap(found -> found.order(order)).map(Order::finished).orElse(true);
    }

    /**
     * A golem that makes glass from the chest's sand, with a sorted chest holding the sand and a stock of glass.
     */
    private static GolemEntity glassGolem(GameTestHelper helper, int sand, int glass) {
        return glassGolem(helper, sand, glass, WorkshopMachineFlowGameTests.vanillaGlass());
    }

    /**
     * A golem that makes glass from the chest's sand with the given glass recipe, with a sorted chest holding the sand and a stock of glass.
     */
    private static GolemEntity glassGolem(GameTestHelper helper, int sand, int glass, MachineRecipe recipe) {
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, glass),
                new ItemStack(Items.SAND, sand));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        return WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, recipe);
    }

    /**
     * A golem puts fuel into no furnace: the furnace is fed sand for a glass run on every face in every role, and its fuel slot stays empty at every
     * tick. The coal the golem carries and the coal in the chest are all accounted for, and the coal the golem carries goes back to storage.
     */
    public static void golemsNeverFuelAFurnace(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 2),
                new ItemStack(Items.SAND, 2), new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        golem.getPouch().insert(new ItemStack(Items.COAL, 4));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.GLASS), 2));
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);

        // Every face takes every role in turn, and the golem must not fuel the furnace through any of them
        Direction[] faces = Direction.values();
        for (int step = 0; step < faces.length * ROLES.length; step++) {
            Direction face = faces[step / ROLES.length];
            MachineSide role = ROLES[step % ROLES.length];
            helper.runAfterDelay(20L + 10L * step, () -> helper.assertTrue(
                    WorkshopBoardActions.setSide(player, level, workshop, furnace, face, role) == WorkshopBoardActions.Outcome.DONE,
                    "The owner sets " + face + " to " + role));
        }
        // The default layout again, so that the furnace takes its ingredient and gives its glass
        long restore = 20L + 10L * faces.length * ROLES.length;
        helper.runAfterDelay(restore, () -> {
            for (Direction face : faces) {
                MachineSide role = face == Direction.UP ? MachineSide.INPUT : face == Direction.DOWN ? MachineSide.OUTPUT : MachineSide.ANY;
                helper.assertTrue(WorkshopBoardActions.setSide(player, level, workshop, furnace, face, role) == WorkshopBoardActions.Outcome.DONE,
                        "The owner restores " + face + " to " + role);
            }
        });

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity found = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(found.getItem(1).isEmpty(), "No golem fuels the furnace, its fuel slot holds " + found.getItem(1));
            helper.assertTrue(!found.getItem(0).is(Items.COAL), "No coal goes into the input, it holds " + found.getItem(0));
            helper.assertTrue(countAll(helper, golem, found, Items.COAL) == 14, "The coal is conserved at every tick: "
                    + countAll(helper, golem, found, Items.COAL) + " of 14");
        });
        helper.runAfterDelay(700, () -> {
            helper.assertTrue(golem.getPouch().count(stack -> stack.is(Items.COAL)) == 0, "The coal the golem carried went back to storage");
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(0).is(Items.SAND), "The furnace holds the sand for the glass run");
            helper.succeed();
        });
    }

    /**
     * Logs are the ingredient of charcoal, and fuel in vanilla. A furnace with no fuel takes logs as its ingredient on every face: no log goes into the
     * fuel slot, and the logs and the charcoal add up to eight at every tick, also once the player fuels the furnace.
     */
    public static void logsAsIngredientNeverEnterTheFuelSlot(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.CHARCOAL}, 4),
                new ItemStack(Items.OAK_LOG, 8));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        MachineRecipe charcoal = new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.OAK_LOG), 1)), new ItemStack(Items.CHARCOAL), Optional.empty(), Optional.empty());
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, charcoal);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.CHARCOAL), 4));
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        // The top and the north side both marked input: the marked faces are tried in face order, so the top takes the logs and the north side, whose
        // capability holds fuel, is not reached while the top takes them. The other sides are any, and the output face stays the bottom.
        helper.assertTrue(WorkshopBoardActions.setSide(player, level, workshop, furnace, Direction.UP, MachineSide.INPUT)
                == WorkshopBoardActions.Outcome.DONE, "The owner sets the top side to input");
        helper.assertTrue(WorkshopBoardActions.setSide(player, level, workshop, furnace, Direction.NORTH, MachineSide.INPUT)
                == WorkshopBoardActions.Outcome.DONE, "The owner sets the north side to input");

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity found = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(!found.getItem(1).is(Items.OAK_LOG), "No log goes into the fuel slot, it holds " + found.getItem(1));
            int logs = countAll(helper, golem, found, Items.OAK_LOG);
            int coal = countAll(helper, golem, found, Items.CHARCOAL);
            helper.assertTrue(logs + coal == 8, "The logs and the charcoal add up to eight: " + logs + " logs, " + coal + " charcoal");
        });
        helper.runAfterDelay(300, () -> WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 2)));
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL) == 4,
                "Four charcoal are delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL)));
    }

    /**
     * A glass order for a furnace with no fuel stays open, far beyond the former 60 second limit, and the order shows its batch processing without a
     * problem. Once fuel comes, the order finishes by itself.
     */
    public static void unfuelledFurnaceWaitsAndResumes(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        MachineRecipe noLimit = new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 1)), new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
        GolemEntity golem = glassGolem(helper, 2, 0, noLimit);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        UUID[] order = new UUID[1];
        helper.runAfterDelay(5, () -> order[0] = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(),
                Optional.of(player.getUUID())).order().orElseThrow().id());
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));

        helper.runAfterDelay(300, () -> {
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            Order found = current.order(order[0]).orElseThrow();
            helper.assertTrue(OrderAccounting.stateOf(level, current, found) == OrderAccounting.State.PROCESSING,
                    "The order shows its batch processing, it is " + OrderAccounting.stateOf(level, current, found));
            helper.assertTrue(!done(level, workshop.id(), order[0]), "The order is still open before fuel arrives");
        });
        // 1500 ticks are 75 seconds, beyond the former default limit of 60
        helper.runAfterDelay(1500, () -> {
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            MachineBatch batch = Workshops.of(level).batchAt(key).orElseThrow(() -> new AssertionError("The batch still waits in the furnace"));
            helper.assertTrue(batch.claim() == 2, "The waiting batch still claims its glass, it is " + batch);
            helper.assertTrue(!done(level, workshop.id(), order[0]) && current.order(order[0]).isPresent(),
                    "The order is still open after the wait");
            OrderAccounting.State state = OrderAccounting.stateOf(level, current, current.order(order[0]).orElseThrow());
            helper.assertTrue(state == OrderAccounting.State.PROCESSING, "The order shows its batch processing, it is " + state);
            helper.assertTrue(!state.needsAction(), "A waiting machine is not a problem");
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 2));
        });
        helper.succeedWhen(() -> helper.assertTrue(done(level, workshop.id(), order[0]), "The order finishes once the furnace has fuel"));
    }

    /**
     * Two marked furnaces: the first has no fuel, the second holds coal, and ten glass are wanted, more than one batch of eight. The first furnace
     * takes the first batch of eight and waits; meanwhile the golem uses the second furnace for the remaining two and delivers them. The first
     * furnace's batch stays counted as on its way and blocks no other work; once the player fuels the first furnace too, all ten glass arrive.
     */
    public static void otherMachineKeepsWorkingWhileOneWaitsForFuel(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        int total = 10;
        GolemEntity golem = glassGolem(helper, total, total);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS,
                WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        WorkshopNoFuelGameTests.second(helper).setItem(1, new ItemStack(Items.COAL, 8));
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.GLASS), total));
        GlobalPos firstKey = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity first = WorkshopMachineRunGameTests.furnace(helper);
            AbstractFurnaceBlockEntity second = WorkshopNoFuelGameTests.second(helper);
            int sand = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND)
                    + CraftingGameTests.countPouch(golem, Items.SAND) + first.getItem(0).getCount() + second.getItem(0).getCount();
            int glass = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)
                    + CraftingGameTests.countPouch(golem, Items.GLASS) + first.getItem(2).getCount() + second.getItem(2).getCount();
            helper.assertTrue(sand + glass == total, "The ten glass are conserved at every tick: " + sand + " sand, " + glass + " glass");
        });
        // 1200 ticks are 60 seconds; the second furnace makes its two glass long before, while the first still waits without fuel
        helper.runAfterDelay(1200, () -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                    "The second furnace makes glass while the first waits, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(1).isEmpty(), "The first furnace still has no fuel");
            MachineBatch first = Workshops.of(level).batchAt(firstKey).orElseThrow(() -> new AssertionError("The first furnace holds its batch"));
            helper.assertTrue(first.claim() == 8, "The first furnace holds the first batch of eight, it is " + first);
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) < total,
                    "Not all glass is made before the first furnace is fuelled");
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 16));
        });
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == total,
                "All ten glass are delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)));
    }

    /**
     * A furnace with no fuel holds a glass order. A hopper beside it, fed from a chest of coal, is put there later: the hopper fills the fuel slot,
     * the furnace burns, and the batch finishes with no help from a golem.
     */
    public static void hopperFedFuelEndsTheWait(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        // Four glass are wanted, so the golem still needs a machine while the furnace waits without fuel
        GolemEntity golem = glassGolem(helper, 4, 4);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.GLASS), 4));

        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(Workshops.of(level).batchAt(key).isPresent(), "The batch is in the furnace");
            helper.setBlock(HOPPER_POS, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
            helper.setBlock(HOPPER_CHEST_POS, Blocks.CHEST);
            ((Container) level.getBlockEntity(helper.absolutePos(HOPPER_CHEST_POS))).setItem(0, new ItemStack(Items.COAL, 8));
        });
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 4,
                "The hopper's fuel ends the wait, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)));
    }

    /**
     * A stick burns for five seconds only, so the furnace runs out of fuel in the middle of its batch. The batch stays in the furnace. Coal from the
     * player ends the wait, and the three glass come out.
     */
    public static void fuelRunningOutMidBatchWaitsAndResumes(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 3, 3);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.GLASS), 3));
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.STICK, 1));
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));

        helper.runAfterDelay(600, () -> {
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(1).isEmpty(), "The stick has burned out");
            helper.assertTrue(Workshops.of(level).batchAt(key).isPresent(), "The batch stays in the furnace");
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 2));
        });
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 3,
                "Three glass are delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)));
    }

    /**
     * An empty bucket in a furnace's fuel slot is no fuel. A board golem with a glass order and a lone crafting golem with an iron order both keep
     * their batch: the bucket stays in the fuel slot, no golem takes it or inserts anything else into that slot, and the coal in the chest is never
     * touched. Once the player replaces the bucket with coal, both orders finish by themselves.
     */
    public static void bucketInFuelSlotWaitsAndIsUntouched(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();

        // The board scene: a glass golem with sand and coal in its sorted chest, the furnace marked and its fuel slot holding a bucket
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2), new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity boardGolem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, boardGolem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(boardGolem), WorkshopMachineRunGameTests.FURNACE_POS);
        AbstractFurnaceBlockEntity boardFurnace = WorkshopMachineRunGameTests.furnace(helper);
        boardFurnace.setItem(1, new ItemStack(Items.BUCKET, 1));
        UUID[] order = new UUID[1];
        helper.runAfterDelay(5, () -> order[0] = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(),
                Optional.of(player.getUUID())).order().orElseThrow().id());

        // The lone scene beside it: a golem without a board, iron from raw iron in a furnace linked as its workstation, a bucket in the fuel slot
        for (int x = 9; x <= 13; x++) {
            for (int z = 0; z <= 3; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
            }
        }
        helper.setBlock(SELF_SUPPLY_POS, Blocks.CHEST);
        helper.setBlock(SELF_DEPOSIT_POS, Blocks.CHEST);
        WorkshopMachineGameTests.placeFurnace(helper, SELF_FURNACE_POS);
        List<ContainerLink> selfLinks = List.of(
                new ContainerLink(helper.absolutePos(SELF_SUPPLY_POS), Direction.UP, ContainerRole.SUPPLY),
                new ContainerLink(helper.absolutePos(SELF_DEPOSIT_POS), Direction.UP, ContainerRole.DEPOSIT));
        MachineRecipe iron = new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)), new ItemStack(Items.IRON_INGOT), Optional.empty(), Optional.empty());
        GolemEntity lone = WorkshopNoFuelGameTests.golemWith(helper, SELF_GOLEM_POS, selfLinks, iron);
        lone.setWorkstation(helper.absolutePos(SELF_FURNACE_POS));
        ((Container) level.getBlockEntity(helper.absolutePos(SELF_SUPPLY_POS))).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        ((Container) level.getBlockEntity(helper.absolutePos(SELF_SUPPLY_POS))).setItem(1, new ItemStack(Items.COAL, 4));
        helper.assertTrue(MessageSetCraftTarget.apply(lone, 1, false), "The lone golem takes the target of one iron ingot");
        AbstractFurnaceBlockEntity loneFurnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(helper.absolutePos(SELF_FURNACE_POS));
        loneFurnace.setItem(1, new ItemStack(Items.BUCKET, 1));
        boolean[] replaced = {false};

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity boardFound = WorkshopMachineRunGameTests.furnace(helper);
            AbstractFurnaceBlockEntity loneFound = (AbstractFurnaceBlockEntity) level.getBlockEntity(helper.absolutePos(SELF_FURNACE_POS));
            if (!replaced[0]) {
                helper.assertTrue(boardFound.getItem(1).is(Items.BUCKET) && boardFound.getItem(1).getCount() == 1,
                        "The bucket stays in the board furnace's fuel slot, it holds " + boardFound.getItem(1));
                helper.assertTrue(loneFound.getItem(1).is(Items.BUCKET) && loneFound.getItem(1).getCount() == 1,
                        "The bucket stays in the lone furnace's fuel slot, it holds " + loneFound.getItem(1));
            }
            helper.assertTrue(countAll(helper, boardGolem, boardFound, Items.BUCKET) == (replaced[0] ? 0 : 1),
                    "The board scene has no bucket but the one in the fuel slot: " + countAll(helper, boardGolem, boardFound, Items.BUCKET));
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL) == 10
                            && CraftingGameTests.countPouch(boardGolem, Items.COAL) == 0,
                    "The board golem never takes coal from the chest, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL));
            helper.assertTrue(CraftingGameTests.countIn(helper, SELF_SUPPLY_POS, Items.COAL) == 4
                            && CraftingGameTests.countPouch(lone, Items.COAL) == 0,
                    "The lone golem never takes coal from its chest, the chest holds "
                            + CraftingGameTests.countIn(helper, SELF_SUPPLY_POS, Items.COAL));
            helper.assertTrue(countAll(helper, lone, loneFound, Items.BUCKET) == (replaced[0] ? 0 : 1),
                    "The lone scene has no bucket but the one in the fuel slot: " + countAll(helper, lone, loneFound, Items.BUCKET));
        });

        helper.runAfterDelay(600, () -> {
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            Order found = current.order(order[0]).orElseThrow();
            helper.assertTrue(!found.finished(), "The board order waits for fuel before it is replaced");
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(0).is(Items.SAND), "The furnace holds the sand for the glass run");
            helper.assertTrue(lone.getOwnBatch() != null, "The lone golem keeps its batch in the furnace");
            // The player replaces the buckets with coal
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 2));
            loneFurnace.setItem(1, new ItemStack(Items.COAL, 2));
            replaced[0] = true;
        });

        helper.succeedWhen(() -> {
            helper.assertTrue(done(level, workshop.id(), order[0]) && CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                    "The board order finishes with two glass, it has " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
            helper.assertTrue(CraftingGameTests.countIn(helper, SELF_DEPOSIT_POS, Items.IRON_INGOT) == 1 && lone.getCraftAmount() == 0,
                    "The lone order finishes with one iron ingot, it has " + CraftingGameTests.countIn(helper, SELF_DEPOSIT_POS, Items.IRON_INGOT));
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL) == 10
                            && CraftingGameTests.countIn(helper, SELF_SUPPLY_POS, Items.COAL) == 4,
                    "No golem took the coal from the chests");
        });
    }

    /**
     * A crafting golem loaded from an older save carries coal in its pouch, with no run or order for it, while its workshop's saved machine still has
     * the old fuel target and fuel side marks. The old fuel claim of MachineFuel was in memory only and CraftPurpose had no fuel purpose, so the pouch
     * is all the old save holds of the fuel. Loaded through the real save path, the golem brings the coal back to the chest, the furnace's fuel slot
     * stays empty, nothing is lost or duplicated, and the golem then takes a new order for planks and finishes it.
     */
    public static void legacyPouchCoalReturnsAndGolemTakesNewWork(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, WorkshopMachineRunGameTests.CHEST_POS, new ItemStack(Items.COAL, 6), new ItemStack(Items.OAK_LOG, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        ItemStack planksTablet = CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null);
        GolemEntity original = CraftingGameTests.craftingGolem(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, planksTablet);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, original);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(original), WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS), new BlockPos(2, 2, 2));

        // The workshop as an older save holds it: a fuel target on the marked furnace and a FUEL side mark become no fuel and no mark
        Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
        CompoundTag workshopTag = (CompoundTag) Workshop.CODEC.encodeStart(NbtOps.INSTANCE, current).getOrThrow();
        ListTag parts = (ListTag) workshopTag.get("parts");
        CompoundTag machine = null;
        for (int index = 0; index < parts.size(); index++) {
            CompoundTag part = (CompoundTag) parts.get(index);
            if (part.get("machine") instanceof CompoundTag data) {
                machine = data;
                break;
            }
        }
        helper.assertTrue(machine != null, "The marked furnace is saved with machine data");
        CompoundTag sides = machine.get("sides") instanceof CompoundTag savedSides ? savedSides : new CompoundTag();
        sides.putString("up", "input");
        sides.putString("down", "output");
        sides.putString("north", "fuel");
        machine.put("sides", sides);
        CompoundTag fuel = new CompoundTag();
        fuel.putString("item", "minecraft:coal");
        fuel.putInt("amount", 4);
        machine.put("fuel", fuel);
        var parsedWorkshop = Workshop.CODEC.parse(NbtOps.INSTANCE, workshopTag);
        helper.assertTrue(parsedWorkshop.result().isPresent(), "The old workshop data loads: "
                + parsedWorkshop.error().map(Object::toString).orElse(""));
        Workshop legacy = parsedWorkshop.result().orElseThrow();
        Workshops.of(level).put(legacy);
        BlockPos furnacePos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        helper.assertTrue(legacy.partAt(furnacePos).flatMap(WorkshopPart::machine).map(found -> found.sideOf(Direction.NORTH) == MachineSide.ANY
                && found.sideOf(Direction.UP) == MachineSide.INPUT && found.sideOf(Direction.DOWN) == MachineSide.OUTPUT).orElse(false),
                "The old fuel side loads as any and the input and output sides are kept");

        // The golem as an older save holds it: coal in its pouch, no run and no machine batch for it
        original.getPouch().insert(new ItemStack(Items.COAL, 4));
        helper.assertTrue(CraftingGameTests.countPouch(original, Items.COAL) == 4, "The golem carries the old fuel in its pouch");
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        original.saveWithoutId(output);
        CompoundTag golemTag = output.buildResult();
        helper.assertTrue(golemTag.contains("CraftPouch"), "The saved golem keeps its pouch");
        helper.assertTrue(!golemTag.contains("CraftRun") && !golemTag.contains("OwnBatch"), "The old save holds no run or batch for the fuel");
        double originalX = original.getX();
        double originalY = original.getY();
        double originalZ = original.getZ();
        original.discard();
        // The entity is loaded before it joins the level, as a chunk load does, so the level indexes it under the saved id
        GolemEntity golem = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(golem != null, "The saved golem is created for loading");
        golem.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), golemTag));
        golem.snapTo(originalX, originalY, originalZ, golem.getYRot(), golem.getXRot());
        level.addFreshEntity(golem);
        helper.assertTrue(CraftingGameTests.countPouch(golem, Items.COAL) == 4 && golem.getCraftRun() == null,
                "The loaded golem carries four coal and no run, pouch " + CraftingGameTests.countPouch(golem, Items.COAL));
        helper.assertTrue(golem.workshop().equals(Optional.of(workshop.id())), "The loaded golem is a member of its old workshop");
        helper.assertTrue(!golem.getTablet().isEmpty() && golem.getJob().isPresent(), "The loaded golem keeps its tablet and job, tablet " + golem.getTablet()
                + ", job " + golem.getJob());

        UUID[] order = new UUID[1];
        boolean[] tookNewWork = {false};
        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity found = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(countAll(helper, golem, found, Items.COAL) == 10,
                    "The coal is conserved at every tick: " + countAll(helper, golem, found, Items.COAL) + " of 10");
            helper.assertTrue(found.getItem(1).isEmpty(), "The furnace's fuel slot stays empty, it holds " + found.getItem(1));
            helper.assertTrue(found.getItem(0).isEmpty(), "The furnace's input stays empty, it holds " + found.getItem(0));
            if (golem.getCraftRun() != null) {
                tookNewWork[0] = true;
            }
        });
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(golem.getPouch().isEmpty() && CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL) == 10,
                    "The carried coal is back in storage, the pouch holds " + golem.getPouch().stacks() + " and the chest has "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL));
            helper.assertTrue(golem.getCraftRun() == null, "The golem starts no run for the returned coal");
            WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.OAK_PLANKS), 4, Optional.empty(),
                    Optional.of(player.getUUID()));
            helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "The new planks order is placed, got " + placed.result()
                    + ", tablet " + golem.getTablet());
            order[0] = placed.order().orElseThrow().id();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(done(level, workshop.id(), order[0]) && tookNewWork[0], "The golem takes the new order and finishes it");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.OAK_PLANKS) == 4
                            && CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.OAK_LOG) == 0,
                    "Four planks are delivered from the log, the chest has "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.OAK_PLANKS) + " planks");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL) == 10 && golem.getPouch().isEmpty(),
                    "The ten coal stay in storage");
        });
    }

    /**
     * Saves from before the fuel was removed still load: the fuel target of a machine is ignored, and a FUEL side mark becomes ANY, which is no mark.
     */
    public static void legacyFuelDataLoads(GameTestHelper helper) {
        CompoundTag sides = new CompoundTag();
        sides.putString("up", "input");
        sides.putString("down", "output");
        sides.putString("north", "fuel");
        sides.putString("east", "fuel");
        CompoundTag fuel = new CompoundTag();
        fuel.putString("item", "minecraft:coal");
        fuel.putInt("amount", 4);
        CompoundTag saved = new CompoundTag();
        saved.putString("block", "minecraft:furnace");
        saved.put("sides", sides);
        saved.put("fuel", fuel);

        Machine machine = Machine.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(machine.sideOf(Direction.UP) == MachineSide.INPUT, "The input side is kept, it is " + machine.sideOf(Direction.UP));
        helper.assertTrue(machine.sideOf(Direction.DOWN) == MachineSide.OUTPUT, "The output side is kept, it is " + machine.sideOf(Direction.DOWN));
        helper.assertTrue(machine.sideOf(Direction.NORTH) == MachineSide.ANY && machine.sideOf(Direction.EAST) == MachineSide.ANY,
                "A FUEL side mark becomes no mark");
        helper.assertTrue(machine.sides().size() == 2, "Only the two marks that remain are kept, there are " + machine.sides().size());
        helper.assertTrue(MachineSide.CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("fuel")).getOrThrow() == MachineSide.ANY,
                "The FUEL role is read as ANY");
        helper.succeed();
    }

    /**
     * An order is cancelled while its furnace waits for fuel. At every tick the sand and the glass are accounted for, in storage, in the golem's pouch or
     * in the furnace. Once fuel comes, the batch finishes and the glass goes to storage: nothing is lost.
     */
    public static void cancelWhileWaitingKeepsEveryItem(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 2, 0);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        UUID[] order = new UUID[1];
        helper.runAfterDelay(5, () -> order[0] = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(),
                Optional.of(player.getUUID())).order().orElseThrow().id());

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity found = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(countAll(helper, golem, found, Items.SAND) + countAll(helper, golem, found, Items.GLASS) == 2,
                    "Sand and glass are accounted for at every tick: " + countAll(helper, golem, found, Items.SAND) + " sand, "
                            + countAll(helper, golem, found, Items.GLASS) + " glass");
        });
        helper.runAfterDelay(300, () -> WorkshopOrders.cancel(level, workshop.id(), order[0]));
        helper.runAfterDelay(600, () -> WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 2)));
        helper.succeedWhen(() -> {
            AbstractFurnaceBlockEntity found = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(countAll(helper, golem, found, Items.SAND) == 0, "The sand is smelted or stored");
            helper.assertTrue(countAll(helper, golem, found, Items.GLASS) == 2, "Both glass are in storage, there are "
                    + countAll(helper, golem, found, Items.GLASS));
        });
    }

    /**
     * A stock target for glass keeps its batch in the unfuelled furnace, and the target is met once the player fuels the furnace.
     */
    public static void stockTargetWaitsForFuelAndResumes(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 2, 2);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.GLASS), 2));

        helper.runAfterDelay(300, () -> {
            boolean waiting = Workshops.of(level).batchesOf(workshop.id()).stream()
                    .anyMatch(batch -> batch.purpose() instanceof CraftPurpose.Stock);
            helper.assertTrue(waiting, "The stock batch is in the furnace");
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 2));
        });
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                "The stock target is met, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)));
    }

    /**
     * An order is cancelled while its furnace waits without fuel: the ingredients stay in the machine and it stays occupied, and no golem is tied to
     * it. The player clearing the machine then frees it and gets the ingredients; nothing is lost or duplicated.
     */
    public static void cancelLeavesBatchThenClearFreesMachine(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 2, 0);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), furnace);
        boolean[] cancelled = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND)
                            + WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS) == 2,
                    "The two glass are conserved at every tick");
            if (!cancelled[0] && Workshops.of(level).batchAt(key).isPresent()
                    && WorkshopMachineRunGameTests.furnace(helper).getItem(0).getCount() == 2) {
                cancelled[0] = true;
                WorkshopOrders.cancel(level, workshop.id(), order);
                helper.assertTrue(Workshops.of(level).batchAt(key).isPresent(), "Cancelling leaves the batch and ingredients in the machine");
            }
        });
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(cancelled[0], "The order was cancelled while its batch waited");
            helper.assertTrue(Workshops.of(level).batchAt(key).isPresent(), "The cancelled order's batch still occupies the machine");
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(0).getCount() == 2, "The ingredients stay in the machine");
            helper.assertTrue(golem.getCraftRun() == null, "No golem is tied to the cancelled order, it has run " + golem.getCraftRun());
            helper.assertTrue(Workshops.of(level).get(workshop.id()).orElseThrow().order(order).isEmpty(), "The order is gone");
            MachineBatches.Cleared cleared = MachineBatches.clear(level, furnace, player).orElseThrow();
            helper.assertTrue(cleared.inputsTaken() == 2, "Clearing takes the two sand out, it reports " + cleared);
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "The cleared batch is gone and the machine is free");
            helper.assertTrue(player.getInventory().countItem(Items.SAND) == 2, "The player has the two sand");
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(0).isEmpty(), "The furnace's input is empty");
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND) == 2
                    && WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS) == 0, "Both glass are still conserved");
            helper.assertTrue(golem.getCraftRun() == null, "The golem stays free");
            helper.succeed();
        });
    }

    /**
     * A long-waiting batch stays counted as on its way: after 75 seconds without fuel the stock target is still claimed by the first furnace, and the
     * free, fuelled second furnace is not used to start the same work again. Once the first furnace is fuelled the target is met.
     */
    public static void longWaitingBatchIsNotStartedAgain(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 2, 2);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS,
                WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        WorkshopNoFuelGameTests.second(helper).setItem(1, new ItemStack(Items.COAL, 8));
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.GLASS), 2));
        GlobalPos firstKey = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        GlobalPos secondKey = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.SECOND_FURNACE_POS));

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity first = WorkshopMachineRunGameTests.furnace(helper);
            AbstractFurnaceBlockEntity second = WorkshopNoFuelGameTests.second(helper);
            int sand = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND)
                    + CraftingGameTests.countPouch(golem, Items.SAND) + first.getItem(0).getCount() + second.getItem(0).getCount();
            int glass = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)
                    + CraftingGameTests.countPouch(golem, Items.GLASS) + first.getItem(2).getCount() + second.getItem(2).getCount();
            helper.assertTrue(sand + glass == 2, "The two glass are conserved at every tick: " + sand + " sand, " + glass + " glass");
        });
        // 1500 ticks are 75 seconds, beyond the former 60 second default limit
        helper.runAfterDelay(1500, () -> {
            MachineBatch batch = Workshops.of(level).batchAt(firstKey).orElseThrow(() -> new AssertionError("The batch still waits in the first furnace"));
            helper.assertTrue(batch.claim() == 2, "The long-waiting batch still claims its two glass, it is " + batch);
            helper.assertTrue(Workshops.of(level).batchAt(secondKey).isEmpty(), "The same work is not started again in the free second furnace");
            helper.assertTrue(WorkshopNoFuelGameTests.second(helper).getItem(0).isEmpty()
                            && WorkshopNoFuelGameTests.second(helper).getItem(2).isEmpty(), "The second furnace has not been fed or made anything");
            helper.assertTrue(WorkshopNoFuelGameTests.second(helper).getItem(1).getCount() == 8, "The second furnace's coal is untouched");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 0,
                    "No glass is delivered before the first furnace is fuelled");
            helper.assertTrue(MachineBatches.claimedForStock(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS),
                    new ItemStack(Items.GLASS)) == 2, "The stock target counts the batch as on its way");
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                    "Both glass are delivered once the first furnace is fuelled, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch is left");
        });
    }

    /**
     * While one order's furnace waits without fuel, the golem does another order in the free second furnace and finishes it. The waiting order stays
     * open and processing with its claim, and finishes too once its furnace is fuelled. Nothing is lost or duplicated.
     */
    public static void golemDoesOtherOrdersWhileOneMachineWaits(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 2, 0);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS,
                WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        WorkshopNoFuelGameTests.second(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID firstOrder = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        UUID secondOrder = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        GlobalPos firstKey = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity first = WorkshopMachineRunGameTests.furnace(helper);
            AbstractFurnaceBlockEntity second = WorkshopNoFuelGameTests.second(helper);
            int sand = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND)
                    + CraftingGameTests.countPouch(golem, Items.SAND) + first.getItem(0).getCount() + second.getItem(0).getCount();
            int glass = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)
                    + CraftingGameTests.countPouch(golem, Items.GLASS) + first.getItem(2).getCount() + second.getItem(2).getCount();
            helper.assertTrue(sand + glass == 2, "The two glass are conserved at every tick: " + sand + " sand, " + glass + " glass");
        });
        helper.runAfterDelay(1000, () -> {
            helper.assertTrue(done(level, workshop.id(), secondOrder), "The second order is finished by the free second furnace");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 1,
                    "One glass is delivered while the first order waits");
            helper.assertTrue(!done(level, workshop.id(), firstOrder), "The first order still waits for its unfuelled furnace");
            helper.assertTrue(Workshops.of(level).batchAt(firstKey).map(batch -> batch.claim() == 1).orElse(false),
                    "The waiting batch still claims its glass");
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(1).isEmpty(), "The first furnace still has no fuel");
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            Order open = current.order(firstOrder).orElseThrow();
            helper.assertTrue(OrderAccounting.stateOf(level, current, open) == OrderAccounting.State.PROCESSING,
                    "The waiting order shows processing, it is " + OrderAccounting.stateOf(level, current, open));
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(done(level, workshop.id(), secondOrder) && done(level, workshop.id(), firstOrder), "Both orders are finished");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                    "Both glass are delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
        });
    }

    private static MachineRecipe glassWithLimit(int seconds) {
        return new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 1)), new ItemStack(Items.GLASS), Optional.of(seconds), Optional.empty());
    }

    /**
     * A glass order in a furnace whose tablet has a five-second time limit and no fuel. When the limit passes the batch is interrupted at once:
     * the sand goes back to storage, the furnace is free, the order is cancelled with one notice, and it does not start again. Nothing is lost or
     * duplicated.
     */
    public static void orderInterruptedByTimeLimit(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 1, 0, glassWithLimit(5));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Order placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow();

        helper.onEachTick(() -> helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND)
                        + WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS) == 1,
                "The glass is conserved at every tick"));
        helper.runAfterDelay(400, () -> {
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            helper.assertTrue(current.order(placed.id()).isEmpty() && current.finishedOrder(placed.id()).isEmpty(),
                    "The interrupted order is cancelled and not restarted");
            helper.assertTrue(current.orders().isEmpty() && Workshops.of(level).batchesOf(workshop.id()).isEmpty(),
                    "No order and no batch are left");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND) == 1,
                    "The sand is back in storage, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND));
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(0).isEmpty()
                    && WorkshopMachineRunGameTests.furnace(helper).getItem(2).isEmpty(), "The furnace is empty and free");
            helper.assertTrue(OrderMessages.interruptionNoticesOf(placed.id()) == 1, "The player gets one interruption notice, got "
                    + OrderMessages.interruptionNoticesOf(placed.id()));
            helper.assertTrue(golem.getCraftRun() == null, "The golem is free, it has run " + golem.getCraftRun());
            helper.runAfterDelay(300, () -> {
                helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty()
                        && Workshops.of(level).get(workshop.id()).orElseThrow().orders().isEmpty(),
                        "The order does not restart by itself");
                helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND) == 1,
                        "The sand stays in storage");
                helper.succeed();
            });
        });
    }

    /**
     * With a fifteen-second limit, a furnace burning sticks makes one glass and then stalls. The golem collects that partial result as usual; when the
     * limit passes the remaining sand goes back to storage, the order is cancelled with one notice, and the glass that was made is still there.
     */
    public static void timeLimitInterruptionKeepsPartialResults(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 2, 0, glassWithLimit(15));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.STICK, 3));
        Order placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow();

        helper.onEachTick(() -> helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND)
                        + WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS) == 2,
                "Sand and glass add up to two at every tick"));
        helper.runAfterDelay(900, () -> {
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            helper.assertTrue(current.order(placed.id()).isEmpty(), "The order is cancelled after the interruption");
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "The batch is gone");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 1,
                    "The one glass made before the stall is kept, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND) == 1,
                    "The remaining sand went back to storage, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND));
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(0).isEmpty()
                    && WorkshopMachineRunGameTests.furnace(helper).getItem(2).isEmpty(), "The furnace is empty");
            helper.assertTrue(OrderMessages.interruptionNoticesOf(placed.id()) == 1, "The player gets one interruption notice");
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND) == 1
                    && WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS) == 1, "Nothing is lost or duplicated");
            helper.succeed();
        });
    }

    /**
     * A glass stock target with a three-second limit and two unfuelled furnaces. After the first furnace is interrupted, the free second furnace is used
     * at once while the first is backing off, and the target retries without a tight loop: no two batches run back to back, and each lasts about the
     * limit. Nothing is lost or duplicated.
     */
    public static void stockTargetBacksOffAndUsesOtherMachine(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 1, 1, glassWithLimit(3));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS,
                WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.GLASS), 1));
        BlockPos firstAbs = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);

        List<String> starts = new ArrayList<>();
        List<Long> startTicks = new ArrayList<>();
        List<Long> endTicks = new ArrayList<>();
        boolean[] present = {false};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) {
                return;
            }
            int sand = WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND);
            int glass = WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS);
            helper.assertTrue(sand + glass == 1, "The glass is conserved at every tick: " + sand + " sand, " + glass + " glass");
            List<MachineBatch> batches = Workshops.of(level).batchesOf(workshop.id());
            if (!batches.isEmpty() && !present[0]) {
                present[0] = true;
                starts.add(batches.getFirst().machine().pos().equals(firstAbs) ? "first" : "second");
                startTicks.add(level.getGameTime());
            } else if (batches.isEmpty() && present[0]) {
                present[0] = false;
                endTicks.add(level.getGameTime());
            }
        });
        helper.runAfterDelay(650, () -> {
            // The test may tick its per-tick check once more in the same tick: stop it before the test ends and its area is cleared
            done[0] = true;
            helper.assertTrue(starts.size() >= 3, "The stock target tries again after the backoff, starts were " + starts + " at " + startTicks
                    + " ending " + endTicks);
            helper.assertTrue(starts.get(0).equals("first"), "The first batch goes to the first furnace");
            helper.assertTrue(starts.get(1).equals("second"), "While the first machine backs off, the other free machine is used at once");
            helper.assertTrue(startTicks.get(1) - endTicks.get(0) < MachineBatches.INTERRUPT_BACKOFF_TICKS,
                    "The second machine does not wait for the first machine's backoff");
            helper.assertTrue(starts.size() <= 7, "No tight loop of loading and unloading, there were " + starts.size() + " batches in 650 ticks");
            for (int index = 0; index < endTicks.size(); index++) {
                long duration = endTicks.get(index) - startTicks.get(index);
                helper.assertTrue(duration >= 40, "Each batch runs for about its time limit, batch " + index + " lasted " + duration + " ticks");
            }
            helper.succeed();
        });
    }

    /**
     * A five-second limit with the storage chest full: when the batch is interrupted the sand cannot go back, so it stays in the furnace. The batch
     * still ends and the order is cancelled with one notice; nothing is lost or duplicated.
     */
    public static void timeLimitInterruptionWithFullStorageKeepsIngredients(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 1, 0, glassWithLimit(5));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Order placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow();
        boolean[] filled = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND)
                    + WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS) == 1, "The glass is conserved at every tick");
            if (!filled[0] && !Workshops.of(level).batchesOf(workshop.id()).isEmpty()) {
                filled[0] = true;
                Container chest = (Container) level.getBlockEntity(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS));
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    chest.setItem(slot, new ItemStack(Items.STONE, 64));
                }
            }
        });
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(filled[0], "The chest was filled while the batch ran");
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "The batch ended");
            helper.assertTrue(Workshops.of(level).get(workshop.id()).orElseThrow().order(placed.id()).isEmpty(), "The order was cancelled");
            helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(0).is(Items.SAND)
                            && WorkshopMachineRunGameTests.furnace(helper).getItem(0).getCount() == 1,
                    "The sand stays in the furnace because storage is full, the furnace holds " + WorkshopMachineRunGameTests.furnace(helper).getItem(0));
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND) == 0,
                    "No sand went into the full chest");
            helper.assertTrue(OrderMessages.interruptionNoticesOf(placed.id()) == 1, "The player gets one interruption notice");
            helper.succeed();
        });
    }

    /**
     * A slow furnace that gives a new result within its fifteen-second limit is not interrupted: the four-glass order is delivered normally and no
     * interruption notice is sent.
     */
    public static void slowMachineWithinTimeLimitIsNotInterrupted(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper, 4, 0, glassWithLimit(15));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        Order placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 4, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow();

        helper.onEachTick(() -> helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND)
                        + WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS) == 4,
                "The four glass are conserved at every tick"));
        helper.succeedWhen(() -> {
            helper.assertTrue(done(level, workshop.id(), placed.id()), "The slow furnace finishes the order within its time limit");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 4,
                    "All four glass are delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
            helper.assertTrue(OrderMessages.interruptionNoticesOf(placed.id()) == 0, "No interruption notice is sent");
        });
    }

    /**
     * An unloaded machine's batch does not age: the loaded time stays at zero while its chunk is not loaded, so even a one-second limit does not
     * expire. The batch is removed at the end so it does not stay in the save-wide data.
     */
    public static void unloadedMachineDoesNotCountTowardTimeLimit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GlobalPos far = GlobalPos.of(level.dimension(), helper.absolutePos(new BlockPos(300000, 64, 300000)));
        helper.assertTrue(!level.isLoaded(far.pos()), "The far machine chunk is not loaded");
        Workshops.of(level).putBatch(MachineBatch.started(UUID.randomUUID(), far, new CraftPurpose.Stock(BlockPos.ZERO),
                glassWithLimit(1), 1));
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(!level.isLoaded(far.pos()), "The far machine chunk stays unloaded");
            MachineBatch still = Workshops.of(level).batchAt(far).orElseThrow(() -> new AssertionError("The unloaded batch is kept"));
            helper.assertTrue(still.loadedTicks() == 0, "Unloaded time does not count, the loaded ticks are " + still.loadedTicks());
            helper.assertTrue(!MachineBatches.limitExceeded(still), "The unloaded batch does not exceed its one second limit");
            Workshops.of(level).removeBatch(far);
            helper.succeed();
        });
    }

    /**
     * A furnace with no fuel does not block the glass run of the other furnace, which holds its own coal. The other furnace is marked first, so the
     * golem picks it for the glass.
     */
    public static void unfuelledMachineDoesNotBlockOtherWork(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.SECOND_FURNACE_POS,
                WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(Items.GLASS), 2));
        second(helper).setItem(1, new ItemStack(Items.COAL, 8));

        // The golem is idle for a while, with the first furnace unfuelled, and only then the sand comes for the glass run
        int[] tick = {0};
        boolean[] sandPlaced = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 200 && !sandPlaced[0]) {
                sandPlaced[0] = true;
                ((Container) level.getBlockEntity(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS))).setItem(0, new ItemStack(Items.SAND, 2));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(sandPlaced[0], "The sand is placed once the golem has been idle");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                    "The glass run is delivered although the other furnace has no fuel, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
        });
    }
}
