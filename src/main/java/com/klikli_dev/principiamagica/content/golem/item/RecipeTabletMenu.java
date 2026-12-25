// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipes;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The menu of a Recipe Tablet's pattern, for a tablet in the player's inventory. The grid is not a set of slots: the pattern is the tablet's own
 * data, and the screen edits it with {@link TabletAction}s. The server applies an edit only while the player holds a Stylus, and the tablet is
 * still in the slot the menu opened for.
 * <p>
 * A stack of tablets is written one at a time: one tablet leaves the stack, takes the edit, and goes back to the slot if the slot is empty, or
 * into the player's inventory (or the world) otherwise. Nothing is lost.
 */
public class RecipeTabletMenu extends AbstractContainerMenu {

    /**
     * The first menu slot of the player's hotbar. The inventory rows come before it, the hotbar after.
     */
    private static final int HOTBAR_START = RecipeTabletLayout.PLAYER_COLUMNS * RecipeTabletLayout.PLAYER_ROWS;
    private static final int PLAYER_SLOTS = HOTBAR_START + RecipeTabletLayout.PLAYER_COLUMNS;

    private final Inventory inventory;
    private final int slot;
    private int lockedSlotId = -1;

    public RecipeTabletMenu(int containerId, Inventory inventory, int slot) {
        super(MenuRegistry.RECIPE_TABLET.get(), containerId);
        this.inventory = inventory;
        this.slot = slot;

        for (int row = 0; row < RecipeTabletLayout.PLAYER_ROWS; row++) {
            for (int column = 0; column < RecipeTabletLayout.PLAYER_COLUMNS; column++) {
                this.addPlayerSlot(inventory, column + row * RecipeTabletLayout.PLAYER_COLUMNS + RecipeTabletLayout.PLAYER_COLUMNS,
                        RecipeTabletLayout.playerX(column), RecipeTabletLayout.mainY(row));
            }
        }
        for (int column = 0; column < RecipeTabletLayout.PLAYER_COLUMNS; column++) {
            this.addPlayerSlot(inventory, column, RecipeTabletLayout.playerX(column), RecipeTabletLayout.HOTBAR_Y);
        }
    }

    /**
     * Adds the player's slot of the inventory index. The tablet's own slot is locked, see {@link LockedSlot}.
     */
    private void addPlayerSlot(Inventory inventory, int index, int x, int y) {
        if (index == this.slot) {
            this.lockedSlotId = this.slots.size();
            this.addSlot(new LockedSlot(inventory, index, x, y));
        } else {
            this.addSlot(new Slot(inventory, index, x, y));
        }
    }

    /**
     * The slot of the tablet being written. Its item cannot be picked up, placed, thrown, or collected by a double click, so the tablet stays
     * where it is while the screen is open.
     */
    private static final class LockedSlot extends Slot {
        private LockedSlot(Inventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    /**
     * Reads the menu from the buffer written by {@link #openHeld}: the inventory slot of the tablet.
     */
    public static RecipeTabletMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new RecipeTabletMenu(containerId, inventory, buf.readVarInt());
    }

    /**
     * Opens the tablet's pattern for the tablet in the slot. Nothing opens if the slot holds no tablet.
     */
    public static void openHeld(ServerPlayer player, int slot) {
        if (!(player.getInventory().getItem(slot).getItem() instanceof RecipeTabletItem)) {
            return;
        }

        player.openMenu(new HeldProvider(slot), buf -> buf.writeVarInt(slot));
    }

