// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * The Recipe Tablet slot of the golem menu. There are two of them over the golem's tablet: one on the golem tab, which is always there so a
 * tablet can be taken out even when the golem has no crafting axiom, and one on the job tab, which only shows for the crafting job.
 */
final class GolemTabletSlot extends GolemSideSlot {

    /**
     * The job tab's tablet slot, shown for the crafting job only.
     */
    private final boolean onJobTab;

    GolemTabletSlot(GolemMenu menu, Container container, int x, int y, boolean onJobTab) {
        super(menu, container, 0, x, y);
        this.onJobTab = onJobTab;
    }

    @Override
    public boolean isActive() {
        return this.onJobTab ? this.menu.isCraftingTabletActive() : this.menu.isGolemSideActive();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return this.isActive() && this.menu.canPlaceTablet(stack) && super.mayPlace(stack);
    }
}
