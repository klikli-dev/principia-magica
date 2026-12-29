// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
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
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.network.messages.MessageSetCraftTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of machines used only through their item capabilities and side marks, with real furnaces and a non-furnace machine: logs for charcoal go
 * to the input never the fuel slot, also after the furnace loads again and when its input is full; coal in a chest is never taken for fuel; only the
 * recipe's result is collected, not an empty bucket or foreign items; marked sides override the face order; a barrel works through capabilities; and a
 * furnace emptied by the player keeps its batch and conserves every item until the player clears it.
 */
public class MachineCapabilityGameTests {

    private static final Identifier FURNACE_ID = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    private static MachineRecipe charcoal() {
        return new MachineRecipe(FURNACE_ID, List.of(new MachineRecipe.Input(new ItemStack(Items.OAK_LOG), 1)),
                new ItemStack(Items.CHARCOAL), Optional.empty(), Optional.empty());
    }

    /**
     * The items of the kind in the chest, the golem's pouch and the furnace's slots.
     */
    private static int countMachine(GameTestHelper helper, GolemEntity golem, AbstractFurnaceBlockEntity furnace, Item item) {
        int total = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, item) + CraftingGameTests.countPouch(golem, item);
        for (int slot = 0; slot < furnace.getContainerSize(); slot++) {
            if (furnace.getItem(slot).is(item)) {
                total += furnace.getItem(slot).getCount();
            }
        }
        return total;
    }

    /**
     * The logs and charcoal across the golem's pouch, the given chests and every furnace slot.
     */
    private static int countLogsAndCharcoal(GameTestHelper helper, GolemEntity golem, AbstractFurnaceBlockEntity furnace,
                                            BlockPos... chests) {
        int total = CraftingGameTests.countPouch(golem, Items.OAK_LOG) + CraftingGameTests.countPouch(golem, Items.CHARCOAL);
        for (BlockPos chest : chests) {
            total += CraftingGameTests.countIn(helper, chest, Items.OAK_LOG) + CraftingGameTests.countIn(helper, chest, Items.CHARCOAL);
        }
        for (int slot = 0; slot < furnace.getContainerSize(); slot++) {
            ItemStack stack = furnace.getItem(slot);
            if (stack.is(Items.OAK_LOG) || stack.is(Items.CHARCOAL)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /**
     * Checks the furnace's fuel slot at this tick: it holds only charcoal, never grows, and shrinks only while the furnace burns. Returns the fuel
     * charcoal counted as burned so far.
     */
    private static int checkFuelSlot(GameTestHelper helper, BlockPos furnaceRel, AbstractFurnaceBlockEntity furnace, int previousFuel,
                                     int burned) {
        ItemStack fuel = furnace.getItem(1);
        helper.assertTrue(fuel.isEmpty() || fuel.is(Items.CHARCOAL), "The fuel slot holds only charcoal, it holds " + fuel);
        int count = fuel.is(Items.CHARCOAL) ? fuel.getCount() : 0;
        helper.assertTrue(count <= previousFuel, "No golem puts charcoal into the fuel slot, it went from " + previousFuel + " to " + count);
        if (count < previousFuel) {
            helper.assertTrue(previousFuel - count == 1, "The fuel slot loses one charcoal at a time, it went from " + previousFuel + " to " + count);
            helper.assertTrue(helper.getBlockState(furnaceRel).getValue(AbstractFurnaceBlock.LIT),
                    "Charcoal leaves the fuel slot only by burning, the furnace is not lit");
            burned += previousFuel - count;
        }
        return burned;
    }

    /**
     * Runs a charcoal order on a board with charcoal as the furnace's fuel and unmarked sides: the order finishes, the golems never take the fuel
     * charcoal (the fuel slot only shrinks by burning), and logs and charcoal add up at every tick.
     */
    public static void charcoalFuelOnBoardIsNotCollected(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.CHARCOAL}, 4),
                new ItemStack(Items.OAK_LOG, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, charcoal());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.CHARCOAL, 1));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.CHARCOAL), 4, Optional.empty(),
                Optional.of(player.getUUID())).order().orElseThrow().id();
        int[] fuel = {1};
        int[] burned = {0};

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity furnace = WorkshopMachineRunGameTests.furnace(helper);
            burned[0] = checkFuelSlot(helper, WorkshopMachineRunGameTests.FURNACE_POS, furnace, fuel[0], burned[0]);
            fuel[0] = furnace.getItem(1).is(Items.CHARCOAL) ? furnace.getItem(1).getCount() : 0;
            int total = countLogsAndCharcoal(helper, golem, furnace, WorkshopMachineRunGameTests.CHEST_POS);
            helper.assertTrue(total == 5 - burned[0], "Logs and charcoal add up to the start minus the burned fuel: " + total + " of "
                    + (5 - burned[0]));
        });
        helper.succeedWhen(() -> {
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            Order found = current.order(order).or(() -> current.finishedOrder(order)).orElseThrow();
            helper.assertTrue(found.finished(), "The charcoal order finishes, it is " + found);
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL) == 4,
                    "Four charcoal are delivered, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL));
        });
    }

    /**
     * The same charcoal order for a lone golem without a board, with charcoal as the furnace's fuel and unmarked sides: the target reaches zero, the
     * charcoal is delivered, and the golems never take the fuel charcoal (the fuel slot only shrinks by burning), with logs and charcoal adding up
     * at every tick.
     */
    public static void charcoalFuelWithoutBoardIsNotCollected(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos deposit = new BlockPos(3, 2, 0);
        StorageGameTests.chest(helper, WorkshopMachineRunGameTests.CHEST_POS, new ItemStack(Items.OAK_LOG, 4));
        StorageGameTests.chest(helper, deposit);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, deposit, ContainerRole.DEPOSIT));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, charcoal());
        BlockPos furnacePos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        golem.setWorkstation(furnacePos);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(furnacePos);
        furnace.setItem(1, new ItemStack(Items.CHARCOAL, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 4, false), "The lone golem takes the target of four charcoal");
        int[] fuel = {1};
        int[] burned = {0};

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity found = (AbstractFurnaceBlockEntity) level.getBlockEntity(furnacePos);
            burned[0] = checkFuelSlot(helper, WorkshopMachineRunGameTests.FURNACE_POS, found, fuel[0], burned[0]);
            fuel[0] = found.getItem(1).is(Items.CHARCOAL) ? found.getItem(1).getCount() : 0;
            int total = countLogsAndCharcoal(helper, golem, found, WorkshopMachineRunGameTests.CHEST_POS, deposit);
            helper.assertTrue(total == 5 - burned[0], "Logs and charcoal add up to the start minus the burned fuel: " + total + " of "
                    + (5 - burned[0]));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, deposit, Items.CHARCOAL) == 4,
                    "Four charcoal are delivered, the deposit chest holds " + CraftingGameTests.countIn(helper, deposit, Items.CHARCOAL));
            helper.assertTrue(golem.getCraftAmount() == 0, "The lone golem finishes its target of four charcoal, it has "
                    + golem.getCraftAmount());
        });
    }

    /**
     * An idle furnace with charcoal in its fuel slot and nothing in its result slot offers no charcoal result, so a charcoal recipe finds it free.
     */
    public static void idleFurnaceWithCharcoalFuelIsFreeForCharcoalRecipe(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        WorkshopLinkGameTests.placeBoard(helper, WorkshopMachineRunGameTests.BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        BlockPos furnacePos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, List.of(), charcoal());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, furnacePos, golem) == WorkshopBoards.PartResult.LINKED,
                "The furnace is marked as a machine of the workshop");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.CHARCOAL, 8));

        helper.assertTrue(MachineBatches.outputOf(level, furnacePos, Machine.of(FURNACE_ID), new ItemStack(Items.CHARCOAL)) == 0,
                "Charcoal in the fuel slot is no charcoal result");
        Optional<BlockPos> free = MachineBatches.freeMachine(level, workshop, charcoal(), golem.getUUID());
        helper.assertTrue(free.equals(Optional.of(furnacePos)), "An idle furnace with charcoal fuel is free for a charcoal recipe, it is " + free);
        helper.succeed();
    }

    /**
     * Clearing a charcoal batch takes only the batch's logs from the input; logs lying in the fuel slot stay there, also when the input is empty.
     */
    public static void clearNeverTakesFuelLogs(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        WorkshopLinkGameTests.placeBoard(helper, WorkshopMachineRunGameTests.BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        BlockPos furnacePos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, List.of(), charcoal());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, furnacePos, golem) == WorkshopBoards.PartResult.LINKED,
                "The furnace is marked as a machine of the workshop");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        GlobalPos key = GlobalPos.of(level.dimension(), furnacePos);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(furnacePos);

        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), key, new CraftPurpose.Stock(BlockPos.ZERO), charcoal(), 2, 0));
        furnace.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        furnace.setItem(1, new ItemStack(Items.OAK_LOG, 3));
        MachineBatches.Cleared inputClear = MachineBatches.clear(level, furnacePos, player).orElseThrow();
        helper.assertTrue(inputClear.inputsTaken() == 2, "The batch's two logs in the input come back, it reports " + inputClear);
        helper.assertTrue(furnace.getItem(0).isEmpty(), "The input is empty after the clear, it holds " + furnace.getItem(0));
        helper.assertTrue(furnace.getItem(1).is(Items.OAK_LOG) && furnace.getItem(1).getCount() == 3,
                "The fuel logs stay in the fuel slot, it holds " + furnace.getItem(1));
        helper.assertTrue(player.getInventory().countItem(Items.OAK_LOG) == 2,
                "The player gets the two batch logs, they have " + player.getInventory().countItem(Items.OAK_LOG));

        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), key, new CraftPurpose.Stock(BlockPos.ZERO), charcoal(), 2, 0));
        MachineBatches.Cleared emptyInputClear = MachineBatches.clear(level, furnacePos, player).orElseThrow();
        helper.assertTrue(emptyInputClear.inputsTaken() == 0, "An empty input gives no logs back, it reports " + emptyInputClear);
        helper.assertTrue(furnace.getItem(1).is(Items.OAK_LOG) && furnace.getItem(1).getCount() == 3,
                "The fuel logs stay in the fuel slot, it holds " + furnace.getItem(1));
        helper.assertTrue(player.getInventory().countItem(Items.OAK_LOG) == 2,
                "The player gets no fuel logs, they have " + player.getInventory().countItem(Items.OAK_LOG));
        helper.succeed();
    }

    /**
     * Logs are the ingredient of charcoal and a fuel in vanilla. A furnace with no marked sides takes logs through its top face into the input, never
     * into the fuel slot, also after its block entity was saved and loaded again while the batch was busy. Coal in the chest is never taken, and the
     * logs and charcoal add up to eight at every tick.
     */
    public static void charcoalLogsStayInInputAcrossReload(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.CHARCOAL}, 4),
                new ItemStack(Items.OAK_LOG, 8), new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, charcoal());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.CHARCOAL), 4));
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        boolean[] reloaded = {false};

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity furnace = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(!furnace.getItem(1).is(Items.OAK_LOG), "No log goes into the fuel slot, it holds " + furnace.getItem(1));
            int logs = countMachine(helper, golem, furnace, Items.OAK_LOG);
            int charcoal = countMachine(helper, golem, furnace, Items.CHARCOAL);
            helper.assertTrue(logs + charcoal == 8, "Logs and charcoal add up to eight: " + logs + " logs, " + charcoal + " charcoal");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL) == 10
                            && CraftingGameTests.countPouch(golem, Items.COAL) == 0 && !furnace.getItem(0).is(Items.COAL)
                            && !furnace.getItem(2).is(Items.COAL),
                    "Coal in the chest is never taken for fuel, the chest holds " + CraftingGameTests.countIn(helper,
                            WorkshopMachineRunGameTests.CHEST_POS, Items.COAL));
            if (!reloaded[0] && Workshops.of(level).batchAt(key).isPresent() && furnace.getItem(0).is(Items.OAK_LOG)) {
                reloaded[0] = true;
                CompoundTag saved = furnace.saveWithFullMetadata(level.registryAccess());
                furnace.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
                furnace.setItem(1, new ItemStack(Items.COAL, 8));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(reloaded[0], "The furnace was loaded again while the charcoal batch was busy");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL) == 4,
                    "Four charcoal are delivered, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL));
        });
    }

    /**
     * A furnace whose input is full of logs takes no more logs through its top face, and does not spill them through another face into its fuel slot.
     * With room for one log, the craft goes into the input and the fuel slot stays empty.
     */
    public static void charcoalLogsDoNotEnterFuelWhenInputIsFull(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        Machine data = Machine.of(FURNACE_ID);
        furnace.setItem(0, new ItemStack(Items.OAK_LOG, 64));
        CraftPouch pouch = new CraftPouch();
        pouch.insert(new ItemStack(Items.OAK_LOG, 1));

        int fed = MachineBatches.feed(level, pos, data, charcoal(), pouch, 1);
        helper.assertTrue(fed == 0, "With the input full no craft is fed, it fed " + fed);
        helper.assertTrue(furnace.getItem(0).is(Items.OAK_LOG) && furnace.getItem(0).getCount() == 64, "The input stays full of logs");
        helper.assertTrue(furnace.getItem(1).isEmpty(), "No log spills into the fuel slot, it holds " + furnace.getItem(1));
        helper.assertTrue(pouch.count(stack -> stack.is(Items.OAK_LOG)) == 1, "The pouch keeps its log");
        helper.assertTrue(!MachineBatches.acceptsOneCraft(level, pos, data, charcoal()), "A full furnace takes no craft now");

        furnace.setItem(0, new ItemStack(Items.OAK_LOG, 63));
        fed = MachineBatches.feed(level, pos, data, charcoal(), pouch, 1);
        helper.assertTrue(fed == 1, "With room for one log one craft is fed, it fed " + fed);
        helper.assertTrue(furnace.getItem(0).is(Items.OAK_LOG) && furnace.getItem(0).getCount() == 64,
                "The log went into the input, it holds " + furnace.getItem(0));
        helper.assertTrue(furnace.getItem(1).isEmpty(), "The fuel slot stays empty, it holds " + furnace.getItem(1));
        helper.assertTrue(pouch.count(stack -> stack.is(Items.OAK_LOG)) == 0, "The pouch gives the log up");
        helper.succeed();
    }

    /**
     * Collecting takes only the recipe's result: an empty bucket in a furnace's fuel slot and a foreign item in its output stay where they are, and do
     * not count as result.
     */
    public static void emptyBucketAndForeignItemsAreNotCollected(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        Machine data = Machine.of(FURNACE_ID);
        furnace.setItem(1, new ItemStack(Items.BUCKET, 1));
        furnace.setItem(2, new ItemStack(Items.GLASS, 1));

        CraftPouch pouch = new CraftPouch();
        MachineBatches.Emptied emptied = MachineBatches.empty(level, pos, data, new ItemStack(Items.GLASS), 1, pouch);
        helper.assertTrue(emptied.results() == 1 && emptied.surplus() == 0, "The glass is collected, it reports " + emptied);
        helper.assertTrue(pouch.count(stack -> stack.is(Items.GLASS)) == 1 && pouch.count(stack -> stack.is(Items.BUCKET)) == 0,
                "Only the glass goes into the pouch, it holds " + pouch.stacks());
        helper.assertTrue(furnace.getItem(1).is(Items.BUCKET) && furnace.getItem(1).getCount() == 1, "The empty bucket stays in the fuel slot");
        helper.assertTrue(furnace.getItem(2).isEmpty(), "The result slot is empty after collecting");

        furnace.setItem(2, new ItemStack(Items.COBBLESTONE, 1));
        CraftPouch second = new CraftPouch();
        MachineBatches.Emptied foreign = MachineBatches.empty(level, pos, data, new ItemStack(Items.GLASS), 1, second);
        helper.assertTrue(foreign.results() == 0 && foreign.surplus() == 0 && second.isEmpty(), "A foreign item is not collected, it reports " + foreign);
        helper.assertTrue(furnace.getItem(2).is(Items.COBBLESTONE) && furnace.getItem(1).is(Items.BUCKET),
                "The foreign item and the bucket stay in the furnace");
        helper.assertTrue(MachineBatches.outputOf(level, pos, data, new ItemStack(Items.GLASS)) == 0, "No glass result is counted in the furnace");
        helper.succeed();
    }

    /**
     * Marked faces override the fixed face order of a furnace: a marked output face hides the glass on the bottom face, and a marked input face
     * decides where the capability takes an ingredient that is also a fuel. Without marks the top face takes the coal into the input.
     */
    public static void marksOverrideFurnaceFaceOrder(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        furnace.setItem(2, new ItemStack(Items.GLASS, 1));

        Machine topOnlyOutput = new Machine(FURNACE_ID, Map.of(Direction.UP, MachineSide.OUTPUT));
        helper.assertTrue(MachineBatches.outputOf(level, pos, Machine.of(FURNACE_ID), new ItemStack(Items.GLASS)) == 1,
                "Without marks the bottom face gives the glass");
        helper.assertTrue(MachineBatches.outputOf(level, pos, topOnlyOutput, new ItemStack(Items.GLASS)) == 0,
                "Only the marked output face is used, so the bottom glass is not seen");
        CraftPouch outputPouch = new CraftPouch();
        MachineBatches.empty(level, pos, topOnlyOutput, new ItemStack(Items.GLASS), 1, outputPouch);
        helper.assertTrue(outputPouch.isEmpty() && furnace.getItem(2).is(Items.GLASS), "The marked output face takes nothing from the bottom");

        MachineRecipe coalRecipe = new MachineRecipe(FURNACE_ID, List.of(new MachineRecipe.Input(new ItemStack(Items.COAL), 1)),
                new ItemStack(Items.CHARCOAL), Optional.empty(), Optional.empty());
        CraftPouch topPouch = new CraftPouch();
        topPouch.insert(new ItemStack(Items.COAL, 1));
        int topFed = MachineBatches.feed(level, pos, Machine.of(FURNACE_ID), coalRecipe, topPouch, 1);
        helper.assertTrue(topFed == 1 && furnace.getItem(0).is(Items.COAL) && furnace.getItem(1).isEmpty(),
                "Without marks the top face takes the coal into the input, fed " + topFed + ", input " + furnace.getItem(0) + ", fuel "
                        + furnace.getItem(1));
        furnace.setItem(0, ItemStack.EMPTY);
        Machine downOnlyInput = new Machine(FURNACE_ID, Map.of(Direction.DOWN, MachineSide.INPUT));
        CraftPouch downPouch = new CraftPouch();
        downPouch.insert(new ItemStack(Items.COAL, 1));
        int downFed = MachineBatches.feed(level, pos, downOnlyInput, coalRecipe, downPouch, 1);
        helper.assertTrue(downFed == 1 && furnace.getItem(1).is(Items.COAL) && furnace.getItem(0).isEmpty(),
                "Only the marked input face is used, so the coal goes where its capability takes it, fed " + downFed + ", input "
                        + furnace.getItem(0) + ", fuel " + furnace.getItem(1));
        helper.succeed();
    }

    /**
     * A barrel is a non-furnace machine used only through its item capability: a tablet recipe names it and coal is its ingredient, so the coal goes
     * into the barrel; collecting takes only the recipe's result, the iron ingot, and leaves the coal and a bucket in the barrel.
     */
    public static void nonFurnaceMachineThroughCapabilities(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(2, 2, 2);
        helper.setBlock(rel, Blocks.BARREL);
        BlockPos pos = helper.absolutePos(rel);
        Identifier barrelId = BuiltInRegistries.BLOCK.getKey(Blocks.BARREL);
        Machine data = Machine.of(barrelId);
        MachineRecipe recipe = new MachineRecipe(barrelId, List.of(new MachineRecipe.Input(new ItemStack(Items.COAL), 1)),
                new ItemStack(Items.IRON_INGOT), Optional.empty(), Optional.empty());
        CraftPouch pouch = new CraftPouch();
        pouch.insert(new ItemStack(Items.COAL, 1));

        int fed = MachineBatches.feed(level, pos, data, recipe, pouch, 1);
        helper.assertTrue(fed == 1, "The barrel takes the coal as an ingredient through its item capability, it fed " + fed);
        Container barrel = (Container) level.getBlockEntity(pos);
        helper.assertTrue(barrel.countItem(Items.COAL) == 1 && pouch.isEmpty(), "The coal is in the barrel and left the pouch");
        barrel.setItem(1, new ItemStack(Items.IRON_INGOT, 1));
        barrel.setItem(2, new ItemStack(Items.BUCKET, 1));
        CraftPouch collected = new CraftPouch();
        MachineBatches.Emptied emptied = MachineBatches.empty(level, pos, data, new ItemStack(Items.IRON_INGOT), 1, collected);
        helper.assertTrue(emptied.results() == 1 && emptied.surplus() == 0 && collected.count(stack -> stack.is(Items.IRON_INGOT)) == 1,
                "The barrel's iron ingot is collected, it reports " + emptied);
        helper.assertTrue(barrel.countItem(Items.COAL) == 1 && barrel.countItem(Items.BUCKET) == 1,
                "The coal and the bucket stay in the barrel");
        helper.succeed();
    }

    /**
     * A player empties a furnace while its batch waits: the batch stays in the furnace because capabilities do not tell a busy machine from an idle
     * one, sand and glass add up to two at every tick, and clearing the batch frees the furnace without moving any item.
     */
    public static void playerEmptyingFurnaceKeepsBatchAndConserves(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, WorkshopNoFuelGameTests.GOLEM_POS, links,
                WorkshopMachineRunGameTests.vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopMachineRunGameTests.workshopWithFurnace(helper, golem, player);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        helper.runAfterDelay(5, () -> WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(),
                Optional.of(player.getUUID())).order().orElseThrow());
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        boolean[] emptied = {false};

        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity furnace = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop.id()).orElseThrow()),
                    "The accounting balances at every tick");
            int sand = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND)
                    + CraftingGameTests.countPouch(golem, Items.SAND) + furnace.getItem(0).getCount()
                    + player.getInventory().countItem(Items.SAND);
            int glass = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)
                    + CraftingGameTests.countPouch(golem, Items.GLASS) + furnace.getItem(2).getCount()
                    + player.getInventory().countItem(Items.GLASS);
            helper.assertTrue(sand + glass == 2, "Sand and glass add up to two at every tick: " + sand + " sand, " + glass + " glass");
            if (!emptied[0] && Workshops.of(level).batchAt(key).isPresent() && furnace.getItem(0).getCount() > 0) {
                emptied[0] = true;
                for (int slot = 0; slot < furnace.getContainerSize(); slot++) {
                    ItemStack stack = furnace.getItem(slot);
                    if (!stack.isEmpty()) {
                        player.getInventory().add(furnace.removeItem(slot, stack.getCount()));
                    }
                }
            }
        });
        helper.runAfterDelay(400, () -> {
            AbstractFurnaceBlockEntity furnace = WorkshopMachineRunGameTests.furnace(helper);
            helper.assertTrue(emptied[0], "The player emptied the furnace while the batch waited");
            helper.assertTrue(furnace.getItem(0).isEmpty() && furnace.getItem(1).isEmpty() && furnace.getItem(2).isEmpty(),
                    "The furnace stays empty");
            helper.assertTrue(Workshops.of(level).batchAt(key).isPresent(),
                    "The batch goes on waiting, capabilities do not tell an idle machine from a busy one");
            MachineBatches.Cleared cleared = MachineBatches.clear(level, helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), player)
                    .orElseThrow();
            helper.assertTrue(cleared.inputsTaken() == 0 && cleared.resultsTaken() == 0 && cleared.staysInside() == 0,
                    "Clearing an empty furnace moves nothing, it reports " + cleared);
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "Clearing frees the furnace");
            helper.succeed();
        });
    }
}
