// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import net.minecraft.world.item.ItemStack;

/**
 * What a Recipe Tablet makes for the workshop, in one of its two forms: a crafting recipe, which the golem crafts itself from its pouch (see
 * {@link TabletRecipe}), or a machine recipe, which the golem feeds into a machine and collects from it later (see {@link MachineRecipe}).
 * <p>
 * The workshop treats both alike through this interface: a recipe makes a result, and a tablet may be blank. The form decides how the golems make
 * the result, and nothing else.
 */
public sealed interface WorkshopRecipe permits TabletRecipe, MachineRecipe {

    /**
     * @return what one craft makes: the crafting result, or the output one run of the machine gives
     */
    ItemStack result();

    /**
     * @return true if the recipe holds nothing yet: a tablet that was never written
     */
    boolean isBlank();
}
