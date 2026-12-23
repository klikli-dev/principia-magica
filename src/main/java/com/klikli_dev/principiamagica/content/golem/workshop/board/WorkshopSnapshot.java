// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.StandingOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopDelivery;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * What the order board shows: a copy of the workshop the server sends to the players who have the board open. It is built on the server and
 * is bounded: every list has a cap, so a large workshop cannot make the snapshot large. The server sends a new one only when the copy it sent
 * last has changed, see {@link OrderBoardMenu}.
 *
 * @param settings   the delivery place, the priority and the favourites
 * @param info       what the workshop is connected to
 * @param active     the open orders, in priority order
 * @param finished   the newest finished orders
 * @param craftables what the workshop makes, with the stock it counts
 * @param unreachable how many containers of the workshop's craftables are not loaded
 * @param standing   the keep-in-stock targets
 */
public record WorkshopSnapshot(Settings settings, Info info, List<OrderRow> active, List<OrderRow> finished, List<CraftRow> craftables,
                               int unreachable, List<StandingRow> standing) {

    public static final int MAX_ACTIVE = 64;
    public static final int MAX_FINISHED = 16;
    public static final int MAX_CRAFTABLES = 128;
    public static final int MAX_STANDING = 64;
    public static final int MAX_LINKED = 64;
    public static final int MAX_MISSING = 9;

    /**
     * @param delivery    the workshop's delivery place, or empty for the automatic one
     * @param ordersFirst whether orders come before the keep-in-stock targets
     * @param favourites  the pinned items, as one-item stacks
     */
    public record Settings(Optional<BlockPos> delivery, boolean ordersFirst, List<ItemStack> favourites) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Settings> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Settings::delivery,
                ByteBufCodecs.BOOL, Settings::ordersFirst,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Settings::favourites,
                Settings::new);
    }

    /**
     * @param linked  the linked containers the golems can deliver to
     * @param shelves the workshop's tablet shelves
     * @param golems  the loaded golems of the workshop
     */
    public record Info(List<BlockPos> linked, int shelves, int golems) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Info> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Info::linked,
                ByteBufCodecs.VAR_INT, Info::shelves,
                ByteBufCodecs.VAR_INT, Info::golems,
                Info::new);
    }

    /**
     * One order: its item, how much is delivered, where it goes, what it is doing, and what is missing.
     *
     * @param id      the order's id
     * @param result  the item, one stack
     * @param amount  the requested amount
     * @param delivered the amount delivered so far
     * @param target  the order's delivery place, if it has one
     * @param state   what the order is doing
     * @param missing the ingredients that are missing, each as a stack of the missing count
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
     * @param amount the stock the workshop counts for it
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
            ByteBufCodecs.VAR_INT, WorkshopSnapshot::unreachable,
            StandingRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::standing,
            WorkshopSnapshot::new);

    /**
     * Builds the snapshot of a workshop, bounded by the caps above. Reads the containers only where they are loaded.
     *
     * @param level    the server level of the board
     * @param workshop the workshop
     * @return the snapshot
     */
    public static WorkshopSnapshot build(ServerLevel level, Workshop workshop) {
        WorkshopSettings settings = workshop.settings();
        Settings settingsRow = new Settings(settings.delivery(), settings.ordersFirst(),
                settings.favourites().stream().map(item -> new ItemStack(item)).toList());

        List<BlockPos> linked = WorkshopDelivery.targets(level, workshop).stream().limit(MAX_LINKED).toList();
        int shelves = (int) workshop.parts().stream().filter(part -> part.kind() == PartKind.SHELF).count();
        Info info = new Info(linked, shelves, OrderAccounting.loadedGolems(level, workshop).size());

        List<OrderRow> active = workshop.orders().stream().limit(MAX_ACTIVE).map(order -> row(level, workshop, order)).toList();
        List<OrderRow> finished = workshop.finished().stream().limit(MAX_FINISHED).map(order -> row(level, workshop, order)).toList();
        List<CraftRow> craftables = CraftableCounts.counts(workshop.id()).stream().limit(MAX_CRAFTABLES)
                .map(count -> new CraftRow(count.result(), count.amount())).toList();
        List<StandingRow> standing = StandingOrders.list(level, workshop).stream().limit(MAX_STANDING)
                .map(entry -> new StandingRow(entry.container(), entry.seal(), entry.index(), entry.kind(), entry.amount(),
                        stock(level, entry.container(), entry.kind()))).toList();

        return new WorkshopSnapshot(settingsRow, info, active, finished, craftables, CraftableCounts.unreachable(workshop.id()), standing);
    }

    private static OrderRow row(ServerLevel level, Workshop workshop, Order order) {
        List<ItemStack> missing = order.finished() ? List.of() : OrderAccounting.missing(level, workshop, order).stream()
                .filter(ingredient -> ingredient.needed() > ingredient.available())
                .limit(MAX_MISSING)
                .map(ingredient -> ingredient.example().copyWithCount(ingredient.needed() - ingredient.available()))
                .toList();
        OrderAccounting.State state = OrderAccounting.stateOf(level, workshop, order);
        return new OrderRow(order.id(), order.result(), order.amount(), order.delivered(), order.target(), state, missing);
    }

    /**
     * @return the stock of the item in the container, or -1 if the container is not loaded
     */
    private static int stock(ServerLevel level, BlockPos pos, ItemStack kind) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof Container container)) {
            return -1;
        }

        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (ItemStack.isSameItem(stack, kind)) {
                total += stack.getCount();
            }
        }
        return total;
    }
}
