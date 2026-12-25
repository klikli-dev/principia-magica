// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardScreen;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Lets JEI drag a fuel onto the fuel cell of a machine on the order board. The drop is the same edit as a click with the fuel on the cursor: the screen
 * sends it, and the server validates it. Only a fuel is offered, and only while a machine's fuel is shown, see {@link OrderBoardScreen#fuelDrop}.
 * <p>
 * Any other stack dropped on the board's panel selects the craftable it makes in the order panel, see {@link OrderBoardScreen#pickFromJei}. Nothing is
 * ordered by a drop: the player sets the amount and presses the order button.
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
        OrderBoardScreen.FuelDrop drop = gui.fuelDrop();
        if (drop != null && isFuel(item)) {
            return List.of(new Target<I>() {
                @Override
                public Rect2i getArea() {
                    return drop.area();
                }

                @Override
                public void accept(I ignored) {
                    gui.dropFuel(item);
                }
            });
        }

        // Any other stack selects the craftable it makes in the order panel; nothing is ordered, see OrderBoardScreen#pickFromJei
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

    private static boolean isFuel(ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && minecraft.level.fuelValues().isFuel(stack);
    }
}
