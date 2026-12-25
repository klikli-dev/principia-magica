// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.golem.item.client.RecipeTabletScreen;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lets JEI drag an item onto a Recipe Tablet's cells. The drop is the same edit as a click with the item on the cursor: the screen sends it, and
 * the server validates it.
 * <p>
 * On the Crafting form every cell takes an item. On the Machine form the machine cell takes a block item, the inputs take an item from the next free
 * input up to the last input cell, and the output takes an item. The machine targets are offered only with a machine form, so the drop is always one
 * the machine can take.
 */
public class RecipeTabletGhostHandler implements IGhostIngredientHandler<RecipeTabletScreen> {

    @Override
    public <I> List<Target<I>> getTargetsTyped(RecipeTabletScreen gui, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isEmpty()) {
            return List.of();
        }

        ItemStack item = stack.get();
        List<Target<I>> targets = new ArrayList<>();
        if (gui.form() == RecipeTabletScreen.Form.CRAFTING) {
            for (int index = 0; index < TabletRecipe.SIZE; index++) {
                targets.add(craftingTarget(gui, index, item));
            }
        } else {
            machineTargets(gui, item, targets);
        }
        return targets;
    }

    /**
     * The machine targets: the machine cell for a block item, and, with a machine form, the inputs from the first to the next free one, and the output.
     */
    private static <I> void machineTargets(RecipeTabletScreen gui, ItemStack item, List<Target<I>> targets) {
        if (item.getItem() instanceof BlockItem) {
            targets.add(machineTarget(gui, RecipeTabletScreen.MACHINE_CELL, item));
        }
        if (!gui.hasMachine()) {
            return;
        }

        int last = Math.min(gui.inputCount(), MachineRecipe.MAX_INPUTS - 1);
        for (int index = 0; index <= last; index++) {
            targets.add(machineTarget(gui, index, item));
        }
        targets.add(machineTarget(gui, RecipeTabletScreen.OUTPUT_CELL, item));
    }

    private static <I> Target<I> craftingTarget(RecipeTabletScreen gui, int cell, ItemStack item) {
        return new Target<I>() {
            @Override
            public Rect2i getArea() {
                return area(gui.area(cell));
            }

            @Override
            public void accept(I ignored) {
                gui.set(cell, item.copyWithCount(1));
            }
        };
    }

    private static <I> Target<I> machineTarget(RecipeTabletScreen gui, int target, ItemStack item) {
        return new Target<I>() {
            @Override
            public Rect2i getArea() {
                return area(gui.machineArea(target));
            }

            @Override
            public void accept(I ignored) {
                gui.dropMachine(target, item.copyWithCount(1));
            }
        };
    }

    private static Rect2i area(RecipeTabletScreen.Rect area) {
        return new Rect2i(area.x(), area.y(), area.width(), area.height());
    }

    @Override
    public void onComplete() {
    }
}
