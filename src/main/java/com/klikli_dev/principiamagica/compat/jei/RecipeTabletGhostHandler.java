// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.golem.item.client.RecipeTabletScreen;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lets JEI drag an item onto a Recipe Tablet's cells. The drop is the same edit as a click with the item on the cursor: the screen sends it, and
 * the server validates it.
 */
public class RecipeTabletGhostHandler implements IGhostIngredientHandler<RecipeTabletScreen> {

    @Override
    public <I> List<Target<I>> getTargetsTyped(RecipeTabletScreen gui, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isEmpty() || gui.form() != RecipeTabletScreen.Form.CRAFTING) {
            return List.of();
        }

        List<Target<I>> targets = new ArrayList<>();
        for (int index = 0; index < TabletRecipe.SIZE; index++) {
            int cell = index;
            ItemStack item = stack.get();
            RecipeTabletScreen.Rect area = gui.area(cell);
            targets.add(new Target<I>() {
                @Override
                public Rect2i getArea() {
                    return new Rect2i(area.x(), area.y(), area.width(), area.height());
                }

                @Override
                public void accept(I ignored) {
                    gui.set(cell, item.copyWithCount(1));
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
