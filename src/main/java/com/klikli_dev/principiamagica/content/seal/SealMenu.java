// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.content.seal.client.SealLayout;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSealConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The menu of a clay seal's settings, for a placed seal or for a seal item in the player's inventory, see {@link SealTarget}. It has no item
 * slots of its own: the settings are edited by {@link SealAction}s, which the screen sends and the server applies with {@link SealEdits}. The
 * menu only shows the player inventory, in the golem's layout.
 * <p>
 * The held seal's slot is locked: the item cannot be picked up, swapped, thrown or copied while its settings are open. The menu is closed
 * on the client, and its edits are refused on the server, once the item is no longer in that slot.
 * <p>
 * The config is the server's source of truth. The client's copy is kept up to date by {@link MessageSealConfig}.
 * <p>
 * The server also says whether an item seal can keep items in stock where it is, see {@link SealStockStatus}. It is looked up when the menu opens
 * and once a second while it is open, and sent as a data slot of the menu.
 */
public class SealMenu extends AbstractContainerMenu {

    /**
     * How far a player may be from a placed seal to use its settings, squared.
     */
    private static final double MAX_DISTANCE_SQR = 8.0 * 8.0;
    private static final int STOCK_STATUS_TICKS = 20;

    private final SealTarget target;
    private final @Nullable SealBlockEntity seal;
    private SealConfig config;
    private int lockedSlotId = -1;
    private final DataSlot stockStatus = DataSlot.standalone();
    /** The server level the stock status is looked up in; null on the client. */
    private final @Nullable ServerLevel stockLevel;
    private int stockStatusAge;

    public SealMenu(int containerId, Inventory playerInventory, SealTarget target, SealConfig config, @Nullable SealBlockEntity seal) {
        super(MenuRegistry.SEAL.get(), containerId);
        this.target = target;
        this.config = config;
        this.seal = seal;
        this.stockLevel = playerInventory.player.level() instanceof ServerLevel level ? level : null;
        this.stockStatus.set((target instanceof SealTarget.Held ? SealStockStatus.NOT_PLACED : SealStockStatus.NO_CRAFTER).ordinal());
        this.lookUpStockStatus();
        this.addDataSlot(this.stockStatus);

        for (int row = 0; row < SealLayout.PLAYER_MAIN_ROWS; row++) {
            for (int column = 0; column < SealLayout.PLAYER_COLUMNS; column++) {
                this.addPlayerSlot(playerInventory, column + row * SealLayout.PLAYER_COLUMNS + SealLayout.PLAYER_COLUMNS,
                        SealLayout.PLAYER_INVENTORY_X + column * SealLayout.SLOT, SealLayout.PLAYER_MAIN_Y + row * SealLayout.SLOT);
            }
        }

        for (int column = 0; column < SealLayout.PLAYER_COLUMNS; column++) {
            this.addPlayerSlot(playerInventory, column, SealLayout.PLAYER_INVENTORY_X + column * SealLayout.SLOT, SealLayout.PLAYER_HOTBAR_Y);
        }
    }

    /**
     * @return whether the seal can keep items in stock where it is, as the server last said
     */
    public SealStockStatus stockStatus() {
        return SealStockStatus.values()[this.stockStatus.get()];
    }

    private void lookUpStockStatus() {
        if (this.stockLevel != null && this.seal != null && this.config instanceof SealConfig.ItemsSettings) {
            BlockPos support = SealBlock.supportPos(this.seal.getBlockState(), this.seal.getBlockPos());
            this.stockStatus.set(SealStockStatus.of(this.stockLevel, support).ordinal());
        }
    }

    @Override
    public void broadcastChanges() {
        if (++this.stockStatusAge >= STOCK_STATUS_TICKS) {
            this.stockStatusAge = 0;
            this.lookUpStockStatus();
        }
        super.broadcastChanges();
    }

    /**
     * Adds the player's slot of the inventory index. The held seal's slot is locked.
     */
    private void addPlayerSlot(Inventory playerInventory, int index, int x, int y) {
        if (this.target instanceof SealTarget.Held held && held.slot() == index) {
            this.lockedSlotId = this.slots.size();
            this.addSlot(new LockedSlot(playerInventory, index, x, y));
        } else {
            this.addSlot(new Slot(playerInventory, index, x, y));
        }
    }

