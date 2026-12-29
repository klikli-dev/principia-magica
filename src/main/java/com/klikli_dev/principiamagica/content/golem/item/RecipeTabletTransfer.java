// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The part of a JEI transfer into a Recipe Tablet that does not need JEI: which crafting cell a grid slot is, which machine form a shown recipe makes,
 * and the actions the screen sends for each. The JEI side, in the compat package, only reads what JEI shows and sends these, so this part is tested
 * without JEI.
 */
public final class RecipeTabletTransfer {

    /**
     * The first crafting grid slot of a crafting table's menu: slot 0 is the result, and slots 1 to 9 are the grid, row by row.
     */
    public static final int FIRST_GRID_SLOT = 1;

    private RecipeTabletTransfer() {
    }

    /**
     * @param shown the items JEI shows, keyed by their crafting grid slot, see {@link #FIRST_GRID_SLOT}
     * @return the nine cells of the crafting grid, row by row: the shown item of each slot, a single item, or empty where none is shown. Slots outside
     * the grid are ignored.
     */
    public static List<ItemStack> grid(Map<Integer, ItemStack> shown) {
        List<ItemStack> cells = new ArrayList<>(Collections.nCopies(TabletRecipe.SIZE, ItemStack.EMPTY));
        shown.forEach((slot, stack) -> {
            int cell = slot - FIRST_GRID_SLOT;
            if (cell >= 0 && cell < cells.size() && !stack.isEmpty()) {
                cells.set(cell, stack.copyWithCount(1));
            }
        });
        return cells;
    }

    /**
     * The machine form of a shown recipe: the machine's block, one input per shown item with a count of one, and the shown output. Empty if the
     * recipe has no input, more inputs than a machine has cells, an empty input, or no output.
     *
     * @param block  the id of the machine's block
     * @param inputs the shown inputs, in order
     * @param output the shown output
     */
    public static Optional<MachineRecipe> machine(Identifier block, List<ItemStack> inputs, ItemStack output) {
        if (inputs.isEmpty() || inputs.size() > MachineRecipe.MAX_INPUTS || output.isEmpty() || inputs.stream().anyMatch(ItemStack::isEmpty)) {
            return Optional.empty();
        }

        List<MachineRecipe.Input> cells = inputs.stream().map(stack -> new MachineRecipe.Input(stack, 1)).toList();
        return Optional.of(new MachineRecipe(block, cells, output, Optional.empty(), Optional.empty()));
    }

    /**
     * The actions that write a crafting grid: one set per cell, in order, an empty stack clearing its cell.
     *
     * @param grid the nine cells, see {@link #grid}
     */
    public static List<TabletAction> craftingActions(List<ItemStack> grid) {
        List<TabletAction> actions = new ArrayList<>();
        for (int index = 0; index < TabletRecipe.SIZE; index++) {
            actions.add(new TabletAction(TabletAction.Kind.SET_CELL, index, grid.get(index)));
        }
        return actions;
    }

    /**
     * The actions that write a machine form in one go, as the screen sends them: the machine is cleared, then set to its block, then its inputs are
     * set in order with their counts, and the output with its count. Applied in order to a tablet, they make the recipe, see
     * {@link MachineTabletEdits#apply}.
     *
     * @param recipe the machine form to write
     */
    public static List<MachineTabletAction> machineActions(MachineRecipe recipe) {
        List<MachineTabletAction> actions = new ArrayList<>();
        actions.add(MachineTabletAction.clearMachine());
        actions.add(MachineTabletAction.setMachine(new ItemStack(BuiltInRegistries.BLOCK.getValue(recipe.block()).asItem())));
        for (int index = 0; index < recipe.inputs().size(); index++) {
            MachineRecipe.Input input = recipe.inputs().get(index);
            actions.add(MachineTabletAction.setInput(index, input.item()));
            if (input.count() != 1) {
                actions.add(MachineTabletAction.setInputCount(index, input.count()));
            }
        }
        actions.add(MachineTabletAction.setOutput(recipe.output()));
        actions.add(MachineTabletAction.setOutputCount(recipe.output().getCount()));
        return actions;
    }
}
