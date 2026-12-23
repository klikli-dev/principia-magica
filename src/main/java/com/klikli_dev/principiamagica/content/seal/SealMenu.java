// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSealConfig;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The menu of a clay seal's settings. It has no item slots of its own: the settings are edited by {@link SealAction}s, which the screen sends
 * and the server applies with {@link SealEdits}. The menu only shows the player inventory, in the golem's layout.
 * <p>
 * The seal's block entity is only set on the server, where it is the source of truth. The client's copy of the config is kept up to date by
 * {@link MessageSealConfig}.
 */
public class SealMenu extends AbstractContainerMenu {

    /**
     * How far a player may be from the seal to use its settings, squared.
     */
    private static final double MAX_DISTANCE_SQR = 8.0 * 8.0;

    private final BlockPos pos;
    private final @Nullable SealBlockEntity seal;
    private SealConfig config;

    public SealMenu(int containerId, Inventory playerInventory, BlockPos pos, SealConfig config, @Nullable SealBlockEntity seal) {
        super(MenuRegistry.SEAL.get(), containerId);
        this.pos = pos;
        this.config = config;
        this.seal = seal;

        for (int row = 0; row < GolemMenuLayout.PLAYER_MAIN_ROWS; row++) {
            for (int column = 0; column < GolemMenuLayout.PLAYER_COLUMNS; column++) {
                this.addSlot(new Slot(playerInventory, column + row * GolemMenuLayout.PLAYER_COLUMNS + GolemMenuLayout.PLAYER_COLUMNS,
                        GolemMenuLayout.PLAYER_INVENTORY_X + column * GolemMenuLayout.SLOT_SIZE,
                        GolemMenuLayout.PLAYER_MAIN_Y + row * GolemMenuLayout.SLOT_SIZE));
            }
        }

        for (int column = 0; column < GolemMenuLayout.PLAYER_COLUMNS; column++) {
            this.addSlot(new Slot(playerInventory, column, GolemMenuLayout.PLAYER_INVENTORY_X + column * GolemMenuLayout.SLOT_SIZE, GolemMenuLayout.PLAYER_HOTBAR_Y));
        }
    }

    /**
     * Reads the menu from the buffer written by the seal's {@link SealBlockEntity#createMenu}: the position, then the config.
     */
    public static SealMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        SealConfig config = SealConfig.STREAM_CODEC.decode(buf);
        SealBlockEntity seal = playerInventory.player.level().getBlockEntity(pos) instanceof SealBlockEntity found ? found : null;
        return new SealMenu(containerId, playerInventory, pos, config, seal);
    }

    public BlockPos pos() {
        return this.pos;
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
     * The seal's settings are open while the player is near the seal and the seal is still there.
     */
    @Override
    public boolean stillValid(Player player) {
        if (this.seal == null) {
            return true;
        }

        return player.level().getBlockEntity(this.pos) == this.seal && player.distanceToSqr(Vec3.atCenterOf(this.pos)) <= MAX_DISTANCE_SQR;
    }

    /**
     * Applies an edit from the screen. Server side only: the edit is validated against the seal's current config, and the result is sent back
     * to the player. An invalid edit does nothing.
     */
    public void apply(ServerPlayer player, SealAction action) {
        if (this.seal == null || !this.stillValid(player)) {
            return;
        }

        SealEdits.apply(this.seal.config(), action, this.seal.getLevel()).ifPresent(next -> {
            this.seal.setConfig(next);
            this.config = next;
            Networking.sendTo(player, new MessageSealConfig(this.pos, next));
        });
    }

    /**
     * The menu has no slots of its own to move stacks between, so shift-click does nothing.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