    /**
     * A slot whose item cannot be taken out, put in, or changed: the held seal's slot while its settings are open.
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
     * Reads the menu from the buffer written by {@link SealBlockEntity#openSettings} or {@link #openHeld}: the target, then the config.
     */
    public static SealMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        SealTarget target = SealTarget.STREAM_CODEC.decode(buf);
        SealConfig config = SealConfig.STREAM_CODEC.decode(buf);
        SealBlockEntity seal = target instanceof SealTarget.Placed placed
                && playerInventory.player.level().getBlockEntity(placed.pos()) instanceof SealBlockEntity found ? found : null;
        return new SealMenu(containerId, playerInventory, target, config, seal);
    }

    /**
     * Opens the settings of a seal item in the player's inventory. The item's config is what the screen shows, and the edits go to the item.
     */
    public static void openHeld(ServerPlayer player, int slot) {
        ItemStack stack = player.getInventory().getItem(slot);
        if (!(stack.getItem() instanceof SealItem item)) {
            return;
        }

        SealTarget target = new SealTarget.Held(slot);
        SealConfig config = item.configOf(stack);
        player.openMenu(new HeldProvider(target, config), buf -> {
            SealTarget.STREAM_CODEC.encode(buf, target);
            SealConfig.STREAM_CODEC.encode(buf, config);
        });
    }

    /**
     * The menu provider of a held seal: its menu has no block entity, only the slot.
     */
    private record HeldProvider(SealTarget target, SealConfig config) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return this.config.kind().displayName();
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
            return new SealMenu(containerId, playerInventory, this.target, this.config, null);
        }
    }

    public SealTarget target() {
        return this.target;
    }

    /**
     * @return the config as the menu's side knows it: the server's current one, or the client's last synced one
     */
    public SealConfig config() {
        return this.config;
    }

    /**
     * Client side: takes over a config the server has just set.
     */
    public void setConfig(SealConfig newConfig) {
        this.config = newConfig;
    }

    /**
     * The settings are open while the seal is still there: a placed seal while the player is near it, a held seal while the item is in its slot.
     */
    @Override
    public boolean stillValid(Player player) {
        if (this.target instanceof SealTarget.Held held) {
            return player.getInventory().getItem(held.slot()).getItem() instanceof SealItem item && item.kind() == this.config.kind();
        }

        if (this.seal == null) {
            return true;
        }

        SealTarget.Placed placed = (SealTarget.Placed) this.target;
        return player.level().getBlockEntity(placed.pos()) == this.seal && player.distanceToSqr(Vec3.atCenterOf(placed.pos())) <= MAX_DISTANCE_SQR;
    }

    /**
     * Applies an edit from the screen. Server side only: the edit is validated against the current config, stored on the seal or on the item,
     * and the result is sent back to the player. An invalid edit, or an edit once the seal is gone, does nothing.
     */
    public void apply(ServerPlayer player, SealAction action) {
        if (!this.stillValid(player)) {
            return;
        }

        SealConfig current = this.serverConfig(player);
        if (current == null) {
            return;
        }

        SealEdits.apply(current, action, player.level()).ifPresent(next -> {
            this.store(player, next);
            this.config = next;
            Networking.sendTo(player, new MessageSealConfig(this.target, next));
        });
    }

    /**
     * @return the config the server holds for the target, or null if the target is not there
     */
    private @Nullable SealConfig serverConfig(ServerPlayer player) {
        if (this.target instanceof SealTarget.Held held) {
            ItemStack stack = player.getInventory().getItem(held.slot());
            return stack.getItem() instanceof SealItem item && item.kind() == this.config.kind() ? item.configOf(stack) : null;
        }

        return this.seal == null ? null : this.seal.config();
    }

    /**
     * Stores the config on the target. A held seal's default config is removed from the item, so the item stacks with fresh seals again.
     */
    private void store(ServerPlayer player, SealConfig next) {
        if (this.target instanceof SealTarget.Held held) {
            ItemStack stack = player.getInventory().getItem(held.slot());
            DataComponentType<SealConfig> component = SealItem.componentOf(next.kind());
            if (next.equals(SealConfig.defaultOf(next.kind()))) {
                stack.remove(component);
            } else {
                stack.set(component, next);
            }
            player.getInventory().setChanged();
        } else if (this.seal != null) {
            this.seal.setConfig(next);
        }
    }

    /**
     * A click that would move, copy, or throw the held seal is ignored: clicks on its slot, and swaps with its hotbar slot, which include the
     * offhand the menu does not show. The locked slot already refuses pickups and placements; this also refuses the copy of a creative player.
     */
    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
        if (this.target instanceof SealTarget.Held held) {
            boolean onHeld = slotIndex >= 0 && slotIndex == this.lockedSlotId;
            boolean swapsHeld = containerInput == ContainerInput.SWAP && buttonNum == held.slot();
            if (onHeld || swapsHeld) {
                return;
            }
        }

        super.clicked(slotIndex, buttonNum, containerInput, player);
    }

    /**
     * The menu has no slots of its own to move stacks between, so shift-click does nothing.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
