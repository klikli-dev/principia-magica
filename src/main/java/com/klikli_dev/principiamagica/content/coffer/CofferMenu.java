// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.coffer;

import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The coffer menu: the coffer's slots in a grid, then the player inventory and hotbar. Shift-click moves stacks between the two.
 * <p>
 * The menu tells the coffer that it is open while it exists, like a chest menu does, so the coffer opens for the player and closes when the
 * menu closes.
 */
public class CofferMenu extends AbstractContainerMenu {

    private final Container container;
    private final CofferTier tier;

    public CofferMenu(int containerId, Inventory playerInventory, Container container, CofferTier tier) {
        super(MenuRegistry.COFFER.get(), containerId);
        this.container = container;
        this.tier = tier;
        checkContainerSize(container, tier.slots());
        container.startOpen(playerInventory.player);

        for (int row = 0; row < tier.rows(); row++) {
            for (int column = 0; column < tier.columns(); column++) {
                this.addSlot(new Slot(container, row * tier.columns() + column, CofferLayout.containerX(column), CofferLayout.containerY(row)));
            }
        }

        for (int row = 0; row < CofferLayout.PLAYER_ROWS; row++) {
            for (int column = 0; column < CofferLayout.PLAYER_COLUMNS; column++) {
                this.addSlot(new Slot(playerInventory, column + row * CofferLayout.PLAYER_COLUMNS + CofferLayout.PLAYER_COLUMNS,
                        CofferLayout.playerX(tier) + column * CofferLayout.SLOT_SIZE, CofferLayout.playerY(tier) + row * CofferLayout.SLOT_SIZE));
            }
        }

        for (int column = 0; column < CofferLayout.PLAYER_COLUMNS; column++) {
            this.addSlot(new Slot(playerInventory, column,
                    CofferLayout.playerX(tier) + column * CofferLayout.SLOT_SIZE, CofferLayout.hotbarY(tier)));
        }
    }

    /**
     * Reads the coffer from the buffer written by {@link CofferBlock}: its position, then its tier. On the client the coffer is looked up in the
     * level, a missing coffer gives an empty stand-in of the same size.
     */
    public static CofferMenu fromNetwork(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        CofferTier tier = CofferTier.values()[buf.readVarInt()];
        Container container = playerInventory.player.level().getBlockEntity(pos) instanceof CofferBlockEntity coffer
                ? coffer
                : new SimpleContainer(tier.slots());
        return new CofferMenu(containerId, playerInventory, container, tier);
    }

    public CofferTier tier() {
        return this.tier;
    }

    /**
     * @return the coffer this menu shows.
     */
    public Container getContainer() {
        return this.container;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }

    /**
     * Shift-click moves a stack from the coffer to the player inventory, and from the player inventory into the coffer.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            int containerSlots = this.tier.slots();
            if (index < containerSlots) {
                if (!this.moveItemStackTo(stack, containerSlots, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, 0, containerSlots, false)) {
                return ItemStack.EMPTY;
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stack.getCount() == moved.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stack);
        }

        return moved;
    }
}
