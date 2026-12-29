// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.item.MachineTabletAction;
import com.klikli_dev.principiamagica.content.golem.item.MachineTabletEdits;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletTransfer;
import com.klikli_dev.principiamagica.content.golem.item.TabletAction;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The part of a JEI transfer into a Recipe Tablet that needs no JEI: the crafting grid of the shown items, the machine form of a shown recipe, and the
 * actions the screen sends for each. The machine actions are applied in order, as the server applies them, so the test checks the form that is written.
 */
public class RecipeTabletTransferGameTests {

    /**
     * The shown items go to their cells: grid slot 1 is the first cell, slot 9 the last, and the result slot and a slot past the grid are not cells.
     */
    public static void transferGridPlacesEachShownSlotInItsCell(GameTestHelper helper) {
        ItemStack first = new ItemStack(Items.IRON_INGOT, 4);
        ItemStack middle = new ItemStack(Items.GOLD_INGOT);
        ItemStack last = new ItemStack(Items.DIAMOND);
        List<ItemStack> grid = RecipeTabletTransfer.grid(Map.of(
                1, first, 5, middle, 9, last, 0, new ItemStack(Items.STICK), 10, new ItemStack(Items.REDSTONE)));

        helper.assertTrue(grid.size() == TabletRecipe.SIZE, "The grid has one entry per cell");
        helper.assertTrue(ItemStack.isSameItem(grid.get(0), first) && grid.get(0).getCount() == 1,
                "Grid slot 1 is the first cell, with one item of the shown stack");
        helper.assertTrue(ItemStack.isSameItem(grid.get(4), middle), "Grid slot 5 is the centre cell");
        helper.assertTrue(ItemStack.isSameItem(grid.get(8), last), "Grid slot 9 is the last cell");
        long filled = grid.stream().filter(stack -> !stack.isEmpty()).count();
        helper.assertTrue(filled == 3, "Only the grid's slots are cells: the result slot and the slot past the grid are ignored");
        helper.succeed();
    }

    /**
     * A machine form needs at least one shown input, no empty input, at most as many inputs as a machine has cells, and a shown output.
     */
    public static void transferMachineNeedsAnInputAndAnOutput(GameTestHelper helper) {
        Identifier drying = dryingBlock();
        ItemStack input = new ItemStack(Items.IRON_INGOT);
        ItemStack output = new ItemStack(Items.IRON_BLOCK, 4);

        helper.assertTrue(RecipeTabletTransfer.machine(drying, List.of(), output).isEmpty(), "A recipe with no shown input writes nothing");
        helper.assertTrue(RecipeTabletTransfer.machine(drying, List.of(ItemStack.EMPTY), output).isEmpty(), "An empty input is refused");
        helper.assertTrue(RecipeTabletTransfer.machine(drying, List.of(input), ItemStack.EMPTY).isEmpty(), "A recipe with no shown output writes nothing");
        helper.assertTrue(RecipeTabletTransfer.machine(drying, Collections.nCopies(MachineRecipe.MAX_INPUTS + 1, input), output).isEmpty(),
                "More inputs than a machine has cells are refused");

        Optional<MachineRecipe> recipe = RecipeTabletTransfer.machine(drying, List.of(input), output);
        helper.assertTrue(recipe.isPresent(), "A shown input and output make a machine form");
        helper.assertTrue(recipe.get().block().equals(drying), "The machine is the given block");
        helper.assertTrue(recipe.get().inputs().size() == 1 && recipe.get().inputs().get(0).count() == 1,
                "Each shown input is one input of one item per craft");
        helper.assertTrue(recipe.get().output().getCount() == 4, "The shown output keeps its count");
        helper.succeed();
    }

    /**
     * The actions the screen sends for a machine form, applied in order from a blank tablet, make that form: the machine, its inputs with counts, and
     * the output with its count. A drying slab's recipe is also valid, so the machine is the one the golem feeds.
     */
    public static void transferMachineIsWrittenAsTheScreenSendsIt(GameTestHelper helper) {
        MachineRecipe written = new MachineRecipe(dryingBlock(), List.of(
                new MachineRecipe.Input(new ItemStack(Items.IRON_INGOT), 1),
                new MachineRecipe.Input(new ItemStack(Items.GOLD_INGOT), 3)),
                new ItemStack(Items.IRON_BLOCK, 4), Optional.empty(), Optional.empty());

        Optional<MachineRecipe> form = Optional.empty();
        for (MachineTabletAction action : RecipeTabletTransfer.machineActions(written)) {
            form = MachineTabletEdits.apply(helper.getLevel(), form, action);
        }
        helper.assertTrue(form.equals(Optional.of(written)), "Applied in order, the actions make the recipe the screen wrote");
        helper.assertTrue(MachineRecipes.problem(written).isEmpty(), "The written recipe is a valid machine form");
        helper.succeed();
    }

    /**
     * A crafting transfer sets all nine cells in order, and a cell with nothing shown is cleared, not left as it was.
     */
    public static void transferCraftingSetsEveryCell(GameTestHelper helper) {
        List<ItemStack> grid = RecipeTabletTransfer.grid(Map.of(1, new ItemStack(Items.STICK)));
        List<TabletAction> actions = RecipeTabletTransfer.craftingActions(grid);

        helper.assertTrue(actions.size() == TabletRecipe.SIZE, "One action per cell");
        for (int index = 0; index < actions.size(); index++) {
            TabletAction action = actions.get(index);
            helper.assertTrue(action.kind() == TabletAction.Kind.SET_CELL && action.index() == index, "Cell " + index + " is set in order");
        }
        helper.assertTrue(ItemStack.isSameItem(actions.get(0).stack(), new ItemStack(Items.STICK)), "The shown stick is in the first cell");
        helper.assertTrue(actions.get(1).stack().isEmpty(), "A cell with nothing shown is written empty");
        helper.succeed();
    }

    /**
     * @return the id of the drying slab's block, the machine that a drying recipe is written in
     */
    private static Identifier dryingBlock() {
        return BuiltInRegistries.BLOCK.getKey(Block.byItem(ItemRegistry.DRYING_SLAB.get()));
    }
}
