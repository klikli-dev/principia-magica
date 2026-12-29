// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.info;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderStateText;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.seal.SealText;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The snapshot of one golem automation block, as the server builds it for a crosshair request and the client turns it into rows, see
 * {@link #rows}. The crosshair HUD and the Jade tooltip both draw those rows, so they always show the same content, the way the libation
 * blocks do through {@code LibationInfo}. A block the server has nothing to say about gets no snapshot at all.
 * <p>
 * The variants are the kinds of blocks: a part or board that is not linked to a workshop, and one of the linked parts. A seal is not a
 * workshop part, so it has its own variant too.
 */
public sealed interface WorkshopInfo
        permits WorkshopInfo.Unlinked, WorkshopInfo.OrderBoard, WorkshopInfo.PlanningDesk, WorkshopInfo.WorkMat,
        WorkshopInfo.TabletShelf, WorkshopInfo.Silo, WorkshopInfo.Seal, WorkshopInfo.Machine {

    /**
     * A part or board that is not linked to a workshop.
     */
    record Unlinked() implements WorkshopInfo {
    }

    /**
     * The first active order of a linked board, with the numbers the queue's short label needs.
     *
     * @param result       the item of the order, a stack of one
     * @param delivered    how many of it are delivered
     * @param amount       how many the order asks for
     * @param state        the state of the order
     * @param toPlayer     whether the order goes to the player
     * @param missingCount how many items the order is missing
     * @param progress     the crafts finished of all its crafts, or the items collected of all needed, for a production
     */
    record FirstOrder(ItemStack result, int delivered, int amount, OrderAccounting.State state, boolean toPlayer, int missingCount,
                      Optional<Progress> progress) {
        public static final StreamCodec<RegistryFriendlyByteBuf, FirstOrder> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, FirstOrder::result,
                ByteBufCodecs.VAR_INT, FirstOrder::delivered,
                ByteBufCodecs.VAR_INT, FirstOrder::amount,
                OrderAccounting.State.STREAM_CODEC, FirstOrder::state,
                ByteBufCodecs.BOOL, FirstOrder::toPlayer,
                ByteBufCodecs.VAR_INT, FirstOrder::missingCount,
                ByteBufCodecs.optional(Progress.STREAM_CODEC), FirstOrder::progress,
                FirstOrder::new);
    }

    /**
     * The progress of a production, as the queue's short label counts it.
     */
    record Progress(int collected, int needed) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Progress> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Progress::collected,
                ByteBufCodecs.VAR_INT, Progress::needed,
                Progress::new);
    }

    /**
     * A linked order board.
     *
     * @param first    the first active order, if one is open
     * @param open     how many orders are open
     * @param golems   how many golems of the workshop are loaded
     * @param machines the marked machines of the workshop, by group
     */
    record OrderBoard(Optional<FirstOrder> first, int open, int golems, MachineCounts machines) implements WorkshopInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, OrderBoard> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(FirstOrder.STREAM_CODEC), OrderBoard::first,
                ByteBufCodecs.VAR_INT, OrderBoard::open,
                ByteBufCodecs.VAR_INT, OrderBoard::golems,
                MachineCounts.STREAM_CODEC, OrderBoard::machines,
                OrderBoard::new);
    }

    /**
     * A linked planning desk.
     *
     * @param depth  the plan depth of the workshop
     * @param places how many productions the workshop has places for
     */
    record PlanningDesk(int depth, int places) implements WorkshopInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, PlanningDesk> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PlanningDesk::depth,
                ByteBufCodecs.VAR_INT, PlanningDesk::places,
                PlanningDesk::new);
    }

    /**
     * The golem holding a work mat, if one does.
     *
     * @param name     the name of the golem, bounded
     * @param crafting the item the golem crafts, if its run names one
     */
    record MatHolder(String name, Optional<ItemStack> crafting) {
        public static final StreamCodec<RegistryFriendlyByteBuf, MatHolder> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, MatHolder::name,
                ByteBufCodecs.optional(ItemStack.OPTIONAL_STREAM_CODEC), MatHolder::crafting,
                MatHolder::new);
    }

    /**
     * A linked work mat.
     */
    record WorkMat(Optional<MatHolder> holder) implements WorkshopInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, WorkMat> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(MatHolder.STREAM_CODEC), WorkMat::holder,
                WorkMat::new);
    }

    /**
     * A linked tablet shelf.
     *
     * @param count      how many tablets the shelf holds
     * @param capacity   how many it holds at most
     * @param aimedSlot  the slot the hit falls in, or -1 for none
     * @param aimedResult the result of the tablet in the aimed slot, empty when the aimed slot holds none
     */
    record TabletShelf(int count, int capacity, int aimedSlot, ItemStack aimedResult) implements WorkshopInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, TabletShelf> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TabletShelf::count,
                ByteBufCodecs.VAR_INT, TabletShelf::capacity,
                ByteBufCodecs.VAR_INT, TabletShelf::aimedSlot,
                ItemStack.OPTIONAL_STREAM_CODEC, TabletShelf::aimedResult,
                TabletShelf::new);
    }

    /**
     * A linked silo, the same for both halves.
     *
     * @param used      how many items the silo holds
     * @param capacity  how many it holds at most
     * @param orderItem the item of the order that owns the silo, if one is known
     */
    record Silo(int used, int capacity, Optional<ItemStack> orderItem) implements WorkshopInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, Silo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Silo::used,
                ByteBufCodecs.VAR_INT, Silo::capacity,
                ByteBufCodecs.optional(ItemStack.OPTIONAL_STREAM_CODEC), Silo::orderItem,
                Silo::new);
    }

    /**
     * A clay seal, placed: the same facts the server sends to Jade today.
     */
    record Seal(boolean filters, SealKind kind, int count, boolean deny, boolean respectData) implements WorkshopInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, Seal> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Seal::filters,
                SEAL_KIND_CODEC, Seal::kind,
                ByteBufCodecs.VAR_INT, Seal::count,
                ByteBufCodecs.BOOL, Seal::deny,
                ByteBufCodecs.BOOL, Seal::respectData,
                Seal::new);
    }

    /**
     * The batch of a marked machine.
     *
     * @param result      the item one craft gives out
     * @param collected   how many results the golems have taken out
     * @param total       how many results the batch owes in all
     */
    record MachineBatchInfo(ItemStack result, int collected, int total) {
        public static final StreamCodec<RegistryFriendlyByteBuf, MachineBatchInfo> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, MachineBatchInfo::result,
                ByteBufCodecs.VAR_INT, MachineBatchInfo::collected,
                ByteBufCodecs.VAR_INT, MachineBatchInfo::total,
                MachineBatchInfo::new);
    }

    /**
     * A marked machine.
     *
     * @param batch the batch running at the machine, if one does
     */
    record Machine(Optional<MachineBatchInfo> batch) implements WorkshopInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, Machine> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(MachineBatchInfo.STREAM_CODEC), Machine::batch,
                Machine::new);
    }

    /**
     * The {@link SealKind} on the wire, by its ordinal. An ordinal that is no kind is rejected, so a bad packet fails to decode instead of
     * showing another kind.
     */
    static final StreamCodec<RegistryFriendlyByteBuf, SealKind> SEAL_KIND_CODEC = StreamCodec.of(
            (buf, kind) -> ByteBufCodecs.VAR_INT.encode(buf, kind.ordinal()),
            buf -> {
                int ordinal = ByteBufCodecs.VAR_INT.decode(buf);
                SealKind[] kinds = SealKind.values();
                if (ordinal < 0 || ordinal >= kinds.length) {
                    throw new DecoderException("No seal kind " + ordinal);
                }
                return kinds[ordinal];
            });

    /**
     * The snapshot on the wire, by the ordinal of its variant. An ordinal that is no variant is rejected, so a bad packet fails to decode
     * instead of showing another block.
     */
    StreamCodec<RegistryFriendlyByteBuf, WorkshopInfo> STREAM_CODEC = StreamCodec.of(WorkshopInfo::write, WorkshopInfo::read);

    private static void write(RegistryFriendlyByteBuf buf, WorkshopInfo info) {
        int discriminator = switch (info) {
            case Unlinked ignored -> 0;
            case OrderBoard ignored -> 1;
            case PlanningDesk ignored -> 2;
            case WorkMat ignored -> 3;
            case TabletShelf ignored -> 4;
            case Silo ignored -> 5;
            case Seal ignored -> 6;
            case Machine ignored -> 7;
        };
        ByteBufCodecs.VAR_INT.encode(buf, discriminator);
        switch (info) {
            case Unlinked ignored -> {
            }
            case OrderBoard orderBoard -> OrderBoard.STREAM_CODEC.encode(buf, orderBoard);
            case PlanningDesk planningDesk -> PlanningDesk.STREAM_CODEC.encode(buf, planningDesk);
            case WorkMat workMat -> WorkMat.STREAM_CODEC.encode(buf, workMat);
            case TabletShelf tabletShelf -> TabletShelf.STREAM_CODEC.encode(buf, tabletShelf);
            case Silo silo -> Silo.STREAM_CODEC.encode(buf, silo);
            case Seal seal -> Seal.STREAM_CODEC.encode(buf, seal);
            case Machine machine -> Machine.STREAM_CODEC.encode(buf, machine);
        }
    }

    private static WorkshopInfo read(RegistryFriendlyByteBuf buf) {
        int discriminator = ByteBufCodecs.VAR_INT.decode(buf);
        return switch (discriminator) {
            case 0 -> new Unlinked();
            case 1 -> OrderBoard.STREAM_CODEC.decode(buf);
            case 2 -> PlanningDesk.STREAM_CODEC.decode(buf);
            case 3 -> WorkMat.STREAM_CODEC.decode(buf);
            case 4 -> TabletShelf.STREAM_CODEC.decode(buf);
            case 5 -> Silo.STREAM_CODEC.decode(buf);
            case 6 -> Seal.STREAM_CODEC.decode(buf);
            case 7 -> Machine.STREAM_CODEC.decode(buf);
            default -> throw new DecoderException("No workshop info " + discriminator);
        };
    }

    /**
     * The gold of the fill bars, the same as the libation crafting bars.
     */
    int BAR_COLOR = 0xFFFFD36B;

    /**
     * @param info          the snapshot of the block
     * @param holdingStylus whether the player holds a stylus, which suppresses the neutral hint rows that ask for one
     * @return the rows of the block, the same for the crosshair HUD and the Jade tooltip
     */
    public static List<InfoRow> rows(WorkshopInfo info, boolean holdingStylus) {
        return switch (info) {
            case Unlinked ignored -> unlinkedRows(holdingStylus);
            case OrderBoard orderBoard -> orderBoardRows(orderBoard, holdingStylus);
            case PlanningDesk planningDesk -> List.of(
                    InfoRow.plain(Plurals.of("hud.principiamagica.workshop.desk.depth", planningDesk.depth())),
                    InfoRow.plain(Component.translatable("hud.principiamagica.workshop.desk.places", planningDesk.places())));
            case WorkMat workMat -> workMatRows(workMat);
            case TabletShelf tabletShelf -> tabletShelfRows(tabletShelf);
            case Silo silo -> siloRows(silo);
            case Seal seal -> SealText.lines(seal.filters(), seal.kind(), seal.count(), seal.deny(), seal.respectData(), true).stream()
                    .map(InfoRow::plain)
                    .toList();
            case Machine machine -> machineRows(machine);
        };
    }

    private static List<InfoRow> unlinkedRows(boolean holdingStylus) {
        List<InfoRow> rows = List.of(InfoRow.colored(Component.translatable("hud.principiamagica.workshop.not_linked"),
                InfoRow.PROBLEM_COLOR));
        if (holdingStylus) {
            return rows;
        }
        return List.of(rows.getFirst(), InfoRow.colored(Component.translatable("hud.principiamagica.workshop.link_hint"),
                InfoRow.NEUTRAL_COLOR));
    }

    private static List<InfoRow> orderBoardRows(OrderBoard board, boolean holdingStylus) {
        List<InfoRow> rows = new ArrayList<>();
        board.first().ifPresent(first -> {
            rows.add(InfoRow.withItem(first.result(),
                    Component.translatable("hud.principiamagica.workshop.board.first_order", first.result().getHoverName(),
                            first.delivered(), first.amount())));
            rows.add(InfoRow.colored(shortLabel(first), first.state().needsAction() ? InfoRow.PROBLEM_COLOR : InfoRow.NEUTRAL_COLOR));
        });
        rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.workshop.board.open", board.open())));
        rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.workshop.board.golems", board.golems()),
                board.golems() > 0 ? InfoRow.TEXT_COLOR : InfoRow.PROBLEM_COLOR));
        if (board.machines().marked() > 0) {
            rows.add(machinesRow(board.machines()));
        }
        if (!holdingStylus) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.workshop.board.hint.open", KeyCombo.RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR));
        }
        return List.copyOf(rows);
    }

    /**
     * The short label of the first order, the same text the queue shows, see {@link OrderStateText}.
     */
    private static Component shortLabel(FirstOrder order) {
        return OrderStateText.shortLabel(order.state(), order.progress().isPresent(),
                order.progress().map(Progress::collected).orElse(0), order.progress().map(Progress::needed).orElse(0),
                order.missingCount());
    }

    private static InfoRow machinesRow(MachineCounts counts) {
        MutableComponent line = Component.translatable("hud.principiamagica.workshop.board.machines", counts.marked());
        if (counts.making() > 0) {
            line.append(", ").append(Component.translatable("hud.principiamagica.workshop.board.machines.making", counts.making()));
        }
        return InfoRow.colored(line, InfoRow.TEXT_COLOR);
    }

    private static List<InfoRow> workMatRows(WorkMat mat) {
        if (mat.holder().isEmpty()) {
            return List.of(InfoRow.plain(Component.translatable("hud.principiamagica.workshop.mat.free")));
        }
        MatHolder holder = mat.holder().get();
        if (holder.crafting().isPresent()) {
            ItemStack crafting = holder.crafting().get();
            return List.of(InfoRow.withItem(crafting,
                    Component.translatable("hud.principiamagica.workshop.mat.crafts", holder.name(), crafting.getHoverName())));
        }
        return List.of(InfoRow.plain(Component.translatable("hud.principiamagica.workshop.mat.works", holder.name())));
    }

    private static List<InfoRow> tabletShelfRows(TabletShelf shelf) {
        List<InfoRow> rows = new ArrayList<>();
        rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.workshop.shelf.tablets", shelf.count(), shelf.capacity())));
        if (shelf.aimedSlot() >= 0 && !shelf.aimedResult().isEmpty()) {
            rows.add(InfoRow.withItem(shelf.aimedResult(),
                    Component.translatable("hud.principiamagica.workshop.shelf.makes", shelf.aimedResult().getHoverName())));
        } else if (shelf.aimedSlot() >= 0 && shelf.count() == 0) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.workshop.shelf.hint.add", KeyCombo.RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR));
        }
        return List.copyOf(rows);
    }

    private static List<InfoRow> siloRows(Silo silo) {
        List<InfoRow> rows = new ArrayList<>();
        float fraction = silo.capacity() > 0 ? silo.used() / (float) silo.capacity() : 0.0F;
        rows.add(InfoRow.withBar(Component.translatable("hud.principiamagica.workshop.silo.used", silo.used(), silo.capacity()),
                fraction, BAR_COLOR));
        if (silo.orderItem().isPresent()) {
            ItemStack orderItem = silo.orderItem().get();
            rows.add(InfoRow.withItem(orderItem,
                    Component.translatable("hud.principiamagica.workshop.silo.order", orderItem.getHoverName())));
        } else {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.workshop.silo.no_order"), InfoRow.NEUTRAL_COLOR));
        }
        return List.copyOf(rows);
    }

    private static List<InfoRow> machineRows(Machine machine) {
        List<InfoRow> rows = new ArrayList<>();
        if (machine.batch().isEmpty()) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.workshop.machine.idle"), InfoRow.NEUTRAL_COLOR));
        } else {
            MachineBatchInfo batch = machine.batch().get();
            float fraction = batch.total() > 0 ? batch.collected() / (float) batch.total() : 0.0F;
            rows.add(new InfoRow(Component.translatable("hud.principiamagica.workshop.machine.making", batch.result().getHoverName(),
                    batch.collected(), batch.total()), InfoRow.TEXT_COLOR, batch.result(), 0, fraction, BAR_COLOR));
        }
        return List.copyOf(rows);
    }
}
