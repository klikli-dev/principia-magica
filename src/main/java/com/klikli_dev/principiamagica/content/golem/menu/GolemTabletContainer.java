// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The golem's Recipe Tablet as a one-slot container, for the tablet slots of the golem menu. On the server the slot is the golem's tablet: taking
 * the tablet out ends the run, and putting one in replaces the golem's tablet, the same as a swap by right-click, see
 * {@link GolemEntity#takeTablet} and {@link GolemEntity#putTablet}.
 * <p>
 * The tablet is server state and is not synced with the golem, so the client keeps its own copy. Vanilla's slot sync sets that copy.
 */
final class GolemTabletContainer implements Container {
    private final GolemEntity golem;
    private final Player player;
    private ItemStack clientTablet = ItemStack.EMPTY;

    GolemTabletContainer(GolemEntity golem, Player player) {
        this.golem = golem;
        this.player = player;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return this.getItem(0).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.golem.level().isClientSide() ? this.clientTablet : this.golem.getTablet();
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        return this.takeOut();
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return this.takeOut();
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (this.golem.level().isClientSide()) {
            this.clientTablet = stack.copy();
            return;
        }

        if (stack.isEmpty()) {
            // A swap or a cleared slot: the tablet the golem held must not vanish, so it goes back to the player
            ItemStack taken = this.golem.takeTablet();
            if (!taken.isEmpty()) {
                this.player.getInventory().placeItemBackInInventory(taken);
            }
            return;
        }

        this.golem.putTablet(stack);
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return this.golem.isAlive();
    }

    @Override
    public void clearContent() {
    }

    /**
     * Server side the tablet is taken from the golem. The client only waits for the server to change its copy.
     */
    private ItemStack takeOut() {
        if (this.golem.level().isClientSide()) {
            ItemStack shown = this.clientTablet;
            this.clientTablet = ItemStack.EMPTY;
            return shown;
        }

        return this.golem.takeTablet();
    }
}
