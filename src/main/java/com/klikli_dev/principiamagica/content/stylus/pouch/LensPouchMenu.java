// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.pouch;

import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensItem;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for the 9-slot Lens Pouch. Locks the open pouch's own inventory slot (including the offhand) so it
 * cannot be moved, swapped or dropped.
 */
public class LensPouchMenu extends AbstractContainerMenu {

    public static final int SLOTS = LensPouchItem.SLOTS;
    public static final int SLOT_SIZE = 18;
    public static final int ITEM_OFFSET = 1;
    /**
     * Nine-slice border of the {@code panel} sprite (see {@code panel.png.mcmeta}).
     */
    public static final int PANEL_BORDER = 8;
    /**
     * Free horizontal space inside the pouch panel frame on each side of the slot row: one slot width.
     */
    public static final int POUCH_SIDE_PADDING = SLOT_SIZE;
    /**
     * Vertical spacing above the title (from the inner top border), between the title and the slots, and below the
     * slots (to the inner bottom border).
     */
    public static final int VERTICAL_GAP = 4;
    public static final int TITLE_HEIGHT = 16;
    public static final int TITLE_TEXT_PADDING = 6;
    public static final int AUTO_SLIP_BUTTON_SIZE = 16;
    public static final int BUTTON_PADDING = 4;
    public static final int TITLE_BUTTON_GAP = 4;

    public static final int WIDTH = 2 * (PANEL_BORDER + POUCH_SIDE_PADDING) + SLOTS * SLOT_SIZE;
    public static final int POUCH_FRAME_X = PANEL_BORDER + POUCH_SIDE_PADDING;
    public static final int TITLE_Y = PANEL_BORDER + VERTICAL_GAP;
    public static final int POUCH_FRAME_Y = TITLE_Y + TITLE_HEIGHT + VERTICAL_GAP;
    public static final int POUCH_PANEL_HEIGHT = POUCH_FRAME_Y + SLOT_SIZE + VERTICAL_GAP + PANEL_BORDER;
    public static final int POUCH_SLOTS_X = POUCH_FRAME_X + ITEM_OFFSET;
    public static final int POUCH_SLOTS_Y = POUCH_FRAME_Y + ITEM_OFFSET;

    public static final int AUTO_SLIP_BUTTON_X = WIDTH - PANEL_BORDER - BUTTON_PADDING - AUTO_SLIP_BUTTON_SIZE;
    public static final int AUTO_SLIP_BUTTON_Y = PANEL_BORDER + BUTTON_PADDING;
    public static final int TITLE_MAX_RIGHT = AUTO_SLIP_BUTTON_X - TITLE_BUTTON_GAP;
    public static final int TITLE_WIDTH = 2 * (TITLE_MAX_RIGHT - WIDTH / 2);
    public static final int TITLE_X = (WIDTH - TITLE_WIDTH) / 2;

    public static final int PANEL_GAP = 4;
    public static final int PLAYER_COLUMNS = 9;
    public static final int PLAYER_ROWS = 3;
    public static final int HOTBAR_GAP = 4;
    public static final int PLAYER_PADDING = 7;

    public static final int INVENTORY_PANEL_WIDTH = 2 * PLAYER_PADDING + PLAYER_COLUMNS * SLOT_SIZE;
    public static final int INVENTORY_PANEL_HEIGHT = PLAYER_PADDING + PLAYER_ROWS * SLOT_SIZE + HOTBAR_GAP + SLOT_SIZE + PLAYER_PADDING;
    public static final int INVENTORY_PANEL_X = (WIDTH - INVENTORY_PANEL_WIDTH) / 2;
    public static final int INVENTORY_PANEL_Y = POUCH_PANEL_HEIGHT + PANEL_GAP;
    public static final int HEIGHT = INVENTORY_PANEL_Y + INVENTORY_PANEL_HEIGHT;
    public static final int PLAYER_INV_X = INVENTORY_PANEL_X + PLAYER_PADDING + ITEM_OFFSET;
    public static final int PLAYER_INV_Y = INVENTORY_PANEL_Y + PLAYER_PADDING + ITEM_OFFSET;
    public static final int HOTBAR_Y = PLAYER_INV_Y + PLAYER_ROWS * SLOT_SIZE + HOTBAR_GAP;

    public record Box(int x, int y, int width, int height) {
        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        public boolean contains(double px, double py) {
            return px >= this.x && px < this.right() && py >= this.y && py < this.bottom();
        }

        public boolean contains(Box other) {
            return other.x >= this.x && other.y >= this.y && other.right() <= this.right() && other.bottom() <= this.bottom();
        }

        public boolean overlaps(Box other) {
            return other.x < this.right() && this.x < other.right() && other.y < this.bottom() && this.y < other.bottom();
        }
    }

    public static Box pouchPanel() {
        return new Box(0, 0, WIDTH, POUCH_PANEL_HEIGHT);
    }

    public static Box pouchInner() {
        return new Box(PANEL_BORDER, PANEL_BORDER, WIDTH - 2 * PANEL_BORDER, POUCH_PANEL_HEIGHT - 2 * PANEL_BORDER);
    }

    public static Box titleBand() {
        return new Box(TITLE_X, TITLE_Y, TITLE_WIDTH, TITLE_HEIGHT);
    }

    public static Box autoSlipButton() {
        return new Box(AUTO_SLIP_BUTTON_X, AUTO_SLIP_BUTTON_Y, AUTO_SLIP_BUTTON_SIZE, AUTO_SLIP_BUTTON_SIZE);
    }

    public static Box gapStrip() {
        return new Box(INVENTORY_PANEL_X, POUCH_PANEL_HEIGHT, INVENTORY_PANEL_WIDTH, PANEL_GAP);
    }

