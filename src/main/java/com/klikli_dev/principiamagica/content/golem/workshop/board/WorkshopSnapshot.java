// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCache;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableKeeper;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.StockConflicts;
import com.klikli_dev.principiamagica.content.golem.workshop.StockTarget;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopDelivery;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSleep;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopStock;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopTablets;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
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
 * @param craftables   what the workshop makes, with the stock it counts; -1 where the count is not known yet
 * @param craftablesCut how many craftables are not in the list, because of the cap
 * @param unreachable  how many containers of the workshop's craftables are not loaded, so the counts are at least
 * @param standing       the workshop-wide keep-in-stock targets
 * @param stockConflicts groups of stock targets that depend on each other in a recipe cycle
 */
public record WorkshopSnapshot(Settings settings, Info info, List<OrderRow> active, List<CraftRow> craftables,
                               int craftablesCut, int unreachable, List<StandingRow> standing, List<List<ItemStack>> stockConflicts) {

    public static final int MAX_ACTIVE = 64;
    public static final int MAX_CRAFTABLES = 512;
    public static final int MAX_STANDING = 64;
    public static final int MAX_LINKED = 64;
    public static final int MAX_MISSING = 9;
    public static final int MAX_MACHINES = 64;
    /**
     * A machine has at most one side per direction.
     */
    public static final int MAX_SIDES = 6;

    /**
     * @param delivery    the workshop's delivery place, or empty for the automatic one
     * @param ordersFirst whether orders come before the keep-in-stock targets
     * @param favourites  the pinned items, one-item stacks with their components
     * @param pickup      the pickup chest the waiting items are emptied into, or empty for the delivery place
     */
    public record Settings(Optional<BlockPos> delivery, boolean ordersFirst, List<ItemStack> favourites, Optional<BlockPos> pickup) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Settings> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Settings::delivery,
                ByteBufCodecs.BOOL, Settings::ordersFirst,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Settings::favourites,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Settings::pickup,
                Settings::new);

        /**
         * @return the settings without a pickup chest
         */
        public Settings(Optional<BlockPos> delivery, boolean ordersFirst, List<ItemStack> favourites) {
            this(delivery, ordersFirst, favourites, Optional.empty());
        }
    }

    /**
     * A waiting delivery record as the player it is for, or the workshop's owner, sees it in the queue on the Craft tab: what it holds, to take.
     *
     * @param id     the record, which the take action names
     * @param stacks the items it holds, at most {@link DeliveryRecord#MAX_STACKS}
     */
    public record RecordRow(UUID id, List<ItemStack> stacks) {
        public static final StreamCodec<RegistryFriendlyByteBuf, RecordRow> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, RecordRow::id,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(DeliveryRecord.MAX_STACKS)), RecordRow::stacks,
                RecordRow::new);
    }

    /**
     * The most waiting records one viewer is sent, see {@link RecordRow}.
     */
    public static final int MAX_RECORDS = 16;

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
     * One side of a machine: the side and what the machine does with it.
     *
     * @param side the side of the machine
     * @param mode the side's setting
     */
    public record SideRow(Direction side, MachineSide mode) {
        public static final StreamCodec<RegistryFriendlyByteBuf, SideRow> STREAM_CODEC = StreamCodec.composite(
                Direction.STREAM_CODEC, SideRow::side,
                MachineSide.STREAM_CODEC, SideRow::mode,
                SideRow::new);
    }

    /**
     * The batch running in a machine, as the board shows it. The loaded ticks and the progress are not in it: they move every look, and sending them
     * would send a changed snapshot every look.
     *
     * @param result    the item the batch makes, a stack of one
     * @param crafts    how many crafts the golems put into the machine
     * @param collected how many results the golems have taken out so far
     */
    public record BatchRow(ItemStack result, int crafts, int collected) {
        public static final StreamCodec<RegistryFriendlyByteBuf, BatchRow> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, BatchRow::result,
                ByteBufCodecs.VAR_INT, BatchRow::crafts,
                ByteBufCodecs.VAR_INT, BatchRow::collected,
                BatchRow::new);
    }

    /**
     * One machine of the workshop: where it is, what block it is, its sides, and the batch in it.
     *
     * @param pos    the machine's position
     * @param block  the machine's block, as an item
     * @param loaded whether the machine's chunk is loaded; the batch is read only when it is
     * @param sides  the sides of the machine, in the order of the directions
     * @param batch  the batch running in the machine, if one runs
     */
    public record MachineRow(BlockPos pos, ItemStack block, boolean loaded, List<SideRow> sides, Optional<BatchRow> batch) {
        public static final StreamCodec<RegistryFriendlyByteBuf, MachineRow> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, MachineRow::pos,
                ItemStack.OPTIONAL_STREAM_CODEC, MachineRow::block,
                ByteBufCodecs.BOOL, MachineRow::loaded,
                SideRow.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SIDES)), MachineRow::sides,
                ByteBufCodecs.optional(BatchRow.STREAM_CODEC), MachineRow::batch,
                MachineRow::new);
    }

    /**
     * The built parts of a workshop that the board counts: its tablet shelves, archive walls, work mats and scribal orreries. They are counted as
     * the parts are linked, whether their blocks are loaded or not.
     *
     * @param shelves   the tablet shelves
     * @param archives  the archive walls
     * @param mats      the work mats
     * @param orreries  the scribal orreries
     */
    public record PartCounts(int shelves, int archives, int mats, int orreries) {
        public static final StreamCodec<RegistryFriendlyByteBuf, PartCounts> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PartCounts::shelves,
                ByteBufCodecs.VAR_INT, PartCounts::archives,
                ByteBufCodecs.VAR_INT, PartCounts::mats,
                ByteBufCodecs.VAR_INT, PartCounts::orreries,
                PartCounts::new);
    }

    /**
     * @param linked       the linked containers the golems can deliver to, with their roles, capped at {@link #MAX_LINKED}
     * @param counts       the workshop's built parts, see {@link PartCounts}
     * @param golems       the loaded crafting golems of the workshop
     * @param counted      whether the first scan of the workshop's storage has finished; until then the counts are unknown
     * @param machines     the workshop's machines, in the order of the parts, capped at {@link #MAX_MACHINES}
     * @param machinesCut  how many machines are not in the list, because of the cap
     * @param asleep         whether part of the workshop is not loaded: its counts and states are then the last known ones, see {@link WorkshopSleep}
     * @param countedAt      the game time the counts were last known at, while asleep; -1 when they are live
     * @param golemHasTablet whether any loaded crafting golem holds a written recipe tablet that a shelf accepts
     */
    public record Info(List<LinkRow> linked, PartCounts counts, int golems, boolean counted, List<MachineRow> machines, int machinesCut, boolean asleep,
                       long countedAt, boolean golemHasTablet) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Info> STREAM_CODEC = StreamCodec.of(Info::write, Info::read);

        /**
         * @return the info without the golem tablet flag (defaults to false)
         */
        public Info(List<LinkRow> linked, PartCounts counts, int golems, boolean counted, List<MachineRow> machines, int machinesCut, boolean asleep,
                    long countedAt) {
            this(linked, counts, golems, counted, machines, machinesCut, asleep, countedAt, false);
        }

        private static void write(RegistryFriendlyByteBuf buf, Info info) {
            LinkRow.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, info.linked());
            PartCounts.STREAM_CODEC.encode(buf, info.counts());
            ByteBufCodecs.VAR_INT.encode(buf, info.golems());
            ByteBufCodecs.BOOL.encode(buf, info.counted());
            MachineRow.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_MACHINES)).encode(buf, info.machines());
            ByteBufCodecs.VAR_INT.encode(buf, info.machinesCut());
            ByteBufCodecs.BOOL.encode(buf, info.asleep());
            ByteBufCodecs.VAR_LONG.encode(buf, info.countedAt());
            ByteBufCodecs.BOOL.encode(buf, info.golemHasTablet());
        }

        private static Info read(RegistryFriendlyByteBuf buf) {
            List<LinkRow> linked = LinkRow.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf);
            PartCounts counts = PartCounts.STREAM_CODEC.decode(buf);
            int golems = ByteBufCodecs.VAR_INT.decode(buf);
            boolean counted = ByteBufCodecs.BOOL.decode(buf);
            List<MachineRow> machines = MachineRow.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_MACHINES)).decode(buf);
            int machinesCut = ByteBufCodecs.VAR_INT.decode(buf);
            boolean asleep = ByteBufCodecs.BOOL.decode(buf);
            long countedAt = ByteBufCodecs.VAR_LONG.decode(buf);
            boolean golemHasTablet = ByteBufCodecs.BOOL.decode(buf);
            return new Info(linked, counts, golems, counted, machines, machinesCut, asleep, countedAt, golemHasTablet);
        }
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
     * @param cancelled whether the order is cancelled and the row only shows its items on their way back: there is no order to act on
     */
    public record OrderRow(UUID id, ItemStack result, int amount, int delivered, Optional<BlockPos> target, OrderAccounting.State state,
                           List<ItemStack> missing, boolean toPlayer, Optional<Progress> progress, boolean cancelled) {
        private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> MISSING = ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list());

        /**
         * The row is written field by field: the composite codec takes at most eight fields. The fields are written in the order of the record.
         */
        public static final StreamCodec<RegistryFriendlyByteBuf, OrderRow> STREAM_CODEC = StreamCodec.of(OrderRow::write, OrderRow::read);

        private static void write(RegistryFriendlyByteBuf buf, OrderRow row) {
            UUIDUtil.STREAM_CODEC.encode(buf, row.id());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, row.result());
            ByteBufCodecs.VAR_INT.encode(buf, row.amount());
            ByteBufCodecs.VAR_INT.encode(buf, row.delivered());
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC).encode(buf, row.target());
            OrderAccounting.State.STREAM_CODEC.encode(buf, row.state());
            MISSING.encode(buf, row.missing());
            ByteBufCodecs.BOOL.encode(buf, row.toPlayer());
            ByteBufCodecs.optional(Progress.STREAM_CODEC).encode(buf, row.progress());
            ByteBufCodecs.BOOL.encode(buf, row.cancelled());
        }

        private static OrderRow read(RegistryFriendlyByteBuf buf) {
            UUID id = UUIDUtil.STREAM_CODEC.decode(buf);
            ItemStack result = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            int amount = ByteBufCodecs.VAR_INT.decode(buf);
            int delivered = ByteBufCodecs.VAR_INT.decode(buf);
            Optional<BlockPos> target = ByteBufCodecs.optional(BlockPos.STREAM_CODEC).decode(buf);
            OrderAccounting.State state = OrderAccounting.State.STREAM_CODEC.decode(buf);
            List<ItemStack> missing = MISSING.decode(buf);
            boolean toPlayer = ByteBufCodecs.BOOL.decode(buf);
            Optional<Progress> progress = ByteBufCodecs.optional(Progress.STREAM_CODEC).decode(buf);
            boolean cancelled = ByteBufCodecs.BOOL.decode(buf);
            return new OrderRow(id, result, amount, delivered, target, state, missing, toPlayer, progress, cancelled);
        }

        /**
         * The progress of a production's order.
         *
         * @param collected for crafting, how many crafts are finished of all crafts; for returning, how many items the archives still hold
         * @param needed    for crafting, how many crafts there are in all; for returning, how many archive items the storage has no room for
         */
        public record Progress(int collected, int needed) {
            public static final StreamCodec<RegistryFriendlyByteBuf, Progress> STREAM_CODEC = StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, Progress::collected,
                    ByteBufCodecs.VAR_INT, Progress::needed,
                    Progress::new);
        }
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
     * One workshop-wide keep-in-stock target, see {@link StockTarget}.
     *
     * @param kind     the exact item
     * @param amount   the target amount across the whole workshop
     * @param current  the total count across all linked containers, or -1 if paused because part of storage is unloaded
     * @param onWay    how many are currently being crafted, carried, or produced in archives for this target
     * @param status   the target's current status
     * @param conflict whether this item is part of a mutual recipe dependency conflict
     * @param making   what the multi-step production of this target does, if active
     */
    public record StandingRow(ItemStack kind, int amount, int current, int onWay, Status status, boolean conflict, Optional<Making> making) {

        public enum Status {
            ENOUGH,
            CRAFTING,
            MISSING,
            PAUSED,
            NO_RECIPE,
            NO_DESTINATION,
            FULL;

            public static final StreamCodec<RegistryFriendlyByteBuf, Status> STREAM_CODEC =
                    ByteBufCodecs.idMapper(id -> id >= 0 && id < values().length ? values()[id] : ENOUGH, Status::ordinal).cast();
        }

        public static final StreamCodec<RegistryFriendlyByteBuf, StandingRow> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, StandingRow::kind,
                ByteBufCodecs.VAR_INT, StandingRow::amount,
                ByteBufCodecs.VAR_INT, StandingRow::current,
                ByteBufCodecs.VAR_INT, StandingRow::onWay,
                Status.STREAM_CODEC, StandingRow::status,
                ByteBufCodecs.BOOL, StandingRow::conflict,
                ByteBufCodecs.optional(Making.STREAM_CODEC), StandingRow::making,
                StandingRow::new);

        /**
         * The production or machine state of a target.
         *
         * @param state       crafting (delivering shows as crafting, as on the orders' rows) or returning
         * @param progress    the numbers of the state, as on an order's row, see {@link OrderRow#progress()}
         */
        public record Making(OrderAccounting.State state, OrderRow.Progress progress) {
            public static final StreamCodec<RegistryFriendlyByteBuf, Making> STREAM_CODEC = StreamCodec.composite(
                    OrderAccounting.State.STREAM_CODEC, Making::state,
                    OrderRow.Progress.STREAM_CODEC, Making::progress,
                    Making::new);
        }
    }

    public WorkshopSnapshot(Settings settings, Info info, List<OrderRow> active, List<CraftRow> craftables,
                            int craftablesCut, int unreachable, List<StandingRow> standing) {
        this(settings, info, active, craftables, craftablesCut, unreachable, standing, List.of());
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, WorkshopSnapshot> STREAM_CODEC = StreamCodec.composite(
            Settings.STREAM_CODEC, WorkshopSnapshot::settings,
            Info.STREAM_CODEC, WorkshopSnapshot::info,
            OrderRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::active,
            CraftRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::craftables,
            ByteBufCodecs.VAR_INT, WorkshopSnapshot::craftablesCut,
            ByteBufCodecs.VAR_INT, WorkshopSnapshot::unreachable,
            StandingRow.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopSnapshot::standing,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()), WorkshopSnapshot::stockConflicts,
            WorkshopSnapshot::new);

    /**
     * @return how many built parts of each kind the workshop links
     */
    static PartCounts partCounts(Workshop workshop) {
        int shelves = 0;
        int archives = 0;
        int mats = 0;
        int orreries = 0;
        for (WorkshopPart part : workshop.parts()) {
            switch (part.kind()) {
                case SHELF -> shelves++;
                case ARCHIVE -> archives++;
                case MAT -> mats++;
                case ORRERY -> orreries++;
                case MACHINE -> {
                }
            }
        }
        return new PartCounts(shelves, archives, mats, orreries);
    }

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
        Settings settingsRow = new Settings(settings.delivery(), settings.ordersFirst(), settings.favourites(), settings.pickup());

        List<ContainerLink> links = WorkshopDelivery.links(level, workshop);
        List<LinkRow> linked = links.stream().limit(MAX_LINKED)
                .map(link -> new LinkRow(link.pos(), link.role(), level.isLoaded(link.pos()), iconOf(level, link.pos()))).toList();
        PartCounts counts = partCounts(workshop);
        boolean asleep = WorkshopSleep.asleep(level, workshop);
        Optional<CraftableCache.Cached> cached = Workshops.of(level).cached(workshop.id());
        boolean counted = asleep ? cached.isPresent() : CraftableCounts.hasCounts(workshop.id());
        List<MachineRow> machines = machineRows(level, workshop);
        int machineCount = (int) workshop.parts().stream().filter(part -> part.kind() == PartKind.MACHINE && part.machine().isPresent()).count();
        long countedAt = asleep && cached.isPresent() ? cached.get().asOf() : -1L;
        boolean golemHasTablet = WorkshopTablets.anyGolemHasTablet(level, workshop);
        Info info = new Info(linked, counts, OrderAccounting.craftingGolems(level, workshop).size(), counted, machines,
                machineCount - machines.size(), asleep, countedAt, golemHasTablet);

        List<ItemStack> allResults;
        List<CraftRow> craftables;
        int craftablesCut;
        if (asleep) {
            // The last known counts, see Info.countedAt: nothing is read from the golems or the shelves, which are not loaded
            List<CraftableCache.Entry> entries = cached.map(CraftableCache.Cached::entries).orElse(List.of());
            allResults = entries.stream().map(CraftableCache.Entry::result).toList();
            craftables = entries.stream().limit(MAX_CRAFTABLES).map(entry -> new CraftRow(entry.result(), entry.amount())).toList();
            craftablesCut = Math.max(0, entries.size() - MAX_CRAFTABLES);
        } else {
            allResults = CraftableCounts.results(level, workshop);
            craftables = allResults.stream().limit(MAX_CRAFTABLES)
                    .map(result -> new CraftRow(result, counted ? CraftableCounts.countOf(workshop.id(), result) : -1)).toList();
            craftablesCut = Math.max(0, allResults.size() - MAX_CRAFTABLES);
            if (counted) {
                keepCraftables(level, workshop, craftables);
            }
        }

        boolean allLoaded = WorkshopStock.allLinksLoaded(level, workshop);
        List<CraftContainer> containers = allLoaded && !workshop.stockTargets().isEmpty()
                ? WorkshopStock.loadedContainers(level, workshop)
                : List.of();
        Optional<StorageIndex> stockIndex = allLoaded && !workshop.stockTargets().isEmpty()
                ? Optional.of(new StorageIndex(level, Workplace.EMPTY.withLinks(workshop.links())))
                : Optional.empty();
        boolean badDelivery = allLoaded && workshop.settings().delivery().isPresent() && stockIndex.isPresent()
                && stockIndex.get().linkedAt(WorkshopDelivery.keyOf(level, workshop.settings().delivery().get())).isEmpty();
        List<List<ItemStack>> conflicts = StockConflicts.of(level, workshop);
        List<StandingRow> standing = new ArrayList<>();
        Optional<StandingRow.Making> making = workshop.stock()
                .flatMap(stock -> Productions.of(level, stock.order().id()))
                .map(production -> BoardSnapshots.making(level, production));
        for (StockTarget entry : workshop.stockTargets()) {
            boolean hasRecipe = allResults.stream().anyMatch(result -> ItemStack.isSameItemSameComponents(result, entry.item()));
            boolean inConflict = StockConflicts.contains(conflicts, entry.item());
            boolean made = workshop.stock()
                    .filter(stock -> StorageItems.sameKind(entry.item(), stock.item()))
                    .isPresent();
            int current = allLoaded ? WorkshopStock.countIn(containers, entry.item()) : -1;
            int onWay = allLoaded ? WorkshopStock.claimedByOthers(level, workshop, entry.item(), Optional.empty()) : 0;
            StandingRow.Status status;
            if (!allLoaded && asleep && cached.isEmpty()) {
                status = StandingRow.Status.PAUSED;
            } else if (!hasRecipe) {
                status = StandingRow.Status.NO_RECIPE;
            } else if (!allLoaded) {
                status = StandingRow.Status.PAUSED;
            } else if (badDelivery) {
                status = StandingRow.Status.NO_DESTINATION;
            } else if (made && making.isPresent() || onWay > 0) {
                status = StandingRow.Status.CRAFTING;
            } else if (current >= entry.amount()) {
                status = StandingRow.Status.ENOUGH;
            } else if (stockIndex.isPresent()) {
                Optional<CraftContainer> dest = WorkshopStock.destinationFor(stockIndex.get(), workshop, BlockPos.ZERO, entry.item());
                if (dest.isEmpty()) {
                    status = StandingRow.Status.NO_DESTINATION;
                } else if (!CraftPlanning.hasRoom(dest.get(), entry.item())) {
                    status = StandingRow.Status.FULL;
                } else {
                    status = StandingRow.Status.MISSING;
                }
            } else {
                status = StandingRow.Status.MISSING;
            }
            Optional<StandingRow.Making> rowMaking = made ? making : Optional.empty();
            standing.add(new StandingRow(entry.item(), entry.amount(), current, onWay, status, inConflict, rowMaking));
        }
        standing = List.copyOf(standing.stream().limit(MAX_STANDING).toList());

        int unreachable = asleep
                ? (int) links.stream().filter(link -> !level.hasChunkAt(link.pos())).count()
                : CraftableCounts.unreachable(workshop.id());
        return new WorkshopSnapshot(settingsRow, info, List.copyOf(active.stream().limit(MAX_ACTIVE).toList()), craftables, craftablesCut,
                unreachable, standing, conflicts);
    }

    /**
     * The waiting records a viewer may take: the records of the workshop that wait for pickup, for the viewer's own player, or all of them when the
     * viewer owns the workshop. The same rule as {@link DeliveryRecords#handOver}, so a row never offers a take that is refused. Capped at
     * {@link #MAX_RECORDS}.
     *
     * @param level    the level of the board
     * @param workshop the workshop
     * @param viewer   the player who has the board open
     * @return the rows, in the order the records were made
     */
    public static List<RecordRow> recordsFor(ServerLevel level, Workshop workshop, UUID viewer) {
        boolean owner = workshop.owner().filter(viewer::equals).isPresent();
        Workshops data = Workshops.of(level);
        return data.records().stream()
                .filter(record -> record.stage() == DeliveryRecord.Stage.WAITING_PICKUP)
                // A record of this workshop, or a record whose workshop is gone, which any order board of its player shows
                .filter(record -> record.workshop().equals(workshop.id())
                        ? owner || record.player().equals(viewer)
                        : data.get(record.workshop()).isEmpty() && record.player().equals(viewer))
                .limit(MAX_RECORDS)
                .map(record -> new RecordRow(record.id(), List.copyOf(record.stacks())))
                .toList();
    }

    /**
     * What a stack dragged in from JEI selects on the order board: the craftable the workshop makes of the same item and components, as one stack, so
     * the selected item on the Craft tab can show it. Nothing is ordered: the player sets the amount and presses the order button. Empty when the workshop does not make
     * the item, which the screen says.
     *
     * @param snapshot the board's snapshot, as the screen has it
     * @param stack    the stack dragged in
     * @return the craftable to select, if the workshop makes the item
     */
    public static Optional<ItemStack> craftable(WorkshopSnapshot snapshot, ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }

        return snapshot.craftables().stream()
                .map(CraftRow::result)
                .filter(result -> ItemStack.isSameItemSameComponents(result, stack))
                .findFirst()
                .map(result -> result.copyWithCount(1));
    }

    /**
     * Keeps the counted craftables of a loaded workshop, so the board still knows them when the workshop is asleep, see {@link CraftableKeeper#keep}.
     */
    private static void keepCraftables(ServerLevel level, Workshop workshop, List<CraftRow> craftables) {
        CraftableKeeper.keep(level, workshop, craftables.stream().map(row -> new CraftableCounts.Count(row.result(), row.amount())).toList());
    }

    /**
     * @return the rows of the workshop's marked machines, in the order of the parts, at most {@link #MAX_MACHINES}
     */
    private static List<MachineRow> machineRows(ServerLevel level, Workshop workshop) {
        List<MachineRow> rows = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (rows.size() == MAX_MACHINES) {
                break;
            }
            if (part.kind() == PartKind.MACHINE && part.machine().isPresent()) {
                rows.add(machineRow(level, workshop, part.pos(), part.machine().get()));
            }
        }
        return List.copyOf(rows);
    }

    /**
     * The row of one machine. The batch is the one of this workshop at the machine's position. The sides are every face of the machine in the order of
     * their directions, so two copies of the same machine encode the same; a face without a role is {@link MachineSide#ANY}.
     */
    private static MachineRow machineRow(ServerLevel level, Workshop workshop, BlockPos pos, Machine machine) {
        boolean loaded = level.isLoaded(pos);
        ItemStack block = new ItemStack(BuiltInRegistries.BLOCK.getValue(machine.block()).asItem());
        List<SideRow> sides = Arrays.stream(Direction.values())
                .map(side -> new SideRow(side, machine.sideOf(side)))
                .toList();
        Optional<BatchRow> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos))
                .filter(found -> found.workshop().equals(workshop.id()))
                .map(found -> new BatchRow(found.recipe().result(), found.crafts(), found.collected()));
        return new MachineRow(pos.immutable(), block, loaded, sides, batch);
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
