// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

import com.klikli_dev.codedefinedgui.api.layout.LayoutMenuView;
import com.klikli_dev.codedefinedgui.api.layout.LayoutSpec;
import com.klikli_dev.codedefinedgui.api.layout.MenuBindingRegistry;
import com.klikli_dev.codedefinedgui.api.layout.MenuLayoutController;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScribesDeskView;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Scribe's Desk menu: the note slot, the offering slot, then the player inventory.
 * <p>
 * The note slot is backed by the {@link ScribesDeskBlockEntity}, the offering slot is the menu's own and its item goes back to the player
 * when the menu closes. The one action button sends the selected gap with the action: the server decides between a sacrifice and a pour from the
 * offering slot, see {@link DeskActions#act}. Actions, readings and candidates are sent by the screen as messages. The server pushes a
 * {@link DeskView} whenever it
 * changes, see {@link #broadcastChanges}.
 */
public class ScribesDeskMenu extends AbstractContainerMenu implements LayoutMenuView {

    private static final int NOTE_SLOT = 0;
    private static final int OFFERING_SLOT = 1;
    private static final int PLAYER_SLOT_START = 2;
    private static final int HOTBAR_SLOT_START = PLAYER_SLOT_START + ScribesDeskLayout.PLAYER_MAIN_ROWS * ScribesDeskLayout.PLAYER_COLUMNS;
    private static final int PLAYER_SLOT_END = HOTBAR_SLOT_START + ScribesDeskLayout.PLAYER_COLUMNS;

    private final Player player;
    private final Inventory playerInventory;
    private final Container noteContainer;
    private final Container offeringContainer = new SimpleContainer(1);
    private final MenuLayoutController layoutController = new MenuLayoutController(this);

    /**
     * On the client: the view sent by the server. On the server: the view last sent, to send only changes.
     */
    private DeskView view = DeskView.EMPTY;
    private DeskView lastSent;

    public ScribesDeskMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        super(MenuRegistry.SCRIBES_DESK.get(), containerId);
        this.player = playerInventory.player;
        this.playerInventory = playerInventory;
        this.noteContainer = playerInventory.player.level().getBlockEntity(pos) instanceof ScribesDeskBlockEntity desk ? desk : new SimpleContainer(1);

        this.layoutController.bind();
    }

    /**
     * @return the view of the desk the server last sent, see {@link DeskView}.
     */
    public DeskView view() {
        return this.view;
    }

    /**
     * Called on the client when the server sends a view.
     */
    public void applyView(DeskView view) {
        this.view = view;
    }

    /**
     * @return true if a note is in the note slot. The offering slot and the action only work with one.
     */
    public boolean hasNote() {
        return !this.noteContainer.getItem(0).isEmpty();
    }

    /**
     * @return the item in the offering slot.
     */
    public ItemStack offering() {
        return this.offeringContainer.getItem(0);
    }

    @Override
    public LayoutSpec layoutSpec() {
        return ScribesDeskLayout.LAYOUT;
    }

    @Override
    public void registerBindings(MenuBindingRegistry registry) {
        registry.bind("main.note", ctx -> this.addSlot(new Slot(this.noteContainer, 0, ctx.node().x(), ctx.node().y()) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof DecreeNoteItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        }));
        registry.bind("main.offering", ctx -> this.addSlot(new Slot(this.offeringContainer, 0, ctx.node().x(), ctx.node().y()) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }

            /**
             * The offering slot only exists while a note is in the note slot. Without one it is hidden, takes no items, and receives no clicks.
             */
            @Override
            public boolean isActive() {
                return ScribesDeskMenu.this.hasNote();
            }
        }));

        for (int i = 0; i < ScribesDeskLayout.PLAYER_MAIN_ROWS * ScribesDeskLayout.PLAYER_COLUMNS; i++) {
            int slot = i + ScribesDeskLayout.PLAYER_COLUMNS;
            registry.bind("player.slot_" + slot, ctx -> this.addSlot(new Slot(this.playerInventory, slot, ctx.node().x(), ctx.node().y())));
        }

        for (int column = 0; column < ScribesDeskLayout.PLAYER_COLUMNS; column++) {
            int slot = column;
            registry.bind("player.hotbar_" + column, ctx -> this.addSlot(new Slot(this.playerInventory, slot, ctx.node().x(), ctx.node().y())));
        }
    }

    /**
     * Runs the action of the offering slot on the selected gap, on the server. The client only asks, the server validates everything, see
     * {@link DeskActions}.
     */
    public boolean act(ServerPlayer player, int gap) {
        return this.stillValid(player) && DeskActions.act(player, this.noteContainer, this.offeringContainer, gap);
    }

    /**
     * Fills the gaps a reading fits. Called on the server for the desk action message with the reading.
     */
    public boolean readChain(ServerPlayer player, Chain chain, int gap) {
        return this.stillValid(player) && DeskActions.read(player, this.noteContainer, chain, gap);
    }

    /**
     * Crosses a principle out as a candidate of a gap, or undoes that. Called on the server for the desk action message with the candidate.
     */
    public boolean toggleCandidate(ServerPlayer player, int gap, Identifier principle, boolean crossedOut) {
        return this.stillValid(player) && DeskActions.toggleCandidate(player, this.noteContainer, gap, principle, crossedOut);
    }

    /**
     * Pushes the view to the player when it changed. The view depends on the note and the player's readings, so it is compared each tick.
     */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.player instanceof ServerPlayer serverPlayer) {
            // A note the book handed out binds to the player the first time it is in the desk.
            if (DecreeNoteItem.bind(this.noteContainer.getItem(0), serverPlayer)) {
                this.noteContainer.setChanged();
            }
            // Without a note the offering slot is inactive, so an item left in it goes back to the player rather than being stranded.
            if (!this.hasNote() && !this.offering().isEmpty()) {
                this.clearContainer(serverPlayer, this.offeringContainer);
            }
            DeskView current = DeskActions.view(serverPlayer, this.noteContainer.getItem(0));
            if (!current.equals(this.lastSent)) {
                this.lastSent = current;
                Networking.sendTo(serverPlayer, new MessageScribesDeskView(current));
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return this.noteContainer.stillValid(player);
    }

    /**
     * The offering slot is the menu's own, its item goes back to the player.
     */
    @Override
    public void removed(Player player) {
        super.removed(player);
        this.clearContainer(player, this.offeringContainer);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return result;
        }

        ItemStack stack = slot.getItem();
        result = stack.copy();

        if (index < PLAYER_SLOT_START) {
            if (!this.moveItemStackTo(stack, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof DecreeNoteItem) {
            if (!this.moveItemStackTo(stack, NOTE_SLOT, NOTE_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, OFFERING_SLOT, OFFERING_SLOT + 1, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (stack.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);
        return result;
    }
}