    private record HeldProvider(int slot) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return Component.translatable(ItemRegistry.RECIPE_TABLET.get().getDescriptionId());
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
            return new RecipeTabletMenu(containerId, playerInventory, this.slot);
        }
    }

    /**
     * @return the inventory slot of the tablet the menu edits
     */
    public int slot() {
        return this.slot;
    }

    /**
     * @return the tablet the menu edits, as the inventory holds it now
     */
    public ItemStack tablet() {
        return this.inventory.getItem(this.slot);
    }

    /**
     * @return the pattern of the tablet, as the inventory holds it now
     */
    public List<ItemStack> pattern() {
        return RecipeTabletItem.recipeOf(this.tablet()).pattern();
    }

    /**
     * @return true if the inventory holds a Stylus, which is what writes a pattern. Both the screen and the server check it.
     */
    public static boolean hasStylus(Inventory inventory) {
        return inventory.contains(stack -> stack.getItem() instanceof StylusItem);
    }

    /**
     * @return true if the player holds a Stylus, see {@link #hasStylus}
     */
    public boolean hasStylus() {
        return hasStylus(this.inventory);
    }

    /**
     * The menu is open while the slot still holds a tablet.
     */
    @Override
    public boolean stillValid(Player player) {
        return player.getInventory() == this.inventory && this.tablet().getItem() instanceof RecipeTabletItem;
    }

    /**
     * Applies an edit from the screen. Server side only. An edit without a Stylus, once the tablet is gone from its slot, or with a cell out of range
     * does nothing.
     */
    public void apply(ServerPlayer player, TabletAction action) {
        if (!this.stillValid(player) || !hasStylus(this.inventory) || !(player.level() instanceof ServerLevel level)) {
            return;
        }

        List<ItemStack> pattern = new ArrayList<>(this.pattern());
        switch (action.kind()) {
            case SET_CELL -> {
                if (action.index() < 0 || action.index() >= TabletRecipe.SIZE) {
                    return;
                }
                pattern.set(action.index(), action.stack().isEmpty() ? ItemStack.EMPTY : action.stack().copyWithCount(1));
            }
            case CLEAR -> pattern.replaceAll(stack -> ItemStack.EMPTY);
            default -> {
                return;
            }
        }

        // A tablet holding a machine form shows a blank pattern: a blank edit must not take the machine form away
        boolean blank = pattern.stream().allMatch(ItemStack::isEmpty);
        if (blank && RecipeTabletItem.machineOf(this.tablet()).isPresent()) {
            return;
        }

        TabletRecipe written = blank ? null : TabletRecipes.resolve(level, new TabletRecipe(pattern, Optional.empty(), ItemStack.EMPTY));
        this.write(player, held -> {
            // A tablet holds one form: the crafting pattern takes the place of the machine form
            held.remove(DataComponentRegistry.RECIPE_MACHINE.get());
            if (written == null) {
                held.remove(DataComponentRegistry.RECIPE_TABLET.get());
            } else {
                held.set(DataComponentRegistry.RECIPE_TABLET.get(), written);
            }
        });
    }

    /**
     * Applies an edit of the machine form from the screen. Server side only. The edit is refused without a Stylus, once the tablet is gone from its
     * slot, or if the edit is not valid, see {@link MachineTabletEdits}; a refused edit writes nothing. The machine form takes the place of the crafting
     * form on the tablet.
     */
    public void applyMachine(ServerPlayer player, MachineTabletAction action) {
        if (!this.stillValid(player) || !hasStylus(this.inventory) || !(player.level() instanceof ServerLevel level)) {
            return;
        }

        Optional<MachineRecipe> current = RecipeTabletItem.machineOf(this.tablet());
        Optional<MachineRecipe> next = MachineTabletEdits.apply(level, current, action);
        if (next.equals(current)) {
            return;
        }

        this.write(player, held -> {
            held.remove(DataComponentRegistry.RECIPE_TABLET.get());
            if (next.isPresent()) {
                held.set(DataComponentRegistry.RECIPE_MACHINE.get(), next.get());
            } else {
                held.remove(DataComponentRegistry.RECIPE_MACHINE.get());
            }
        });
    }

    /**
     * Writes the change to one tablet of the slot's stack, see {@link #writeOne}.
     */
    private void write(ServerPlayer player, Consumer<ItemStack> change) {
        writeOne(player, this.inventory.getItem(this.slot), change);
    }

    /**
     * Writes the change to one tablet of a stack. The stack keeps its other tablets: they leave it first, the one tablet is changed in place, and the
     * rest comes back to the player (or is dropped at the player when the inventory is full), so nothing is lost and the rest cannot merge into the
     * changed tablet.
     *
     * @param player the player whose inventory the rest goes to
     * @param held   the stack the tablet is in: the slot's stack, or the stack in hand, which is changed in place
     * @param change the change to the one tablet
     */
    public static void writeOne(ServerPlayer player, ItemStack held, Consumer<ItemStack> change) {
        ItemStack rest = held.getCount() > 1 ? held.split(held.getCount() - 1) : ItemStack.EMPTY;
        change.accept(held);

        if (!rest.isEmpty()) {
            player.getInventory().add(rest);
            if (!rest.isEmpty()) {
                player.drop(rest, false);
            }
        }
        player.getInventory().setChanged();
    }

    /**
     * A click that would move the tablet is ignored: a click on its slot (pick up, throw, drag, shift-click, double-click collect), and a swap
     * with its hotbar slot or the offhand, where the tablet is in the offhand. Every other click works as usual.
     */
    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
        boolean onTablet = slotIndex >= 0 && slotIndex == this.lockedSlotId;
        boolean swapsTablet = containerInput == ContainerInput.SWAP && buttonNum == this.slot;
        if (onTablet || swapsTablet) {
            return;
        }

        super.clicked(slotIndex, buttonNum, containerInput, player);
    }

    /**
     * Shift-click moves a stack between the inventory and the hotbar, like the other menus. The tablet's slot is not a source, and nothing moves
     * into it, so a shift-click never moves the tablet.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size() || index == this.lockedSlotId) {
            return ItemStack.EMPTY;
        }

        Slot source = this.slots.get(index);
        if (!source.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = source.getItem();
        ItemStack copy = stack.copy();
        if (index < HOTBAR_START) {
            if (!this.moveItemStackTo(stack, HOTBAR_START, PLAYER_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, 0, HOTBAR_START, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            source.setByPlayer(ItemStack.EMPTY);
        } else {
            source.setChanged();
        }
        return copy;
    }
}
