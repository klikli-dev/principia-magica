// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The golem's Recipe Tablet as a one-slot container, for the tablet slots of the golem menu. On the server the slot is the golem's tablet: taking
 * the tablet out ends the run, and putting one in replaces the golem's tablet, the same as a swap by right-click, see
 * {@link GolemEntity#takeTablet} and {@link GolemEntity#putTablet}.
 * <p>
 * Like {@link AxiomContainer}, the stack the slot shows is cached, so vanilla can hold on to it and shrink it in place. The cache is dropped on every
 * change. Vanilla moves the tablet itself before it clears the slot: a shift-click, a swap with an empty slot, or a number key all hand the stack out
 * first, and then call {@link #setItem} with an empty stack. So clearing only takes the golem's tablet and never gives a stack back, which would
 * duplicate it.
 * <p>
 * The tablet is server state and is not synced with the golem, so the client keeps its own copy. Vanilla's slot sync sets that copy.
 */
final class GolemTabletContainer implements Container {
    private final GolemEntity golem;
    private @Nullable ItemStack cachedSource;
    private ItemStack cachedStack = ItemStack.EMPTY;
    private ItemStack clientTablet = ItemStack.EMPTY;

    GolemTabletContainer(GolemEntity golem) {
        this.golem = golem;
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
        if (this.golem.level().isClientSide()) {
            return this.clientTablet;
        }

        ItemStack tablet = this.golem.getTablet();
        if (tablet.isEmpty()) {
            this.invalidate();
            return ItemStack.EMPTY;
        }

        if (this.cachedSource == null || !ItemStack.isSameItemSameComponents(tablet, this.cachedSource)) {
            this.cachedSource = tablet;
            this.cachedStack = tablet.copy();
        }

        return this.cachedStack;
    }

    /**
     * Takes the golem's tablet out, and ends its run. The stack goes to vanilla, which puts it on the cursor or in the inventory.
     */
    @Override
    public ItemStack removeItem(int slot, int count) {
        return this.takeOut();
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return this.takeOut();
    }

    /**
     * A stack puts a tablet in, replacing the golem's; the replaced tablet is the one vanilla already holds. An empty stack only clears the golem's
     * tablet, see the class comment: the tablet was moved out by vanilla before this call.
     */
    @Override
    public void setItem(int slot, ItemStack stack) {
        if (this.golem.level().isClientSide()) {
            this.clientTablet = stack.copy();
            return;
        }

        this.invalidate();
        if (stack.isEmpty()) {
            this.golem.takeTablet();
        } else {
            this.golem.putTablet(stack);
        }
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

    private ItemStack takeOut() {
        if (this.golem.level().isClientSide()) {
            ItemStack shown = this.clientTablet;
            this.clientTablet = ItemStack.EMPTY;
            return shown;
        }

        this.invalidate();
        return this.golem.takeTablet();
    }

    private void invalidate() {
        this.cachedSource = null;
        this.cachedStack = ItemStack.EMPTY;
    }
}
