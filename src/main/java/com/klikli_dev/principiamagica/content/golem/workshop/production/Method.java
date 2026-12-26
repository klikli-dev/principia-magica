// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * One way to make an item: a recipe, as the planner sees it. A crafting recipe is a method whose ingredients are its cells; a machine recipe is one
 * too, with {@code machine} set, so a step made by it is run in a machine.
 * <p>
 * The first output is the result, and its count is what one craft makes. The other outputs are made with every craft, as the result is. The
 * remainders that a cell leaves behind are made per item taken, see {@link Cell#remainder}.
 *
 * @param id      a name of the recipe, saved with the steps that use it; it must not be empty and not longer than {@link ProductionLimits#MAX_ID}
 * @param machine true if a machine makes the result, false if a golem crafts it
 * @param cells   the ingredient cells of one craft, in order
 * @param outputs the result first, then the other outputs of one craft
 */
public record Method(String id, boolean machine, List<Cell> cells, List<ItemStack> outputs,
                     Function<List<ItemStack>, Optional<List<ItemStack>>> crafting) {

    /**
     * A method without a crafting check: any item each cell accepts fills it, and the cells' remainders are what they leave behind.
     */
    public Method(String id, boolean machine, List<Cell> cells, List<ItemStack> outputs) {
        this(id, machine, cells, outputs, null);
    }

    public Method {
        id = id == null ? "" : id;
        cells = List.copyOf(cells == null ? List.of() : cells);
        outputs = List.copyOf(outputs == null ? List.of() : outputs.stream().map(ItemStack::copy).toList());
    }

    /**
     * @return the result, a stack whose count is what one craft makes
     */
    public ItemStack result() {
        return this.outputs.get(0);
    }

    /**
     * @return what is wrong with the method, or empty if the planner may use it. The planner never uses a method with a problem.
     */
    public Optional<String> problem() {
        if (this.id.isEmpty() || this.id.length() > ProductionLimits.MAX_ID) {
            return Optional.of("a method has a name of 1 to " + ProductionLimits.MAX_ID + " characters");
        }
        if (this.outputs.isEmpty() || this.result().isEmpty() || this.result().getCount() < 1 || this.result().getCount() > ProductionLimits.MAX_COUNT) {
            return Optional.of("a method makes a result of at least one item");
        }
        if (this.outputs.stream().anyMatch(ItemStack::isEmpty)) {
            return Optional.of("a method output is empty");
        }
        if (this.cells.size() > ProductionLimits.MAX_CELLS) {
            return Optional.of("a method has at most " + ProductionLimits.MAX_CELLS + " cells");
        }
        List<String> problems = new ArrayList<>();
        for (Cell cell : this.cells) {
            cell.problem().ifPresent(problems::add);
        }
        return problems.isEmpty() ? Optional.empty() : Optional.of(problems.getFirst());
    }
}