    public static Box inventoryPanel() {
        return new Box(INVENTORY_PANEL_X, INVENTORY_PANEL_Y, INVENTORY_PANEL_WIDTH, INVENTORY_PANEL_HEIGHT);
    }

    public static boolean contains(double px, double py) {
        return pouchPanel().contains(px, py) || gapStrip().contains(px, py) || inventoryPanel().contains(px, py);
    }

    private final Inventory playerInventory;
    private final int pouchSlotIndex;
    private final SimpleContainer pouchContainer;

    public LensPouchMenu(int containerId, Inventory playerInventory, int pouchSlotIndex) {
        super(MenuRegistry.LENS_POUCH.get(), containerId);
        this.playerInventory = playerInventory;
        this.pouchSlotIndex = pouchSlotIndex;
        this.pouchContainer = new SimpleContainer(LensPouchItem.SLOTS) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                LensPouchMenu.this.saveToPouch();
            }
        };

        ItemStack pouch = this.pouchStack();
        if (pouch.getItem() instanceof LensPouchItem) {
            NonNullList<ItemStack> contents = LensPouchItem.getContents(pouch);
            for (int i = 0; i < LensPouchItem.SLOTS; i++) {
                this.pouchContainer.setItem(i, contents.get(i));
            }
        }

        // 9 lens slots in one row
        for (int i = 0; i < LensPouchItem.SLOTS; i++) {
            this.addSlot(new Slot(this.pouchContainer, i, POUCH_SLOTS_X + i * 18, POUCH_SLOTS_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof StylusLensItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        // Player inventory (3 rows)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = col + row * 9 + 9;
                this.addSlot(new LockedAwareSlot(playerInventory, slotIndex,
                        PLAYER_INV_X + col * 18, PLAYER_INV_Y + row * 18, slotIndex == pouchSlotIndex));
            }
        }

        // Hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new LockedAwareSlot(playerInventory, col,
                    PLAYER_INV_X + col * 18, HOTBAR_Y, col == pouchSlotIndex));
        }
    }

    public static LensPouchMenu fromNetwork(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        int pouchSlot = buf.readVarInt();
        return new LensPouchMenu(containerId, playerInventory, pouchSlot);
    }

    public int pouchSlotIndex() {
        return this.pouchSlotIndex;
    }

    public ItemStack pouchStack() {
        if (this.pouchSlotIndex >= 0 && this.pouchSlotIndex < this.playerInventory.getContainerSize()) {
            return this.playerInventory.getItem(this.pouchSlotIndex);
        }
        return ItemStack.EMPTY;
    }

    /**
     * Inserts one lens into the first free live pouch slot, saving to the pouch item immediately.
     *
     * @return true if inserted.
     */
    public boolean insertLens(ItemStack lens) {
        if (lens.isEmpty() || !(lens.getItem() instanceof StylusLensItem)) {
            return false;
        }
        for (int i = 0; i < LensPouchItem.SLOTS; i++) {
            if (this.pouchContainer.getItem(i).isEmpty()) {
                this.pouchContainer.setItem(i, lens.copyWithCount(1));
                return true;
            }
        }
        return false;
    }

    /**
     * Validated server action from the pouch screen: changes the Auto-Slip flag on the open pouch.
     */
    public boolean setAutoSlip(ServerPlayer player, boolean autoSlip) {
        if (!this.stillValid(player)) {
            return false;
        }
        ItemStack pouch = this.pouchStack();
        if (!(pouch.getItem() instanceof LensPouchItem)) {
            return false;
        }
        LensPouchItem.setAutoSlip(pouch, autoSlip);
        this.playerInventory.setChanged();
        this.broadcastChanges();
        return true;
    }

    private void saveToPouch() {
        ItemStack pouch = this.pouchStack();
        if (!(pouch.getItem() instanceof LensPouchItem)) {
            return;
        }
        NonNullList<ItemStack> items = NonNullList.withSize(LensPouchItem.SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < LensPouchItem.SLOTS; i++) {
            items.set(i, this.pouchContainer.getItem(i).copy());
        }
        LensPouchItem.setContents(pouch, items);
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput containerInput, Player player) {
        if (slotId >= 0 && slotId < this.slots.size()) {
            Slot slot = this.slots.get(slotId);
            if (slot instanceof LockedAwareSlot locked && locked.isLocked()) {
                return;
            }
        }
        if (containerInput == ContainerInput.SWAP) {
            boolean swapsPouchSlot = button == this.pouchSlotIndex;
            boolean swapsIntoLockedSlot = slotId >= 0 && slotId < this.slots.size()
                    && this.slots.get(slotId) instanceof LockedAwareSlot locked && locked.isLocked();
            if (swapsPouchSlot || swapsIntoLockedSlot) {
                return;
            }
        }
        super.clicked(slotId, button, containerInput, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.pouchStack().getItem() instanceof LensPouchItem;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.saveToPouch();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        moved = stack.copy();
        if (index < LensPouchItem.SLOTS) {
            if (!this.moveItemStackTo(stack, LensPouchItem.SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!(stack.getItem() instanceof StylusLensItem)) {
                return ItemStack.EMPTY;
            }
            if (!this.moveItemStackTo(stack, 0, LensPouchItem.SLOTS, false)) {
                return ItemStack.EMPTY;
            }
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
        return moved;
    }

    private static final class LockedAwareSlot extends Slot {
        private final boolean locked;

        private LockedAwareSlot(Inventory inventory, int slot, int x, int y, boolean locked) {
            super(inventory, slot, x, y);
            this.locked = locked;
        }

        boolean isLocked() {
            return this.locked;
        }

        @Override
        public boolean mayPickup(Player player) {
            return !this.locked && super.mayPickup(player);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return !this.locked && super.mayPlace(stack);
        }
    }
}
