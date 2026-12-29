// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardScreen;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Lets JEI drag a stack onto the order board panel to select the craftable it makes on the Craft tab, see {@link OrderBoardScreen#pickFromJei}.
 * Nothing is ordered by a drop: the player sets the amount and presses the order button.
 * <p>
 * Everything here is JEI's API: the class is only loaded by JEI, so the mod runs without JEI.
 */
public class OrderBoardGhostHandler implements IGhostIngredientHandler<OrderBoardScreen> {

    @Override
    public <I> List<Target<I>> getTargetsTyped(OrderBoardScreen gui, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isEmpty()) {
            return List.of();
        }

        ItemStack item = stack.get();
        return List.of(new Target<I>() {
            @Override
            public Rect2i getArea() {
                return gui.craftDropArea();
            }

            @Override
            public void accept(I ignored) {
                gui.pickFromJei(item);
            }
        });
    }

    @Override
    public void onComplete() {
    }
}
