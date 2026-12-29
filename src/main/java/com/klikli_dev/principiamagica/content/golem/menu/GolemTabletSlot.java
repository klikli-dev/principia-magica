// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Recipe Tablet slot of the golem menu. Active only on the job tab of a crafting golem.
 */
final class GolemTabletSlot extends Slot {
    private final GolemMenu menu;

    GolemTabletSlot(GolemMenu menu, Container container, int x, int y) {
        super(container, 0, x, y);
        this.menu = menu;
    }

    @Override
    public boolean isActive() {
        return this.menu.isTabletSlotActive();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return this.isActive() && this.menu.canPlaceTablet(stack) && super.mayPlace(stack);
    }
}
