// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * The Recipe Tablet slot of the golem menu, on the golem tab. It is always there, so a tablet can be taken out even when the golem has no crafting
 * axiom.
 */
final class GolemTabletSlot extends GolemSideSlot {

    GolemTabletSlot(GolemMenu menu, Container container, int x, int y) {
        super(menu, container, 0, x, y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return this.menu.canPlaceTablet(stack) && super.mayPlace(stack);
    }
}
