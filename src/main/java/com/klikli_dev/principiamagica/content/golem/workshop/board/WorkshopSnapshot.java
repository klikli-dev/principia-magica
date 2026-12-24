// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.StandingOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopDelivery;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * What the order board shows: a copy of the workshop the server sends to the players who have the board open. It is built on the server and
 * is bounded: every list has a cap, so a large workshop cannot make the snapshot large. The server builds it at most every few ticks, shares it
 * between the viewers of the workshop and sends a viewer a new one only when it differs from the one sent last, see {@link BoardSnapshots} and
 * {@link BoardSync}.
 *
 * @param settings     the delivery place, the priority and the favourites
 * @param info         what the workshop is connected to, and whether its counts are known
 * @param active       the open orders, in priority order
 * @param finished     the newest finished orders
 * @param craftables   what the workshop makes, with the stock it counts; -1 where the count is not known yet
 * @param craftablesCut how many craftables are not in the list, because of the cap
 * @param unreachable  how many containers of the workshop's craftables are not loaded, so the counts are at least
 * @param standing     the keep-in-stock targets, loaded or not
 */
public record WorkshopSnapshot(Settings settings, Info info, List<OrderRow> active, List<OrderRow> finished, List<CraftRow> craftables,
                               int craftablesCut, int unreachable, List<StandingRow> standing) {

    public static final int MAX_ACTIVE = 64;
    public static final int MAX_FINISHED = 16;
    public static final int MAX_CRAFTABLES = 512;
    public static final int MAX_STANDING = 64;
    public static final int MAX_LINKED = 64;
    public static final int MAX_MISSING = 9;

    /**
     * @param delivery    the workshop's delivery place, or empty for the automatic one
     * @param ordersFirst whether orders come before the keep-in-stock targets
     * @param favourites  the pinned items, one-item stacks with their components
     */
    public record Settings(Optional<BlockPos> delivery, boolean ordersFirst, List<ItemStack> favourites) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Settings> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Settings::delivery,
                ByteBufCodecs.BOOL, Settings::ordersFirst,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Settings::favourites,
                Settings::new);
    }

    /**
     * One linked container of the workshop: its position, its role, whether its chunk is loaded, and its block as an icon if it is loaded.
     *
     * @param pos    the container
     * @param role   what the golems use the container for
     * @param loaded whether the container's chunk is loaded
     * @param icon   the container's block item, or empty if it is not loaded
     */
    public record LinkRow(BlockPos pos, ContainerRole role, boolean loaded, ItemStack icon) {
        public static final StreamCodec<RegistryFriendlyByteBuf, LinkRow> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, LinkRow::pos,
                ContainerRole.STREAM_CODEC, LinkRow::role,
                ByteBufCodecs.BOOL, LinkRow::loaded,
                ItemStack.OPTIONAL_STREAM_CODEC, LinkRow::icon,
                LinkRow::new);
    }

    /**
     * @param linked    the linked containers the golems can deliver to, with their roles, capped at {@link #MAX_LINKED}
     * @param shelves   the workshop's tablet shelves
     * @param golems    the loaded golems of the workshop
     * @param counted   whether the first scan of the workshop's storage has finished; until then the counts are unknown
     */
    public record Info(List<LinkRow> linked, int shelves, int golems, boolean counted) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Info> STREAM_CODEC = StreamCodec.composite(
                LinkRow.STREAM_CODEC.apply(ByteBufCodecs.list()), Info::linked,
                ByteBufCodecs.VAR_INT, Info::shelves,
                ByteBufCodecs.VAR_INT, Info::golems,
                ByteBufCodecs.BOOL, Info::counted,
                Info::new);
    }

    /**
     * One order: its item, how much is delivered, where it goes, what it is doing, and what is missing.
     *
     * @param id        the order's id
     * @param result    the item, one stack
     * @param amount    the requested amount
     * @param delivered the amount delivered so far
     * @param target    the order's delivery place, if it has one
     * @param state     what the order is doing
     * @param missing   the ingredients that are missing, each as a stack of the missing count
     */
    public record OrderRow(UUID id, ItemStack result, int amount, int delivered, Optional<BlockPos> target, OrderAccounting.State state,
                           List<ItemStack> missing) {
        public static final StreamCodec<RegistryFriendlyByteBuf, OrderRow> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, OrderRow::id,
                ItemStack.OPTIONAL_STREAM_CODEC, OrderRow::result,
                ByteBufCodecs.VAR_INT, OrderRow::amount,
                ByteBufCodecs.VAR_INT, OrderRow::delivered,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), OrderRow::target,
                ByteBufCodecs.idMapper(i -> OrderAccounting.State.values()[Math.floorMod(i, OrderAccounting.State.values().length)],
                        OrderAccounting.State::ordinal), OrderRow::state,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), OrderRow::missing,
                OrderRow::new);
    }

    /**
     * @param result the item the workshop makes
     * @param amount the stock the workshop counts for it, or -1 while the first scan has not finished
     */
    public record CraftRow(ItemStack result, int amount) {
        public static final StreamCodec<RegistryFriendlyByteBuf, CraftRow> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, CraftRow::result,
                ByteBufCodecs.VAR_INT, CraftRow::amount,
                CraftRow::new);
    }

    /**
     * One keep-in-stock target, see {@link StandingOrders.Standing}.
     *
     * @param container the container whose stock is kept
     * @param seal      the seal that holds the target
     * @param index     the target's index on the seal
     * @param kind      the item
     * @param amount    the target
     * @param current   the stock in the container, or -1 if the container is not loaded
     */
    public record StandingRow(BlockPos container, BlockPos seal, int index, ItemStack kind, int amount, int current) {
        public static final StreamCodec<RegistryFriendlyByteBuf, StandingRow> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, StandingRow::container,
                BlockPos.STREAM_CODEC, StandingRow::seal,
                ByteBufCodecs.VAR_INT, StandingRow::index,
                ItemStack.OPTIONAL_STREAM_CODEC, StandingRow::kind,
                ByteBufCodecs.VAR_INT, StandingRow::amount,
                ByteBufCodecs.VAR_INT, StandingRow::current,
                StandingRow::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, WorkshopSnapshot> STREAM_CODEC = StreamCodec.composite(
            Settings.STREAM_CODEC, WorkshopSnapshot::settings,
            Info.STREAM_CODEC, WorkshopSnapshot::info,
            OrderRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::active,
            OrderRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::finished,
            CraftRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::craftables,
            ByteBufCodecs.VAR_INT, WorkshopSnapshot::craftablesCut,
            ByteBufCodecs.VAR_INT, WorkshopSnapshot::unreachable,
            StandingRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::standing,
            WorkshopSnapshot::new);

    /**
     * Builds the snapshot of a workshop from its open orders, which the caller has already evaluated. The other lists are bounded by the caps above.
     * Reads the containers only where they are loaded. A standing row of a container that is not loaded now is kept from the previous snapshot,
     * marked with a stock of -1, so it still shows; a row of a loaded container is read again, and a removed target is gone.
     *
     * @param level      the level of the board
     * @param workshop   the workshop
     * @param active     the open orders, in priority order, with their states
     * @param remembered the standing rows of the previous snapshot
     * @return the snapshot
     */
    public static WorkshopSnapshot build(ServerLevel level, Workshop workshop, List<OrderRow> active, List<StandingRow> remembered) {
        WorkshopSettings settings = workshop.settings();
        Settings settingsRow = new Settings(settings.delivery(), settings.ordersFirst(), settings.favourites());

        List<ContainerLink> links = WorkshopDelivery.links(level, workshop);
        List<LinkRow> linked = links.stream().limit(MAX_LINKED)
                .map(link -> new LinkRow(link.pos(), link.role(), level.isLoaded(link.pos()), iconOf(level, link.pos()))).toList();
        int shelves = (int) workshop.parts().stream().filter(part -> part.kind() == PartKind.SHELF).count();
        boolean counted = CraftableCounts.hasCounts(workshop.id());
        Info info = new Info(linked, shelves, OrderAccounting.loadedGolems(level, workshop).size(), counted);

        List<OrderRow> finished = workshop.finished().stream().limit(MAX_FINISHED)
                .map(order -> new OrderRow(order.id(), order.result(), order.amount(), order.delivered(), order.target(),
                        OrderAccounting.State.FINISHED, List.of()))
                .toList();

        List<ItemStack> results = CraftableCounts.results(level, workshop);
        List<CraftRow> craftables = results.stream().limit(MAX_CRAFTABLES)
                .map(result -> new CraftRow(result, counted ? CraftableCounts.countOf(workshop.id(), result) : -1)).toList();
        int craftablesCut = Math.max(0, results.size() - MAX_CRAFTABLES);

        List<StorageItems.StorageContainer> sorted = StandingOrders.sortedContainers(level, workshop);
        Set<BlockPos> loadedContainers = sorted.stream().map(StorageItems.StorageContainer::key).collect(Collectors.toUnmodifiableSet());
        List<StandingRow> standing = new ArrayList<>();
        for (StandingOrders.Standing entry : StandingOrders.list(level, workshop)) {
            standing.add(new StandingRow(entry.container(), entry.seal(), entry.index(), entry.kind(), entry.amount(),
                    StandingOrders.stockIn(sorted, entry.container(), entry.kind())));
        }
        for (StandingRow row : remembered) {
            if (!loadedContainers.contains(row.container())) {
                standing.add(new StandingRow(row.container(), row.seal(), row.index(), row.kind(), row.amount(), -1));
            }
        }
        standing = List.copyOf(standing.stream().limit(MAX_STANDING).toList());

        return new WorkshopSnapshot(settingsRow, info, List.copyOf(active.stream().limit(MAX_ACTIVE).toList()), finished, craftables, craftablesCut,
                CraftableCounts.unreachable(workshop.id()), standing);
    }

    /**
     * @return the block item of the container, as an icon, or empty if its chunk is not loaded or it is no item
     */
    private static ItemStack iconOf(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(level.getBlockState(pos).getBlock().asItem());
    }
}
