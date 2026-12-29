// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSleep;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopMoveResult;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopOutcome;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPreview;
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

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The menu of an order board: the screen is open while the player stands near the board. It has no item slots. The menu owns the reach of the
 * board: it is valid while the board is there and the player is within reach, and ends when either goes.
 * <p>
 * While the menu is open, the workshop the board is connected to is counted for it (see {@link CraftableCounts}). The menu re-checks the board's
 * workshop on every push, so a workshop connected, removed or replaced while the board is open is followed. The server sends the player the
 * snapshot every {@link #SNAPSHOT_INTERVAL} ticks, and at once on the next tick after an action, and only when it differs from the one sent last,
 * see {@link BoardSync}. The snapshot itself is shared by the viewers, see {@link BoardSnapshots}.
 */
public class OrderBoardMenu extends AbstractContainerMenu {

    /**
     * How many ticks pass between two checks of a snapshot. A change is shown within half a second.
     */
    public static final int SNAPSHOT_INTERVAL = 10;

    /**
     * How the player reaches the board, see {@link BoardAccess}: standing at it, or with a bound portable board in the inventory. Every action and
     * the menu's validity are checked against it.
     */
    private final BoardAccess access;
    /**
     * The workshop the menu counts for on the server, or null while nothing is counted: on the client, or with no workshop at the board.
     */
    private @Nullable UUID viewed;
    /**
     * What this player was last sent, server side.
     */
    private final BoardSync sync = new BoardSync();
    /**
     * Set by an action: the snapshot is sent on the next server tick, not during the packet that made the change.
     */
    private boolean dirty;
    /**
     * The player's preview asks of this menu, see {@link PreviewLimiter}.
     */
    private final PreviewLimiter previews = new PreviewLimiter();

    /**
     * @return the board's position, on the client too: the screen names the board its snapshot is for
     */
    public BlockPos boardPos() {
        return this.access.board();
    }

    /**
     * @return the access this menu was opened with, on the client too: world picking sends it back to the server to set the place and reopen the board
     */
    public BoardAccess access() {
        return this.access;
    }

    public OrderBoardMenu(int containerId, BoardAccess access) {
        super(MenuRegistry.ORDER_BOARD.get(), containerId);
        this.access = access;
    }

    /**
     * Reads the menu from the buffer written by {@link #open} or {@link #openCarried}. The server still verifies every action and binding.
     */
    public static OrderBoardMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        return new OrderBoardMenu(containerId, BoardAccess.STREAM_CODEC.decode(buf));
    }

    /**
     * Opens the order board's menu for the player standing at the board, and sends the player the board as it is.
     */
    public static void open(ServerPlayer player, BlockPos board) {
        open(player, BoardAccess.atBoard(board));
    }

    /**
     * Opens the order board's menu for a player who carries a portable board bound to it, and sends the player the board as it is.
     */
    public static void openCarried(ServerPlayer player, BoardBinding binding) {
        open(player, BoardAccess.carried(binding));
    }

    private static void open(ServerPlayer player, BoardAccess access) {
        player.openMenu(new Provider(access), buf -> BoardAccess.STREAM_CODEC.encode(buf, access));
        if (player.containerMenu instanceof OrderBoardMenu menu) {
            menu.sync(player, true);
        }
    }

    /**
     * The menu provider of the board: its menu needs only the access.
     */
    private record Provider(BoardAccess access) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return Component.translatable("block.principiamagica.order_board");
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
            return new OrderBoardMenu(containerId, this.access);
        }
    }

    public BlockPos board() {
        return this.access.board();
    }

    /**
     * The menu is valid while the player may use the board: standing within reach of it, or carrying the bound portable board while the board is
     * there. Closing follows when the item leaves the inventory or the board goes.
     * <p>
     * Only the server can check this: the client has no board state and no binding, so it answers valid, and the server closes the menu on its
     * tick, see {@link #tickMenus}. A client that asked the server's check would close its own screen on the first tick.
     */
    @Override
    public boolean stillValid(Player player) {
        return !(player instanceof ServerPlayer serverPlayer) || this.access.valid(serverPlayer);
    }

    /**
     * Ends the count of the workshop for the player, whichever way the menu ends: closed, replaced, the player logging out or the server stopping.
     * When no board of the workshop is open any more, its kept snapshot and order states are dropped too.
     */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.viewed != null && player instanceof ServerPlayer serverPlayer) {
            CraftableCounts.close(this.viewed, serverPlayer.getUUID());
            if (!CraftableCounts.isOpen(this.viewed)) {
                BoardSnapshots.forget(this.viewed);
            }
        }
        this.viewed = null;
    }

    /**
     * Applies an action from the screen. The action is validated by {@link WorkshopBoardActions}. A changed workshop is sent to the player on the
     * next tick, and a refusal is sent to the player at once, so the screen can say why.
     */
    public void apply(ServerPlayer player, WorkshopAction action) {
        if (!this.stillValid(player)) {
            return;
        }

        WorkshopBoardActions.Outcome outcome;
        if (action.kind() == WorkshopAction.Kind.MOVE_TABLETS_TO_SHELF) {
            WorkshopBoardActions.MoveOutcome moved = WorkshopBoardActions.moveTabletsToShelf(player, this.access);
            outcome = moved.outcome();
            if (outcome == WorkshopBoardActions.Outcome.DONE && moved.result().isPresent()) {
                Networking.sendTo(player, new MessageWorkshopMoveResult(moved.result().get()));
            }
        } else {
            outcome = WorkshopBoardActions.apply(player, this.access, action);
        }
        if (player.level() instanceof ServerLevel level) {
            this.access.workshop(level).ifPresent(workshop -> BoardSnapshots.invalidate(workshop.id()));
        }
        this.dirty = true;
        if (outcome != WorkshopBoardActions.Outcome.DONE && outcome != WorkshopBoardActions.Outcome.NONE) {
            Networking.sendTo(player, new MessageWorkshopOutcome(outcome));
        }
    }

    /**
     * Answers the player's preview request for the item and amount, see {@link WorkshopPreviews}. The answer goes to the player only, and repeats the
     * item and the amount, so the screen can drop it if it asked for something else since.
     */
    public void requestPreview(ServerPlayer player, ItemStack item, int amount) {
        WorkshopPreview answer = WorkshopPreviews.answer(player, this.access, item, amount, this.previews, player.level().getGameTime());
        Networking.sendTo(player, new MessageWorkshopPreview(item.copyWithCount(1), amount, answer));
    }

    /**
     * Server tick: every player with a board menu open gets the board if it changed, every {@link #SNAPSHOT_INTERVAL} ticks, and on the next tick
     * after an action.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        tickMenus(server.getPlayerList().getPlayers(), server.getTickCount() % SNAPSHOT_INTERVAL == 0);
    }

    /**
     * The body of {@link #onServerTick}: every given player's board menu is synced if it is dirty or if the period is due. Public so the gametests
     * run the production tick on demand, for the players they choose.
     *
     * @param players  the players to tick
     * @param periodic whether the period is due
     */
    public static void tickMenus(Collection<ServerPlayer> players, boolean periodic) {
        for (ServerPlayer player : players) {
            if (!(player.containerMenu instanceof OrderBoardMenu menu)) {
                continue;
            }

            // A dead player, or one whose board is not there any more (another dimension, a removed board), ends the menu, and the count with it
            if (player.isDeadOrDying() || !menu.stillValid(player)) {
                player.closeContainer();
            } else {
                menu.recheck(player);
                if (menu.dirty || periodic) {
                    menu.sync(player, false);
                }
            }
        }
    }

    /**
     * Re-checks one order of the board's workshop, see {@link BoardSnapshots#recheckOne}: the kept states follow the storage at one order a tick.
     */
    private void recheck(ServerPlayer player) {
        if (player.level() instanceof ServerLevel level) {
            this.access.workshop(level).ifPresent(workshop -> BoardSnapshots.recheckOne(level, workshop));
        }
    }

    /**
     * Re-checks the board's workshop, moves the count to it if it changed, and sends the player the snapshot if it differs from the one sent last,
     * or always if forced.
     */
    private void sync(ServerPlayer player, boolean forced) {
        this.dirty = false;
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        Optional<Workshop> found = this.access.workshop(level);
        // An asleep workshop is not counted: its storage is not all loaded, so a count would be a false zero. It shows its last known counts instead.
        this.follow(player, found.filter(workshop -> !WorkshopSleep.asleep(level, workshop)).map(Workshop::id).orElse(null));

        Optional<WorkshopSnapshot> snapshot = Optional.empty();
        boolean owner = false;
        byte[] encoded = new byte[0];
        List<WorkshopSnapshot.RecordRow> records = List.of();
        if (found.isPresent()) {
            BoardSnapshots.Built built = BoardSnapshots.current(level, found.get());
            snapshot = Optional.of(built.snapshot());
            encoded = built.encoded();
            owner = WorkshopBoardActions.isOwner(player, found.get());
            records = WorkshopSnapshot.recordsFor(level, found.get(), player.getUUID());
        }

        // the records are part of what the change check compares, so a record that changes is sent too
        byte[] recordBytes = BoardSnapshots.encodeRecords(level, records);
        byte[] key = new byte[encoded.length + recordBytes.length];
        System.arraycopy(encoded, 0, key, 0, encoded.length);
        System.arraycopy(recordBytes, 0, key, encoded.length, recordBytes.length);
        if (this.sync.update(key, owner) || forced) {
            Networking.sendTo(player, new MessageWorkshopSnapshot(snapshot, owner, records));
        }
    }

    /**
     * Counts the workshop for the player, and stops counting the one the menu counted before, if it is another.
     */
    private void follow(ServerPlayer player, @Nullable UUID workshop) {
        if (Objects.equals(this.viewed, workshop)) {
            return;
        }

        if (this.viewed != null) {
            CraftableCounts.close(this.viewed, player.getUUID());
        }
        this.viewed = workshop;
        if (workshop != null) {
            CraftableCounts.open(workshop, player.getUUID());
        }
    }

    /**
     * The board's menu has no slots of its own, so shift-click does nothing.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
