// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanner;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingChecklist;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingChecklist.Kind;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingChecklist.State;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MissingItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.menu.JobTabLayout;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.network.messages.MessageSyncGolemWorkplace;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Gametests for PRINCIPIA-85: shared crafting setup checklist, wrong station detection, board variants,
 * unloaded chunk handling, exact missing ingredient amounts, sync round-trip, and Job tab layout.
 */
public final class CraftingChecklistGameTests {

    private static final BlockPos GOLEM = new BlockPos(2, 2, 2);
    private static final BlockPos BOARD = new BlockPos(4, 2, 4);
    private static final BlockPos SHELF = new BlockPos(5, 2, 4);
    private static final BlockPos CHEST_SUPPLY = new BlockPos(1, 2, 1);
    private static final BlockPos CHEST_DEPOSIT = new BlockPos(3, 2, 1);
    private static final BlockPos MAT = new BlockPos(2, 2, 5);
    private static final BlockPos FURNACE = new BlockPos(3, 2, 5);
    private static final BlockPos SMOKER = new BlockPos(4, 2, 5);
    private static final BlockPos FAR_POS = new BlockPos(100000, 64, 100000);

    private CraftingChecklistGameTests() {
    }

    private static ItemStack smeltTablet(GameTestHelper helper, Item input, Item output) {
        MachineRecipe recipe = new MachineRecipe(
                BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                List.of(new MachineRecipe.Input(new ItemStack(input), 1)),
                new ItemStack(output, 1),
                Optional.empty(),
                Optional.empty());
        ItemStack stack = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(stack, recipe), "Machine recipe should be written");
        return stack;
    }

    private static ItemStack pickaxeTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                Items.AIR, Items.STICK, Items.AIR,
                Items.AIR, Items.STICK, Items.AIR);
    }

    private static void assertChecklistAgreesWithSetupProblem(GameTestHelper helper, GolemEntity golem, String label) {
        ServerLevel level = helper.getLevel();
        CraftingChecklist checklist = CraftingChecklist.evaluate(level, golem);
        Optional<GolemStatus> fromChecklist = checklist.setupProblem();
        Optional<GolemStatus> fromJob = CraftingJob.create().setupProblem(level, golem);
        helper.assertTrue(fromChecklist.equals(fromJob),
                label + ": checklist setupProblem " + fromChecklist + " must equal CraftingJob.setupProblem " + fromJob);
    }

    /**
     * Lone golem checklist transitions each item from open to done and matches setupProblem at every step.
     */
    public static void loneEachItemOpenAndDone(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_SUPPLY);
        StorageGameTests.chest(helper, CHEST_DEPOSIT);
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());

        // 1. All 4 open
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM, List.of(), ItemStack.EMPTY);
        CraftingChecklist allOpen = CraftingChecklist.evaluate(helper.getLevel(), golem);
        helper.assertTrue(!allOpen.inWorkshop(), "Should be lone golem checklist");
        helper.assertTrue(allOpen.openEntries().size() == 4, "All 4 entries should be open, got " + allOpen.openEntries());
        helper.assertTrue(allOpen.setupProblem().equals(Optional.of(GolemStatus.NO_RECIPE)), "First problem should be NO_RECIPE");
        assertChecklistAgreesWithSetupProblem(helper, golem, "all open");

        // 2. Add recipe tablet -> 3 open, NO_SUPPLY
        golem.setTablet(CraftingGameTests.torchTablet(helper));
        CraftingChecklist needSupply = CraftingChecklist.evaluate(helper.getLevel(), golem);
        helper.assertTrue(needSupply.entry(Kind.RECIPE).orElseThrow().state() == State.DONE, "Recipe should be DONE");
        helper.assertTrue(needSupply.openEntries().size() == 3, "3 entries should be open");
        helper.assertTrue(needSupply.setupProblem().equals(Optional.of(GolemStatus.NO_SUPPLY)), "Next problem should be NO_SUPPLY");
        assertChecklistAgreesWithSetupProblem(helper, golem, "need supply");

        // 3. Add supply chest -> 2 open, NO_DEPOSIT
        golem.updateWorkplace(workplace -> workplace.withLinks(List.of(
                new ContainerLink(helper.absolutePos(CHEST_SUPPLY), Direction.UP, ContainerRole.SUPPLY))).markInitialized());
        CraftingChecklist needDeposit = CraftingChecklist.evaluate(helper.getLevel(), golem);
        helper.assertTrue(needDeposit.entry(Kind.SUPPLY).orElseThrow().state() == State.DONE, "Supply should be DONE");
        helper.assertTrue(needDeposit.openEntries().size() == 2, "2 entries should be open");
        helper.assertTrue(needDeposit.setupProblem().equals(Optional.of(GolemStatus.NO_DEPOSIT)), "Next problem should be NO_DEPOSIT");
        assertChecklistAgreesWithSetupProblem(helper, golem, "need deposit");

        // 4. Add deposit chest -> 1 open, NO_MAT
        golem.updateWorkplace(workplace -> workplace.withLinks(List.of(
                new ContainerLink(helper.absolutePos(CHEST_SUPPLY), Direction.UP, ContainerRole.SUPPLY),
                new ContainerLink(helper.absolutePos(CHEST_DEPOSIT), Direction.UP, ContainerRole.DEPOSIT))).markInitialized());
        CraftingChecklist needMat = CraftingChecklist.evaluate(helper.getLevel(), golem);
        helper.assertTrue(needMat.entry(Kind.DEPOSIT).orElseThrow().state() == State.DONE, "Deposit should be DONE");
        helper.assertTrue(needMat.openEntries().size() == 1, "Only workstation should be open");
        helper.assertTrue(needMat.entry(Kind.WORKSTATION).orElseThrow().needsMat(), "Workstation should need a mat");
        helper.assertTrue(needMat.setupProblem().equals(Optional.of(GolemStatus.NO_MAT)), "Next problem should be NO_MAT");
        assertChecklistAgreesWithSetupProblem(helper, golem, "need mat");

        // 5. Link work mat -> all DONE, no setupProblem
        golem.setWorkstation(helper.absolutePos(MAT));
        CraftingChecklist allDone = CraftingChecklist.evaluate(helper.getLevel(), golem);
        helper.assertTrue(allDone.allDone() && allDone.openEntries().isEmpty(), "All entries should be DONE");
        helper.assertTrue(allDone.setupProblem().isEmpty(), "No setup problem when all done");
        assertChecklistAgreesWithSetupProblem(helper, golem, "all done");
        helper.succeed();
    }

    /**
     * Wrong workstation kind (mat for furnace recipe, furnace for bench recipe, smoker for furnace recipe) counts as open and names what is needed.
     */
    public static void wrongWorkstationKinds(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_SUPPLY);
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
        helper.setBlock(FURNACE, Blocks.FURNACE);
        helper.setBlock(SMOKER, Blocks.SMOKER);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM,
                List.of(new ContainerLink(helper.absolutePos(CHEST_SUPPLY), Direction.UP, ContainerRole.BOTH)),
                CraftingGameTests.torchTablet(helper));

        // Bench recipe + furnace linked -> WRONG_KIND, needsMat, NO_MAT
        golem.setWorkstation(helper.absolutePos(FURNACE));
        CraftingChecklist benchWithFurnace = CraftingChecklist.evaluate(helper.getLevel(), golem);
        CraftingChecklist.Entry entry1 = benchWithFurnace.entry(Kind.WORKSTATION).orElseThrow();
        helper.assertTrue(entry1.state() == State.WRONG_KIND && entry1.needsMat(),
                "Bench recipe with furnace should be WRONG_KIND needing mat, got " + entry1);
        helper.assertTrue(benchWithFurnace.setupProblem().equals(Optional.of(GolemStatus.NO_MAT)), "Should report NO_MAT");
        assertChecklistAgreesWithSetupProblem(helper, golem, "bench with furnace");

        // Furnace recipe + mat linked -> WRONG_KIND, needsMachine furnace, NO_MACHINE
        golem.setTablet(smeltTablet(helper, Items.COBBLESTONE, Items.STONE));
        golem.setWorkstation(helper.absolutePos(MAT));
        CraftingChecklist furnaceWithMat = CraftingChecklist.evaluate(helper.getLevel(), golem);
        CraftingChecklist.Entry entry2 = furnaceWithMat.entry(Kind.WORKSTATION).orElseThrow();
        helper.assertTrue(entry2.state() == State.WRONG_KIND && entry2.needsMachine()
                        && entry2.expectedMachine().equals(Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE))),
                "Furnace recipe with mat should be WRONG_KIND needing furnace, got " + entry2);
        helper.assertTrue(furnaceWithMat.setupProblem().equals(Optional.of(GolemStatus.NO_MACHINE)), "Should report NO_MACHINE");
        assertChecklistAgreesWithSetupProblem(helper, golem, "furnace with mat");

        // Furnace recipe + smoker linked -> WRONG_KIND, needsMachine furnace
        golem.setWorkstation(helper.absolutePos(SMOKER));
        CraftingChecklist furnaceWithSmoker = CraftingChecklist.evaluate(helper.getLevel(), golem);
        CraftingChecklist.Entry entry3 = furnaceWithSmoker.entry(Kind.WORKSTATION).orElseThrow();
        helper.assertTrue(entry3.state() == State.WRONG_KIND && entry3.needsMachine(),
                "Furnace recipe with smoker should be WRONG_KIND, got " + entry3);
        helper.assertTrue(furnaceWithSmoker.setupProblem().equals(Optional.of(GolemStatus.NO_MACHINE)), "Should report NO_MACHINE");
        assertChecklistAgreesWithSetupProblem(helper, golem, "furnace with smoker");

        // Furnace recipe + furnace linked -> DONE
        golem.setWorkstation(helper.absolutePos(FURNACE));
        CraftingChecklist furnaceOk = CraftingChecklist.evaluate(helper.getLevel(), golem);
        helper.assertTrue(furnaceOk.allDone() && furnaceOk.setupProblem().isEmpty(), "Furnace recipe with furnace should be DONE");
        assertChecklistAgreesWithSetupProblem(helper, golem, "furnace ok");
        helper.succeed();
    }

    /**
     * Board golem variants: no recipes -> workstation NOT_REQUIRED; bench-only -> mat required; machine-only -> machine required; wrong machine detected.
     */
    public static void boardRecipePoolVariants(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_SUPPLY);
        helper.setBlock(SHELF, BlockRegistry.TABLET_SHELF.get());
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
        helper.setBlock(FURNACE, Blocks.FURNACE);
        helper.setBlock(SMOKER, Blocks.SMOKER);
        WorkshopLinkGameTests.placeBoard(helper, BOARD);
        BlockPos board = helper.absolutePos(BOARD);

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM, List.of(), ItemStack.EMPTY);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.connectForTest(owner, level, board, golem);
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        WorkshopBoards.toggleContainer(owner, level, workshop, helper.absolutePos(CHEST_SUPPLY), null, false);
        WorkshopBoards.togglePart(owner, level, board, helper.absolutePos(SHELF), golem);
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) level.getBlockEntity(helper.absolutePos(SHELF));

        // 1. No recipes: workstation is NOT_REQUIRED, only RECIPE is open
        CraftingChecklist noRecipe = CraftingChecklist.evaluate(level, golem);
        helper.assertTrue(noRecipe.inWorkshop(), "Should be board checklist");
        helper.assertTrue(noRecipe.entry(Kind.RECIPE).orElseThrow().state() == State.MISSING, "Recipe should be MISSING");
        helper.assertTrue(noRecipe.entry(Kind.WORKSTATION).orElseThrow().state() == State.NOT_REQUIRED,
                "Workstation must be NOT_REQUIRED when no recipes exist");
        helper.assertTrue(noRecipe.openEntries().size() == 1, "Only RECIPE should be open");
        assertChecklistAgreesWithSetupProblem(helper, golem, "board no recipe");

        // 2. Bench-only recipe on shelf: mat required, machine NOT required
        shelf.addTablet(CraftingGameTests.torchTablet(helper));
        CraftingChecklist benchOnly = CraftingChecklist.evaluate(level, golem);
        CraftingChecklist.Entry wsBench = benchOnly.entry(Kind.WORKSTATION).orElseThrow();
        helper.assertTrue(wsBench.state() == State.MISSING && wsBench.needsMat() && !wsBench.needsMachine(),
                "Bench-only pool should require mat only, got " + wsBench);
        assertChecklistAgreesWithSetupProblem(helper, golem, "board bench only");

        // Link mat -> all DONE
        WorkshopBoards.togglePart(owner, level, board, helper.absolutePos(MAT), golem);
        helper.assertTrue(CraftingChecklist.evaluate(level, golem).allDone(), "Board bench-only should be DONE once mat is linked");

        // 3. Switch shelf to machine-only recipe (smelt), unlink mat -> machine required, mat NOT required
        shelf.setItem(0, smeltTablet(helper, Items.COBBLESTONE, Items.STONE));
        WorkshopBoards.togglePart(owner, level, board, helper.absolutePos(MAT), golem);
        CraftingChecklist machineOnly = CraftingChecklist.evaluate(level, golem);
        CraftingChecklist.Entry wsMachine = machineOnly.entry(Kind.WORKSTATION).orElseThrow();
        helper.assertTrue(wsMachine.state() == State.MISSING && wsMachine.needsMachine() && !wsMachine.needsMat(),
                "Machine-only pool should require machine only, got " + wsMachine);
        assertChecklistAgreesWithSetupProblem(helper, golem, "board machine only");

        // Link smoker (wrong machine) -> WRONG_KIND naming furnace
        WorkshopBoards.togglePart(owner, level, board, helper.absolutePos(SMOKER), golem);
        CraftingChecklist wrongMachine = CraftingChecklist.evaluate(level, golem);
        CraftingChecklist.Entry wsWrong = wrongMachine.entry(Kind.WORKSTATION).orElseThrow();
        helper.assertTrue(wsWrong.state() == State.WRONG_KIND && wsWrong.needsMachine()
                        && wsWrong.expectedMachine().equals(Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE))),
                "Smoker linked for furnace recipe should be WRONG_KIND needing furnace, got " + wsWrong);
        assertChecklistAgreesWithSetupProblem(helper, golem, "board wrong machine");

        // Link furnace -> DONE
        WorkshopBoards.togglePart(owner, level, board, helper.absolutePos(FURNACE), golem);
        helper.assertTrue(CraftingChecklist.evaluate(level, golem).allDone(), "Board machine-only should be DONE once furnace is linked");
        helper.succeed();
    }

    /**
     * Unloaded chest, workstation, or shelf is reported as UNLOADED (CONTAINER_UNREACHABLE), never as missing or not linked.
     */
    public static void unloadedNotClaimedMissing(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(!level.isLoaded(FAR_POS), "Far position must be unloaded");

        // Lone golem with unloaded supply chest, unloaded deposit chest, unloaded workstation
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM,
                List.of(new ContainerLink(FAR_POS, Direction.UP, ContainerRole.SUPPLY),
                        new ContainerLink(FAR_POS.east(), Direction.UP, ContainerRole.DEPOSIT)),
                CraftingGameTests.torchTablet(helper));
        golem.setWorkstation(FAR_POS.north());

        CraftingChecklist checklist = CraftingChecklist.evaluate(level, golem);
        helper.assertTrue(checklist.entry(Kind.SUPPLY).orElseThrow().state() == State.UNLOADED, "Supply should be UNLOADED");
        helper.assertTrue(checklist.entry(Kind.DEPOSIT).orElseThrow().state() == State.UNLOADED, "Deposit should be UNLOADED");
        helper.assertTrue(checklist.entry(Kind.WORKSTATION).orElseThrow().state() == State.UNLOADED, "Workstation should be UNLOADED");
        helper.assertTrue(checklist.setupProblem().equals(Optional.of(GolemStatus.CONTAINER_UNREACHABLE)),
                "Unloaded chest should report CONTAINER_UNREACHABLE, got " + checklist.setupProblem());
        assertChecklistAgreesWithSetupProblem(helper, golem, "lone unloaded");

        // Board golem with unloaded shelf and no loaded recipes
        WorkshopLinkGameTests.placeBoard(helper, BOARD);
        BlockPos board = helper.absolutePos(BOARD);
        GolemEntity boardGolem = CraftingGameTests.craftingGolem(helper, GOLEM.east(2), List.of(), ItemStack.EMPTY);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, boardGolem);
        WorkshopLinkGameTests.connectForTest(owner, level, board, boardGolem);
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        Workshops.of(level).update(workshop.id(), current -> current.withParts(List.of(
                new WorkshopPart(FAR_POS, PartKind.SHELF, Optional.empty()))));
        CraftingChecklist boardChecklist = CraftingChecklist.evaluate(level, boardGolem);
        helper.assertTrue(boardChecklist.entry(Kind.RECIPE).orElseThrow().state() == State.UNLOADED,
                "Unloaded shelf should mark RECIPE as UNLOADED, got " + boardChecklist.entry(Kind.RECIPE));
        assertChecklistAgreesWithSetupProblem(helper, boardGolem, "board unloaded shelf");
        helper.succeed();
    }

    /**
     * Exact missing amounts for 1 missing ingredient, several missing ingredients, partly present ingredients, and updates when items are added.
     */
    public static void missingAmountsExact(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ItemStack pickaxe = pickaxeTablet(helper);
        TabletRecipe tablet = RecipeTabletItem.recipeOf(pickaxe);
        CraftPlanning.CraftSetup setup = CraftPlanning.setupFor(helper.getLevel(), tablet).orElseThrow();
        List<Optional<Predicate<ItemStack>>> cells = setup.cells();

        // 1. Empty pool -> needs 3 iron ingots and 2 sticks
        List<MissingItem> emptyMissing = CraftPlanning.missingItems(tablet, CraftPlanner.missingCells(List.of(), cells));
        helper.assertTrue(emptyMissing.size() == 2, "Expected 2 missing ingredients, got " + emptyMissing);
        helper.assertTrue(emptyMissing.get(0).item().is(Items.IRON_INGOT) && emptyMissing.get(0).amount() == 3,
                "Expected 3 iron ingots missing, got " + emptyMissing.get(0));
        helper.assertTrue(emptyMissing.get(1).item().is(Items.STICK) && emptyMissing.get(1).amount() == 2,
                "Expected 2 sticks missing, got " + emptyMissing.get(1));

        // 2. Partly present: 1 iron ingot, 1 stick -> needs 2 more iron ingots, 1 more stick
        List<ItemStack> partialPool = List.of(new ItemStack(Items.IRON_INGOT, 1), new ItemStack(Items.STICK, 1));
        List<MissingItem> partialMissing = CraftPlanning.missingItems(tablet, CraftPlanner.missingCells(partialPool, cells));
        helper.assertTrue(partialMissing.size() == 2, "Expected 2 missing ingredients, got " + partialMissing);
        helper.assertTrue(partialMissing.get(0).item().is(Items.IRON_INGOT) && partialMissing.get(0).amount() == 2,
                "Expected 2 iron ingots missing, got " + partialMissing.get(0));
        helper.assertTrue(partialMissing.get(1).item().is(Items.STICK) && partialMissing.get(1).amount() == 1,
                "Expected 1 stick missing, got " + partialMissing.get(1));

        // 3. Only 1 missing ingredient: 3 iron ingots, 1 stick -> needs 1 more stick
        List<ItemStack> onePool = List.of(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.STICK, 1));
        List<MissingItem> oneMissing = CraftPlanning.missingItems(tablet, CraftPlanner.missingCells(onePool, cells));
        helper.assertTrue(oneMissing.size() == 1, "Expected 1 missing ingredient, got " + oneMissing);
        helper.assertTrue(oneMissing.getFirst().item().is(Items.STICK) && oneMissing.getFirst().amount() == 1,
                "Expected 1 stick missing, got " + oneMissing.getFirst());

        // 4. All present -> empty missing list
        List<ItemStack> fullPool = List.of(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.STICK, 2));
        List<MissingItem> noneMissing = CraftPlanning.missingItems(tablet, CraftPlanner.missingCells(fullPool, cells));
        helper.assertTrue(noneMissing.isEmpty(), "Expected no missing ingredients, got " + noneMissing);

        // 5. Machine recipe planCells exact deficit (needs 3 cobblestone, has 1 -> needs 2 more)
        WorkshopRecipe.Cell cobbleCell = new WorkshopRecipe.Cell(stack -> stack.is(Items.COBBLESTONE), new ItemStack(Items.COBBLESTONE), 3);
        CraftPlanning.CellPlan machinePlan = CraftPlanning.planCells(List.of(new ItemStack(Items.COBBLESTONE, 1)), List.of(cobbleCell), 1);
        helper.assertTrue(machinePlan.crafts() == 0 && machinePlan.missingItems().size() == 1
                        && machinePlan.missingItems().getFirst().item().is(Items.COBBLESTONE)
                        && machinePlan.missingItems().getFirst().amount() == 2,
                "Expected machine plan missing 2 cobblestone, got " + machinePlan);

        helper.succeed();
    }

    /**
     * Sync codec round-trips MessageSyncGolemWorkplace including checklist and missing items without loss.
     */
    public static void syncRoundTrip(GameTestHelper helper) {
        CraftingChecklist checklist = new CraftingChecklist(true, List.of(
                new CraftingChecklist.Entry(Kind.RECIPE, State.DONE, Optional.empty(), false, false),
                new CraftingChecklist.Entry(Kind.SUPPLY, State.MISSING, Optional.empty(), false, false),
                new CraftingChecklist.Entry(Kind.DEPOSIT, State.UNLOADED, Optional.empty(), false, false),
                new CraftingChecklist.Entry(Kind.WORKSTATION, State.WRONG_KIND,
                        Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE)), false, true)
        ));
        List<MissingItem> missing = List.of(
                new MissingItem(new ItemStack(Items.IRON_INGOT), 3),
                new MissingItem(new ItemStack(Items.STICK), 1)
        );
        MessageSyncGolemWorkplace original = new MessageSyncGolemWorkplace(
                42, Workplace.EMPTY, Optional.empty(), Optional.empty(),
                Optional.empty(), List.of(), Optional.empty(), true,
                Optional.of(checklist), missing);

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MessageSyncGolemWorkplace.STREAM_CODEC.encode(buf, original);
        MessageSyncGolemWorkplace decoded = MessageSyncGolemWorkplace.STREAM_CODEC.decode(buf);

        helper.assertTrue(decoded.checklist().equals(Optional.of(checklist)), "Checklist must round-trip intact");
        helper.assertTrue(MissingItem.sameList(decoded.missingItems(), missing), "Missing items must round-trip intact");
        helper.succeed();
    }

    /**
     * All checklist states (0..4 open rows) fit inside CRAFTING_INSET without overlapping the tablet divider or strip,
     * and all checklist/missing_ingredient translation keys exist and never mention "seal".
     */
    public static void layoutAndLangChecks(GameTestHelper helper) {
        ContentRect inset = JobTabLayout.CRAFTING_INSET;
        int insetBottom = inset.y() + inset.height();
        for (int rows = 0; rows <= JobTabLayout.CHECKLIST_MAX_ROWS; rows++) {
            ContentRect area = JobTabLayout.checklistArea(rows);
            ContentRect list = JobTabLayout.craftingContainerList(rows);
            helper.assertTrue(area.y() >= inset.y(), "Checklist area must start inside inset for rows=" + rows);
            helper.assertTrue(area.y() + area.height() <= list.y(), "Checklist must not overlap container list for rows=" + rows);
            helper.assertTrue(list.y() + list.height() <= insetBottom, "Container list must stay inside inset for rows=" + rows);
            helper.assertTrue(list.y() + list.height() < JobTabLayout.TABLET_DIVIDER.y(), "Must not touch tablet divider for rows=" + rows);
        }

        Map<String, String> lang = SealFontGameTests.lang(helper);
        for (String key : List.of(
                "golem_status.principiamagica.missing_ingredient.needs",
                "gui.principiamagica.golem.checklist.recipe.done",
                "gui.principiamagica.golem.checklist.recipe.missing",
                "gui.principiamagica.golem.checklist.recipe.gone",
                "gui.principiamagica.golem.checklist.recipe.unloaded",
                "gui.principiamagica.golem.checklist.supply.done",
                "gui.principiamagica.golem.checklist.supply.missing",
                "gui.principiamagica.golem.checklist.supply.unloaded",
                "gui.principiamagica.golem.checklist.deposit.done",
                "gui.principiamagica.golem.checklist.deposit.missing",
                "gui.principiamagica.golem.checklist.deposit.unloaded",
                "gui.principiamagica.golem.checklist.workstation.done",
                "gui.principiamagica.golem.checklist.workstation.missing",
                "gui.principiamagica.golem.checklist.workstation.missing_mat",
                "gui.principiamagica.golem.checklist.workstation.missing_machine",
                "gui.principiamagica.golem.checklist.workstation.wrong_mat",
                "gui.principiamagica.golem.checklist.workstation.wrong_machine",
                "gui.principiamagica.golem.checklist.workstation.wrong_generic",
                "gui.principiamagica.golem.checklist.workstation.unloaded",
                "gui.principiamagica.golem.checklist.board.recipe.done",
                "gui.principiamagica.golem.checklist.board.recipe.missing",
                "gui.principiamagica.golem.checklist.board.recipe.gone",
                "gui.principiamagica.golem.checklist.board.recipe.unloaded",
                "gui.principiamagica.golem.checklist.board.supply.done",
                "gui.principiamagica.golem.checklist.board.supply.missing",
                "gui.principiamagica.golem.checklist.board.supply.unloaded",
                "gui.principiamagica.golem.checklist.board.deposit.done",
                "gui.principiamagica.golem.checklist.board.deposit.missing",
                "gui.principiamagica.golem.checklist.board.deposit.unloaded",
                "gui.principiamagica.golem.checklist.board.workstation.done",
                "gui.principiamagica.golem.checklist.board.workstation.missing",
                "gui.principiamagica.golem.checklist.board.workstation.missing_mat",
                "gui.principiamagica.golem.checklist.board.workstation.missing_machine",
                "gui.principiamagica.golem.checklist.board.workstation.wrong_mat",
                "gui.principiamagica.golem.checklist.board.workstation.wrong_machine",
                "gui.principiamagica.golem.checklist.board.workstation.wrong_generic",
                "gui.principiamagica.golem.checklist.board.workstation.unloaded")) {
            String value = lang.get(key);
            helper.assertTrue(value != null && !value.isBlank(), "Missing lang key: " + key);
            helper.assertTrue(!value.toLowerCase().contains("seal"), "Checklist hint must never mention seal: " + key + " = " + value);
        }

        // The row shows the short label, the tooltip the full sentence: every short label must fit the row on one line,
        // including the longest machine name it can name.
        int[] advances = SealFontGameTests.advances(helper);
        int rowTextWidth = JobTabLayout.checklistArea(1).width() - 18;
        for (String key : List.of(
                "gui.principiamagica.golem.checklist.recipe.done.short",
                "gui.principiamagica.golem.checklist.recipe.missing.short",
                "gui.principiamagica.golem.checklist.recipe.gone.short",
                "gui.principiamagica.golem.checklist.recipe.unloaded.short",
                "gui.principiamagica.golem.checklist.supply.done.short",
                "gui.principiamagica.golem.checklist.supply.missing.short",
                "gui.principiamagica.golem.checklist.supply.unloaded.short",
                "gui.principiamagica.golem.checklist.deposit.done.short",
                "gui.principiamagica.golem.checklist.deposit.missing.short",
                "gui.principiamagica.golem.checklist.deposit.unloaded.short",
                "gui.principiamagica.golem.checklist.workstation.done.short",
                "gui.principiamagica.golem.checklist.workstation.missing.short",
                "gui.principiamagica.golem.checklist.workstation.missing_mat.short",
                "gui.principiamagica.golem.checklist.workstation.missing_machine.short",
                "gui.principiamagica.golem.checklist.workstation.wrong_mat.short",
                "gui.principiamagica.golem.checklist.workstation.wrong_machine.short",
                "gui.principiamagica.golem.checklist.workstation.wrong_generic.short",
                "gui.principiamagica.golem.checklist.workstation.unloaded.short",
                "gui.principiamagica.golem.checklist.board.recipe.done.short",
                "gui.principiamagica.golem.checklist.board.recipe.missing.short",
                "gui.principiamagica.golem.checklist.board.recipe.gone.short",
                "gui.principiamagica.golem.checklist.board.recipe.unloaded.short",
                "gui.principiamagica.golem.checklist.board.supply.done.short",
                "gui.principiamagica.golem.checklist.board.supply.missing.short",
                "gui.principiamagica.golem.checklist.board.supply.unloaded.short",
                "gui.principiamagica.golem.checklist.board.deposit.done.short",
                "gui.principiamagica.golem.checklist.board.deposit.missing.short",
                "gui.principiamagica.golem.checklist.board.deposit.unloaded.short",
                "gui.principiamagica.golem.checklist.board.workstation.done.short",
                "gui.principiamagica.golem.checklist.board.workstation.missing.short",
                "gui.principiamagica.golem.checklist.board.workstation.missing_mat.short",
                "gui.principiamagica.golem.checklist.board.workstation.missing_machine.short",
                "gui.principiamagica.golem.checklist.board.workstation.wrong_mat.short",
                "gui.principiamagica.golem.checklist.board.workstation.wrong_machine.short",
                "gui.principiamagica.golem.checklist.board.workstation.wrong_generic.short",
                "gui.principiamagica.golem.checklist.board.workstation.unloaded.short")) {
            String value = lang.get(key);
            helper.assertTrue(value != null && !value.isBlank(), "Missing short lang key: " + key);
            String text = value.replace("%1$s", "Blast Furnace");
            int width = SealFontGameTests.width(advances, text);
            helper.assertTrue(width <= rowTextWidth, "Checklist short line '" + text + "' (" + key + ") is " + width
                    + " pixels wide, the row has " + rowTextWidth);
        }
        helper.succeed();
    }
}
