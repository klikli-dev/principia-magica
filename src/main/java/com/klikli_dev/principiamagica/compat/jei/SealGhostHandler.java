// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.seal.client.SealScreen;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lets JEI drag an item onto the seal screen's slots. The drop is the same edit as a click with the item on the cursor: the screen sends it,
 * and the server validates it.
 */
public class SealGhostHandler implements IGhostIngredientHandler<SealScreen> {

    @Override
    public <I> List<Target<I>> getTargetsTyped(SealScreen gui, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isEmpty()) {
            return List.of();
        }

        List<Target<I>> targets = new ArrayList<>();
        for (SealScreen.DropTarget drop : gui.dropTargets()) {
            ItemStack item = stack.get();
            targets.add(new Target<I>() {
                @Override
                public Rect2i getArea() {
                    return drop.area();
                }

                @Override
                public void accept(I ignored) {
                    gui.drop(drop, item);
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
