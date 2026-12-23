// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopSnapshot;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The menu of an order board: the screen is open while the player stands near the board. It has no item slots. The menu owns the reach of the
 * board: it is valid while the board is there and the player is within reach, and ends when either goes.
 * <p>
 * While the menu is open, the workshop is counted for it (see {@link CraftableCounts}), and the server sends the player a {@link WorkshopSnapshot}
 * when it changes: at most every {@link #SNAPSHOT_INTERVAL} ticks, and only if it differs from the one sent last.
 */
public class OrderBoardMenu extends AbstractContainerMenu {

    /**
     * How many ticks pass between two checks of a snapshot. A change is shown within half a second.
     */
    public static final int SNAPSHOT_INTERVAL = 10;

    private final BlockPos board;
    /**
     * The workshop the menu counts for on the server, or null while nothing is counted: on the client, or with no workshop at the board.
     */
    private @Nullable UUID viewed;
    /**
     * The last snapshot sent to the player, server side. Empty means the board had no workshop then.
     */
    private boolean sentOnce;
    private Optional<WorkshopSnapshot> sent = Optional.empty();

    public OrderBoardMenu(int containerId, BlockPos board) {
        super(MenuRegistry.ORDER_BOARD.get(), containerId);
        this.board = board;
    }

    /**
     * Reads the menu from the buffer written by {@link #open}: the board's position.
     */
    public static OrderBoardMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        return new OrderBoardMenu(containerId, buf.readBlockPos());
    }

    /**
     * Opens the order board's menu for the player, and starts counting its workshop for the player.
     */
    public static void open(ServerPlayer player, BlockPos board) {
        player.openMenu(new Provider(board), buf -> buf.writeBlockPos(board));
        if (player.containerMenu instanceof OrderBoardMenu menu) {
            menu.startViewing(player);
        }
    }

    /**
     * The menu provider of the board: its menu needs only the position.
     */
    private record Provider(BlockPos board) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return Component.translatable("block.principiamagica.order_board");
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
            return new OrderBoardMenu(containerId, this.board);
        }
    }

    public BlockPos board() {
        return this.board;
    }

    /**
     * Server side: counts the board's workshop for the player, and sends the first snapshot.
     */
    private void startViewing(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        Optional<Workshop> workshop = WorkshopBoards.at(level, this.board);
        workshop.ifPresent(found -> {
            this.viewed = found.id();
            CraftableCounts.open(found.id(), player.getUUID());
        });
        this.pushIfChanged(player);
    }

    /**
     * The menu is valid while the board is there and the player stands within reach of it.
     */
    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(this.board) instanceof OrderBoardBlockEntity
                && player.distanceToSqr(Vec3.atCenterOf(this.board)) <= WorkshopBoardActions.MAX_DISTANCE_SQR;
    }

    /**
     * Ends the count of the workshop for the player, whichever way the menu ends: closed, replaced, the player logging out or the server stopping.
     */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.viewed != null && player instanceof ServerPlayer serverPlayer) {
            CraftableCounts.close(this.viewed, serverPlayer.getUUID());
        }
        this.viewed = null;
    }

    /**
     * Applies an action from the screen, then sends the player the board as it is now. The action is validated by {@link WorkshopBoardActions}.
     */
    public void apply(ServerPlayer player, WorkshopAction action) {
        if (!this.stillValid(player)) {
            return;
        }

        WorkshopBoardActions.apply(player, this.board, action);
        this.pushIfChanged(player, true);
    }

    /**
     * Server tick: every {@link #SNAPSHOT_INTERVAL} ticks, each player with a board menu open gets its snapshot if it changed.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % SNAPSHOT_INTERVAL != 0) {
            return;
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof OrderBoardMenu menu) {
                menu.pushIfChanged(player);
            }
        }
    }

    private void pushIfChanged(ServerPlayer player) {
        this.pushIfChanged(player, false);
    }

    /**
     * Sends the board's snapshot to the player if it differs from the one sent last, or always if forced.
     */
    private void pushIfChanged(ServerPlayer player, boolean force) {
        Optional<WorkshopSnapshot> now = this.snapshot(player);
        if (!force && this.sentOnce && now.equals(this.sent)) {
            return;
        }

        this.sentOnce = true;
        this.sent = now;
        Networking.sendTo(player, new MessageWorkshopSnapshot(now));
    }

    /**
     * @return the snapshot of the board's workshop, or empty if the board has none or it is not loaded
     */
    private Optional<WorkshopSnapshot> snapshot(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }

        return WorkshopBoards.at(level, this.board).map(workshop -> WorkshopSnapshot.build(level, workshop));
    }

    /**
     * The board's menu has no slots of its own, so shift-click does nothing.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
