// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.network.messages.MessageSetCraftTarget;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the machine output rule of PRINCIPIA-87: a machine is not free for a new batch while an output face offers an extractable item that
 * is the result of a machine recipe the golems there know for its block, including the recipe about to be fed. The rule is capability based and
 * knows no machine layout: the drying slab and the imbuing trough keep their input in slot 0 and their output after it, a furnace offers an empty
 * bucket in its fuel slot, and an unknown item in the output is not taken and does not block the machine.
 */
public class MachineKnownOutputGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = WorkshopMachineRunGameTests.BOARD_POS;
    private static final BlockPos CHEST_POS = WorkshopMachineRunGameTests.CHEST_POS;
    private static final BlockPos FURNACE_POS = WorkshopMachineRunGameTests.FURNACE_POS;
    private static final BlockPos MACHINE_POS = WorkshopMachineRunGameTests.SECOND_FURNACE_POS;
    private static final BlockPos SHELF_POS = new BlockPos(2, 2, 4);

    private static final BlockPos LONE_GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos LONE_SUPPLY_POS = new BlockPos(0, 2, 2);
    private static final BlockPos LONE_DEPOSIT_POS = new BlockPos(2, 2, 0);
    private static final BlockPos LONE_MACHINE_POS = new BlockPos(1, 2, 3);

    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");
    private static final Identifier DRYING_SLAB = PrincipiaMagica.loc("drying_slab");
    private static final Identifier TROUGH = PrincipiaMagica.loc("imbuing_trough");

    private MachineKnownOutputGameTests() {
    }

    private static MachineRecipe machine(Identifier block, Item input, ItemStack output) {
        return new MachineRecipe(block, List.of(new MachineRecipe.Input(new ItemStack(input), 1)), output, Optional.empty(), Optional.empty());
    }

    private static MachineRecipe paperRecipe() {
        return machine(DRYING_SLAB, Items.SUGAR_CANE, new ItemStack(Items.PAPER, 2));
    }

    private static MachineRecipe kelpRecipe() {
        return machine(DRYING_SLAB, Items.KELP, new ItemStack(Items.DRIED_KELP));
    }

    private static MachineRecipe quickenedClayRecipe() {
        return machine(TROUGH, Items.CLAY_BALL, new ItemStack(ItemRegistry.QUICKENED_CLAY.get()));
    }

    private static MachineRecipe pitchRecipe() {
        return machine(TROUGH, Items.CHARCOAL, new ItemStack(ItemRegistry.PITCH.get()));
    }

    private static MachineRecipe glassRecipe() {
        return machine(FURNACE, Items.SAND, new ItemStack(Items.GLASS));
    }

    /**
     * Loads the machine's item slots from a saved-tag shape, as a reload does: the item handler reads its stacks under "items".
     */
    private static void loadItems(GameTestHelper helper, BlockEntity blockEntity, ItemStack... stacks) {
        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        output.child("items").store("stacks", ItemStack.OPTIONAL_CODEC.listOf(), List.of(stacks));
        blockEntity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
    }

    private static DryingSlabBlockEntity placeSlab(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, BlockRegistry.DRYING_SLAB.get().defaultBlockState());
        helper.setBlock(rel.above(), Blocks.GLOWSTONE);
        return (DryingSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
    }

    private static ImbuingTroughBlockEntity placeTrough(GameTestHelper helper, BlockPos rel) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(rel), Direction.NORTH);
        return (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
    }

    private static Workshop linkMachine(GameTestHelper helper, GolemEntity golem, ServerPlayer player, BlockPos... machines) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, helper.getLevel(), board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        for (BlockPos machine : machines) {
            helper.assertTrue(WorkshopBoards.togglePart(player, helper.getLevel(), board, helper.absolutePos(machine), golem)
                    == WorkshopBoards.PartResult.LINKED, "The machine at " + machine + " is marked");
        }
        return WorkshopBoards.at(helper.getLevel(), board).orElseThrow();
    }

    private static void linkShelf(GameTestHelper helper, GolemEntity golem, ServerPlayer player, BlockPos shelfPos, MachineRecipe... recipes) {
        WorkshopLinkGameTests.placeShelf(helper, shelfPos);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.togglePart(player, helper.getLevel(), board, helper.absolutePos(shelfPos), golem)
                == WorkshopBoards.PartResult.LINKED, "The shelf links");
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(shelfPos));
        for (MachineRecipe recipe : recipes) {
            helper.assertTrue(shelf.addTablet(WorkshopMachineFlowGameTests.tablet(helper, recipe)), "The recipe tablet goes on the shelf");
        }
    }

    private static void fillChest(GameTestHelper helper, BlockPos rel, Item item) {
        Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(item, 64));
        }
    }

    private static boolean orderFinished(ServerLevel level, UUID workshop, UUID order) {
        return Workshops.of(level).get(workshop).flatMap(found -> found.order(order).or(() -> found.finishedOrder(order)))
                .map(Order::finished).orElse(false);
    }

    private static int countMachine(GameTestHelper helper, BlockPos rel, Item item) {
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        if (blockEntity instanceof DryingSlabBlockEntity slab) {
            return countStack(slab.getInput(), item) + countStack(slab.getOutput(), item);
        }
        if (blockEntity instanceof ImbuingTroughBlockEntity trough) {
            return countStack(trough.getInput(), item) + countStack(trough.getOutput(), item) + countStack(trough.getByproduct(), item);
        }
        if (blockEntity instanceof Container container) {
            return container.countItem(item);
        }
        return 0;
    }

    private static int countStack(ItemStack stack, Item item) {
        return stack.is(item) ? stack.getCount() : 0;
    }

    private static int count(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, List<BlockPos> chests, BlockPos machine,
                             Item item) {
        ServerLevel level = helper.getLevel();
        int total = countMachine(helper, machine, item);
        for (BlockPos chest : chests) {
            if (level.getBlockEntity(helper.absolutePos(chest)) instanceof Container container) {
                total += container.countItem(item);
            }
        }
        for (GolemEntity golem : golems) {
            total += golem.getPouch().count(stack -> stack.is(item));
        }
        for (ServerPlayer player : players) {
            total += player.getInventory().countItem(item);
        }
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, WorkshopMachineFlowGameTests.area(helper))) {
            total += countStack(entity.getItem(), item);
        }
        return total;
    }

    /**
     * A drying slab with a finished result in its output is not free: the golem collects the finished paper first, puts it into storage, and only
     * then feeds sugar cane for the order; the order gets only the paper the new batch makes, and nothing is lost.
     */
    public static void dryingSlabFinishedOutputCollectedBeforeFeed(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SUGAR_CANE, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        MachineRecipe recipe = paperRecipe();
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, recipe));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        DryingSlabBlockEntity slab = placeSlab(helper, MACHINE_POS);
        Workshop workshop = linkMachine(helper, golem, player, MACHINE_POS);
        loadItems(helper, slab, ItemStack.EMPTY, new ItemStack(Items.PAPER, 2));
        BlockPos machine = helper.absolutePos(MACHINE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);

        helper.assertTrue(slab.getOutput().is(Items.PAPER) && slab.getOutput().getCount() == 2, "The slab output holds the finished paper");
        helper.assertTrue(MachineBatches.freeMachine(level, workshop, recipe, golem.getUUID()).isEmpty(),
                "A drying slab holding a finished result in its output is not free for a new batch");

        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.PAPER), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        boolean[] batchSeen = {false};

        helper.onEachTick(() -> {
            int paper = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.PAPER);
            int cane = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.SUGAR_CANE);
            helper.assertTrue(paper + 2 * cane == 4, "Two old paper and one cane add up to four paper: " + paper + " paper, " + cane + " cane");
            if (!batchSeen[0] && Workshops.of(level).batchAt(key).isPresent()) {
                batchSeen[0] = true;
                helper.assertTrue(slab.getOutput().isEmpty(), "The old paper was collected before the batch was fed, output is " + slab.getOutput());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(orderFinished(level, workshop.id(), order), "The order finishes after the old output was collected; " + diagnostics(helper, golem));
            helper.assertTrue(batchSeen[0], "The golem fed the slab for the order");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.PAPER) == 4,
                    "The chest holds the two old and the two new paper, it holds " + CraftingGameTests.countIn(helper, CHEST_POS, Items.PAPER));
            helper.assertTrue(slab.getOutput().isEmpty() && slab.getInput().isEmpty(), "The slab is empty at the end");
        });
    }

    /**
     * The drying slab output holds paper, the result of the sugar cane recipe known only from the workshop's shelf, while the golem feeds kelp for
     * dried kelp: the slab is not free and the idle golem collects the paper first, then feeds the kelp, and both items arrive.
     */
    public static void dryingSlabOutputOfAnotherKnownRecipe(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.KELP, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        MachineRecipe kelp = kelpRecipe();
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, kelp));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        DryingSlabBlockEntity slab = placeSlab(helper, MACHINE_POS);
        Workshop workshop = linkMachine(helper, golem, player, MACHINE_POS);
        linkShelf(helper, golem, player, SHELF_POS, paperRecipe());
        loadItems(helper, slab, ItemStack.EMPTY, new ItemStack(Items.PAPER, 2));
        Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
        BlockPos machine = helper.absolutePos(MACHINE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);

        helper.assertTrue(MachineBatches.freeMachine(level, current, kelp, golem.getUUID()).isEmpty(),
                "A drying slab holding another known recipe's result in its output is not free");
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.DRIED_KELP), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        boolean[] batchSeen = {false};

        helper.onEachTick(() -> {
            int paper = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.PAPER);
            int kelpItem = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.KELP);
            int dried = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.DRIED_KELP);
            helper.assertTrue(paper == 2 && kelpItem + dried == 1, "The paper and the kelp are conserved: " + paper + " paper, " + kelpItem
                    + " kelp, " + dried + " dried kelp");
            if (!batchSeen[0] && Workshops.of(level).batchAt(key).isPresent()) {
                batchSeen[0] = true;
                helper.assertTrue(slab.getOutput().isEmpty(), "The other recipe's paper was collected before the kelp batch");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(orderFinished(level, workshop.id(), order), "The dried kelp order finishes; " + diagnostics(helper, golem));
            helper.assertTrue(batchSeen[0], "The golem fed the slab for the kelp order");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.PAPER) == 2, "The shelf recipe's paper is in storage");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.DRIED_KELP) == 1, "The dried kelp is delivered");
        });
    }

    /**
     * The same on the imbuing trough: its output holds quickened clay, the result of a shelf recipe, while the golem feeds charcoal for pitch.
     */
    public static void troughOutputOfAnotherKnownRecipe(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.CHARCOAL, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        MachineRecipe pitch = pitchRecipe();
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, pitch));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ImbuingTroughBlockEntity trough = placeTrough(helper, MACHINE_POS);
        Workshop workshop = linkMachine(helper, golem, player, MACHINE_POS);
        linkShelf(helper, golem, player, SHELF_POS, quickenedClayRecipe());
        loadItems(helper, trough, ItemStack.EMPTY, new ItemStack(ItemRegistry.QUICKENED_CLAY.get()), ItemStack.EMPTY);
        trough.libationTank().set(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.BITUMEN, 1)), 100));
        Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
        BlockPos machine = helper.absolutePos(MACHINE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);

        helper.assertTrue(MachineBatches.freeMachine(level, current, pitch, golem.getUUID()).isEmpty(),
                "An imbuing trough holding another known recipe's result is not free");
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(ItemRegistry.PITCH.get()), 1,
                Optional.empty(), Optional.of(player.getUUID())).order().orElseThrow().id();
        boolean[] batchSeen = {false};

        helper.onEachTick(() -> {
            int clay = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, ItemRegistry.QUICKENED_CLAY.get());
            int charcoal = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.CHARCOAL);
            int pitchItem = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, ItemRegistry.PITCH.get());
            helper.assertTrue(clay == 1 && charcoal + pitchItem == 1, "The quickened clay and charcoal are conserved");
            if (!batchSeen[0] && Workshops.of(level).batchAt(key).isPresent()) {
                batchSeen[0] = true;
                helper.assertTrue(trough.getOutput().isEmpty(), "The other recipe's quickened clay was collected before the pitch batch");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(orderFinished(level, workshop.id(), order), "The pitch order finishes; " + diagnostics(helper, golem));
            helper.assertTrue(batchSeen[0], "The golem fed the trough");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, ItemRegistry.QUICKENED_CLAY.get()) == 1,
                    "The shelf recipe's quickened clay is in storage");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, ItemRegistry.PITCH.get()) == 1,
                    "The pitch is delivered");
        });
    }

    /**
     * An empty bucket in the furnace's fuel slot is offered by the bottom face and can be extracted, but no machine recipe knows it: it does not
     * block the furnace for a new batch and stays in the fuel slot.
     */
    public static void emptyBucketInFuelSlotDoesNotBlockNewBatch(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SAND, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, glassRecipe()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        Workshop workshop = linkMachine(helper, golem, player, FURNACE_POS);
        BlockPos furnacePos = helper.absolutePos(FURNACE_POS);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.BUCKET, 1));
        MachineBatches.Emptied emptied = MachineBatches.empty(level, furnacePos, Machine.of(FURNACE), new ItemStack(Items.GLASS), 1, golem.getPouch());
        helper.assertTrue(emptied.results() == 0 && emptied.surplus() == 0, "The empty bucket is not a glass result");
        helper.assertTrue(MachineBatches.freeMachine(level, workshop, glassRecipe(), golem.getUUID()).equals(Optional.of(furnacePos)),
                "An empty bucket in the furnace's fuel slot does not block a new batch");
        helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(1).is(Items.BUCKET),
                "The empty bucket stays in the fuel slot");
        helper.succeed();
    }

    /**
     * An unknown item in the output is not a result of any known recipe: the machine counts as free, the item is not taken, and it stays where it is
     * until the player steps in. Tested on the furnace output slot and on the drying slab's output slot behind its input slot.
     */
    public static void unknownItemInOutputIsFreeAndNotTaken(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SAND, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, glassRecipe()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        DryingSlabBlockEntity slab = placeSlab(helper, MACHINE_POS);
        Workshop workshop = linkMachine(helper, golem, player, FURNACE_POS, MACHINE_POS);
        linkShelf(helper, golem, player, SHELF_POS, paperRecipe());
        BlockPos furnacePos = helper.absolutePos(FURNACE_POS);
        BlockPos slabPos = helper.absolutePos(MACHINE_POS);
        WorkshopMachineRunGameTests.furnace(helper).setItem(2, new ItemStack(Items.COBBLESTONE, 1));
        loadItems(helper, slab, ItemStack.EMPTY, new ItemStack(Items.STICK, 1));
        Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();

        helper.assertTrue(MachineBatches.freeMachine(level, current, glassRecipe(), golem.getUUID()).equals(Optional.of(furnacePos)),
                "A furnace holding an unknown item in its output counts as free");
        helper.assertTrue(MachineBatches.freeMachine(level, current, paperRecipe(), golem.getUUID()).equals(Optional.of(slabPos)),
                "A drying slab holding an unknown item in its output counts as free");
        MachineBatches.Emptied glass = MachineBatches.empty(level, furnacePos, Machine.of(FURNACE), new ItemStack(Items.GLASS), 0, golem.getPouch());
        MachineBatches.Emptied paper = MachineBatches.empty(level, slabPos, Machine.of(DRYING_SLAB), new ItemStack(Items.PAPER, 2), 0, golem.getPouch());
        helper.assertTrue(glass.results() + glass.surplus() == 0 && paper.results() + paper.surplus() == 0, "Unknown output items are not collected");
        helper.assertTrue(WorkshopMachineRunGameTests.furnace(helper).getItem(2).is(Items.COBBLESTONE), "The unknown furnace item stays in the output");
        helper.assertTrue(slab.getOutput().is(Items.STICK), "The unknown slab item stays in the output");
        helper.succeed();
    }

    /**
     * A golem without a board knows only its own recipe: the leftover paper of that recipe in the slab's output is collected before it feeds sugar
     * cane, and nothing is lost.
     */
    public static void loneGolemCollectsOwnLeftoverBeforeFeeding(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, LONE_SUPPLY_POS, new ItemStack(Items.SUGAR_CANE, 1));
        StorageGameTests.chest(helper, LONE_DEPOSIT_POS);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, LONE_SUPPLY_POS, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, LONE_DEPOSIT_POS, ContainerRole.DEPOSIT));
        MachineRecipe recipe = paperRecipe();
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, LONE_GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, recipe));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        DryingSlabBlockEntity slab = placeSlab(helper, LONE_MACHINE_POS);
        BlockPos machine = helper.absolutePos(LONE_MACHINE_POS);
        golem.setWorkstation(machine);
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 2, false), "The lone golem takes a target of two paper");

        boolean[] placed = {false};
        boolean[] fed = {false};
        boolean[] fedBeforeCollect = {false};
        for (int tick = 1; tick < 1600; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                if (!placed[0]) {
                    if (golem.getCraftRun() != null && golem.getCraftRun().stage() == CraftStage.CRAFT
                            && golem.getPouch().count(stack -> stack.is(Items.SUGAR_CANE)) == 1) {
                        placed[0] = true;
                        loadItems(helper, slab, ItemStack.EMPTY, new ItemStack(Items.PAPER, 2));
                    }
                }
                if (!fed[0] && (golem.getOwnBatch() != null || !slab.getInput().isEmpty())) {
                    fed[0] = true;
                    if (!slab.getOutput().isEmpty()) {
                        fedBeforeCollect[0] = true;
                    }
                }
                int expected = placed[0] ? 4 : 2;
                int paper = count(helper, List.of(golem), List.of(player), List.of(LONE_DEPOSIT_POS, LONE_SUPPLY_POS), LONE_MACHINE_POS, Items.PAPER);
                int cane = count(helper, List.of(golem), List.of(player), List.of(LONE_DEPOSIT_POS, LONE_SUPPLY_POS), LONE_MACHINE_POS, Items.SUGAR_CANE);
                helper.assertTrue(paper + 2 * cane == expected, "Paper and cane are conserved at " + at + ": " + paper + " paper, " + cane + " cane");
                helper.assertTrue(!fedBeforeCollect[0], "The golem fed the slab before collecting its own leftover paper at tick " + at);
            });
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(placed[0], "The golem was ready to feed when the leftover paper was put into the slab");
            helper.assertTrue(fed[0], "The golem fed the slab after collecting the leftover");
            helper.assertTrue(golem.getCraftAmount() == 0, "The lone golem finishes its target, it has " + golem.getCraftAmount());
            int paper = CraftingGameTests.countIn(helper, LONE_DEPOSIT_POS, Items.PAPER)
                    + CraftingGameTests.countIn(helper, LONE_SUPPLY_POS, Items.PAPER);
            helper.assertTrue(paper == 4, "The storage holds the old two and the new two paper, it holds " + paper);
            helper.assertTrue(slab.getOutput().isEmpty() && slab.getInput().isEmpty(), "The slab is empty at the end");
        });
    }

    /**
     * A lone golem whose tablet changed while the old recipe's result still lies in the slab: it knows only its new recipe, so the old paper does not
     * count as progress; the new kelp is fed and waits behind the paper, the paper stays, and nothing is lost.
     */
    public static void loneGolemTabletChangedLeavesOldResultUntouched(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, LONE_SUPPLY_POS, new ItemStack(Items.KELP, 1));
        StorageGameTests.chest(helper, LONE_DEPOSIT_POS);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, LONE_SUPPLY_POS, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, LONE_DEPOSIT_POS, ContainerRole.DEPOSIT));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, LONE_GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, paperRecipe()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        DryingSlabBlockEntity slab = placeSlab(helper, LONE_MACHINE_POS);
        BlockPos machine = helper.absolutePos(LONE_MACHINE_POS);
        golem.setWorkstation(machine);
        golem.putTablet(WorkshopMachineFlowGameTests.tablet(helper, kelpRecipe()));
        loadItems(helper, slab, ItemStack.EMPTY, new ItemStack(Items.PAPER, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "The lone golem takes the new kelp target");
        BlockPos keyPos = machine;
        GlobalPos key = GlobalPos.of(level.dimension(), keyPos);

        boolean[] batchSeen = {false};
        for (int tick = 1; tick < 400; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                int paper = count(helper, List.of(golem), List.of(player), List.of(LONE_DEPOSIT_POS, LONE_SUPPLY_POS), LONE_MACHINE_POS, Items.PAPER);
                int kelp = count(helper, List.of(golem), List.of(player), List.of(LONE_DEPOSIT_POS, LONE_SUPPLY_POS), LONE_MACHINE_POS, Items.KELP);
                helper.assertTrue(paper == 1 && kelp == 1, "The old paper and the new kelp are conserved at " + at + ": " + paper + " paper, "
                        + kelp + " kelp");
                if (golem.getOwnBatch() != null && !batchSeen[0]) {
                    batchSeen[0] = true;
                }
                if (batchSeen[0]) {
                    MachineBatch batch = golem.getOwnBatch();
                    helper.assertTrue(batch != null, "The batch is still the golem's at " + at);
                    helper.assertTrue(batch.seen() == 0 && batch.progressAt() == 0 && batch.collected() == 0,
                            "The old paper is no progress for the new batch at " + at + ": " + batch);
                }
            });
        }
        helper.runAfterDelay(401, () -> {
            helper.assertTrue(batchSeen[0], "The golem fed the kelp behind the old paper");
            helper.assertTrue(slab.getOutput().is(Items.PAPER) && slab.getOutput().getCount() == 1, "The old paper stays in the slab");
            helper.assertTrue(slab.getInput().is(Items.KELP), "The kelp waits in the input behind the old paper");
            helper.assertTrue(CraftingGameTests.countIn(helper, LONE_DEPOSIT_POS, Items.PAPER) == 0, "The old paper is not delivered");
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "The lone golem's batch is its own");
            golem.releaseOwnBatch();
            MessageSetCraftTarget.apply(golem, 0, false);
            helper.succeed();
        });
    }

    /**
     * A machine not free because of a known result while storage is full: nothing is lost, and once a slot of the storage is free the golem returns
     * what it holds, collects and feeds the slab, and the order finishes.
     */
    public static void fullStorageContinuesOnceRoomAppears(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SUGAR_CANE, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        MachineRecipe recipe = paperRecipe();
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.tablet(helper, recipe));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        DryingSlabBlockEntity slab = placeSlab(helper, MACHINE_POS);
        Workshop workshop = linkMachine(helper, golem, player, MACHINE_POS);
        loadItems(helper, slab, ItemStack.EMPTY, new ItemStack(Items.PAPER, 2));
        BlockPos machine = helper.absolutePos(MACHINE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.PAPER), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] full = {false};
        for (int tick = 1; tick < 3000; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                if (!full[0] && golem.getCraftRun() != null && golem.getCraftRun().stage() == CraftStage.CRAFT
                        && golem.getPouch().count(stack -> stack.is(Items.SUGAR_CANE)) == 1) {
                    full[0] = true;
                    fillChest(helper, CHEST_POS, Items.STONE);
                    loadItems(helper, slab, ItemStack.EMPTY, new ItemStack(Items.PAPER, 2));
                    helper.assertTrue(MachineBatches.freeMachine(level, workshop, recipe, golem.getUUID()).isEmpty(),
                            "The slab with the known paper is not free while storage is full");
                    helper.runAfterDelay(300, () -> {
                        Container chest = (Container) level.getBlockEntity(helper.absolutePos(CHEST_POS));
                        chest.setItem(0, ItemStack.EMPTY);
                        chest.setItem(1, ItemStack.EMPTY);
                    });
                }
                int paper = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.PAPER);
                int cane = count(helper, List.of(golem), List.of(player), List.of(CHEST_POS), MACHINE_POS, Items.SUGAR_CANE);
                helper.assertTrue(paper + 2 * cane == 4, "Paper and cane are conserved at " + at + ": " + paper + " paper, " + cane + " cane");
            });
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(full[0], "The storage was full at the feeding point");
            helper.assertTrue(orderFinished(level, workshop.id(), order), "The order finishes once storage has room; " + diagnostics(helper, golem));
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.PAPER) == 4,
                    "The chest holds the old and the new paper, it holds " + CraftingGameTests.countIn(helper, CHEST_POS, Items.PAPER));
            helper.assertTrue(slab.getOutput().isEmpty() && slab.getInput().isEmpty(), "The slab is empty at the end");
        });
    }

    private static String diagnostics(GameTestHelper helper, GolemEntity golem) {
        StringBuilder chest = new StringBuilder();
        if (helper.getLevel().getBlockEntity(helper.absolutePos(CHEST_POS)) instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    chest.append(stack).append('@').append(slot).append(' ');
                }
            }
        }
        return "golem run=" + golem.getCraftRun() + ", pouch=" + golem.getPouch().stacks() + ", batch=" + golem.getOwnBatch()
                + ", slab=" + countMachine(helper, MACHINE_POS, Items.PAPER) + " paper, chest=[" + chest + "]";
    }
}
