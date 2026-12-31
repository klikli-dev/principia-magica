// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.info;

import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionFlow;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfGeometry;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * Builds the {@link WorkshopInfo} snapshot of a block for a crosshair request. Never loads a chunk: a block in an unloaded chunk, or a
 * block the client should not ask about, gets no snapshot. Only the first active order of a board is evaluated, and no storage contents
 * are read.
 */
public final class WorkshopInfoBuilder {

    private WorkshopInfoBuilder() {
    }

    /**
     * @param level the level the block is in
     * @param pos   the position of the block under the crosshair
     * @param hit   the location the crosshair hits on the block
     * @return the snapshot of the block, or empty if there is nothing to say about it
     */
    public static Optional<WorkshopInfo> of(ServerLevel level, BlockPos pos, Vec3 hit) {
        if (!level.hasChunkAt(pos)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SealBlock) {
            return level.getBlockEntity(pos) instanceof SealBlockEntity seal ? Optional.of(sealInfo(seal)) : Optional.empty();
        }
        if (state.getBlock() instanceof OrderBoardBlock) {
            return level.getBlockEntity(pos) instanceof OrderBoardBlockEntity board
                    ? boardInfo(level, board) : Optional.empty();
        }
        if (state.getBlock() instanceof ArchiveBlock) {
            return archiveInfo(level, pos);
        }
        if (state.getBlock() instanceof TabletShelfBlock) {
            return shelfInfo(level, pos, hit);
        }
        if (state.getBlock() instanceof ScribalOrreryBlock) {
            return orreryInfo(level, pos);
        }
        if (state.getBlock() instanceof WaterClockBlock) {
            return waterClockInfo(level, pos);
        }
        if (state.getBlock() instanceof WorkMatBlock) {
            return matInfo(level, pos);
        }
        Optional<Workshop> workshop = workshopAt(level, pos);
        if (workshop.isPresent() && workshop.get().partAt(pos).filter(part -> part.kind() == PartKind.MACHINE).isPresent()) {
            return machineInfo(level, pos, workshop.get(), workshop.get().partAt(pos).get());
        }
        // An unmarked machine is not a workshop block yet: it has nothing to say, so it gets no snapshot at all
        return Optional.empty();
    }

    /**
     * The first-order facts of an order, kept between asks: evaluating an order reads its storage, so a crosshair that asks every 10 ticks
     * must not re-scan it every time.
     *
     * @param state        the state of the order
     * @param missingCount how many items the order is missing
     * @param progress     the progress of its production, if one runs
     * @param at           the game time the facts were taken
     */
    private record FirstOrderFacts(OrderAccounting.State state, int missingCount, Optional<WorkshopInfo.Progress> progress, long at) {
    }

    private static final int FIRST_ORDER_TTL_TICKS = 20;

    private static final Map<UUID, FirstOrderFacts> FIRST_ORDER_FACTS = new HashMap<>();

    /**
     * Drops the kept first-order facts for a single order.
     */
    public static void forget(UUID order) {
        FIRST_ORDER_FACTS.remove(order);
    }

    /**
     * Drops the kept first-order facts, once the server stops.
     */
    public static void forgetAll() {
        FIRST_ORDER_FACTS.clear();
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        forgetAll();
    }

    private static WorkshopInfo sealInfo(SealBlockEntity seal) {
        SealConfig config = seal.config();
        boolean deny = config instanceof SealConfig.ItemsSettings items && items.items().mode() == ListFilterMode.DENY;
        boolean respectData = config instanceof SealConfig.ItemsSettings items && items.items().respectDataComponents();
        return new WorkshopInfo.Seal(config.filters(), config.kind(), SealText.count(config), deny, respectData);
    }

    private static Optional<WorkshopInfo> boardInfo(ServerLevel level, OrderBoardBlockEntity board) {
        Optional<Workshop> workshop = board.workshop().flatMap(id -> Workshops.of(level).get(id));
        if (workshop.isEmpty()) {
            return Optional.of(new WorkshopInfo.Unlinked());
        }
        Workshop found = workshop.get();
        Optional<WorkshopInfo.FirstOrder> first = found.orders().stream()
                .filter(order -> !order.finished())
                .findFirst()
                .map(order -> firstOrder(level, found, order));
        int open = (int) found.orders().stream().filter(order -> !order.finished()).count();
        return Optional.of(new WorkshopInfo.OrderBoard(first, open, OrderAccounting.loadedGolems(level, found).size(),
                MachineCounts.of(level, found)));
    }

    private static WorkshopInfo.FirstOrder firstOrder(ServerLevel level, Workshop workshop, Order order) {
        long now = level.getGameTime();
        FirstOrderFacts kept = FIRST_ORDER_FACTS.get(order.id());
        // A game time that went backwards (a younger world) makes the kept facts stale: only a time at or after the take counts
        if (kept != null && now >= kept.at() && now - kept.at() < FIRST_ORDER_TTL_TICKS) {
            return new WorkshopInfo.FirstOrder(order.result().copyWithCount(1), order.delivered(), order.amount(), kept.state(),
                    order.toPlayer(), kept.missingCount(), kept.progress());
        }
        OrderAccounting.State state = OrderAccounting.stateOf(level, workshop, order);
        Optional<Production> production = Productions.of(level, order.id());
        Optional<WorkshopInfo.Progress> progress = Optional.empty();
        int missingCount = 0;
        if (production.isPresent()) {
            Production found = production.get();
            progress = Optional.of(found.stage() == Production.Stage.RETURNING
                    ? new WorkshopInfo.Progress(Productions.archiveTotal(level, found), Productions.heldUnstoredOf(level, found))
                    : craftProgress(found));
            missingCount = Productions.missingOf(level, found).stream().mapToInt(amount -> amount.count()).sum();
        } else if (state == OrderAccounting.State.WAITING_INGREDIENTS) {
            missingCount = OrderAccounting.missing(level, workshop, order).stream().mapToInt(ingredient -> ingredient.missing()).sum();
        }
        // Entries past the TTL belong to orders that may no longer exist: drop them when a fresh one is put in, so the map stays bounded
        FIRST_ORDER_FACTS.values().removeIf(facts -> now < facts.at() || now - facts.at() >= FIRST_ORDER_TTL_TICKS);
        FIRST_ORDER_FACTS.put(order.id(), new FirstOrderFacts(state, missingCount, progress, now));
        return new WorkshopInfo.FirstOrder(order.result().copyWithCount(1), order.delivered(), order.amount(), state,
                order.toPlayer(), missingCount, progress);
    }

    private static WorkshopInfo.Progress craftProgress(Production production) {
        int finished = 0;
        int crafts = 0;
        for (int step = 0; step < production.plan().steps().size(); step++) {
            finished += production.finishedOf(step);
            crafts += production.craftsOf(step);
        }
        return new WorkshopInfo.Progress(finished, crafts);
    }

    private static Optional<WorkshopInfo> archiveInfo(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ArchiveBlock)) {
            return Optional.empty();
        }
        Optional<ArchiveWall> wall = ArchiveWalls.formedWall(level, pos);
        if (wall.isEmpty() || ArchiveWalls.availability(level, wall.get()) == ArchiveWalls.Availability.BROKEN) {
            ArchiveStructure.Reason reason = ArchiveWalls.reasonAt(level, pos);
            return Optional.of(new WorkshopInfo.Archive(false, false, 0, 0, 0, 0, 0, reason));
        }
        ArchiveWall formed = wall.get();
        boolean linked = workshopAt(level, formed.index()).isPresent();
        int used = 0;
        Set<UUID> owners = new HashSet<>();
        for (BlockPos slatePos : formed.slatePositions()) {
            if (level.isLoaded(slatePos) && level.getBlockEntity(slatePos) instanceof ArchiveSlateBlockEntity slate) {
                used += slate.usedSlots();
                slate.owner().ifPresent(owners::add);
            }
        }
        return Optional.of(new WorkshopInfo.Archive(true, linked, formed.width(), formed.height(), used, formed.slots(),
                owners.size(), ArchiveStructure.Reason.NONE));
    }

    private static Optional<WorkshopInfo> shelfInfo(ServerLevel level, BlockPos pos, Vec3 hit) {
        if (!(level.getBlockEntity(pos) instanceof TabletShelfBlockEntity shelf)) {
            return Optional.empty();
        }
        if (workshopAt(level, pos).isEmpty()) {
            return Optional.of(new WorkshopInfo.Unlinked());
        }
        int aimedSlot = -1;
        ItemStack aimedResult = ItemStack.EMPTY;
        OptionalInt slot = TabletShelfGeometry.slotAt(
                level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING), hit, pos);
        if (slot.isPresent() && slot.getAsInt() >= 0 && slot.getAsInt() < TabletShelfBlockEntity.SLOTS) {
            aimedSlot = slot.getAsInt();
            aimedResult = resultOf(shelf.getItem(aimedSlot));
        }
        return Optional.of(new WorkshopInfo.TabletShelf(shelf.tabletCount(), TabletShelfBlockEntity.SLOTS, aimedSlot, aimedResult));
    }

    private static ItemStack resultOf(ItemStack tablet) {
        if (tablet.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Optional<MachineRecipe> machine = RecipeTabletItem.machineOf(tablet);
        if (machine.isPresent()) {
            return machine.get().result().copyWithCount(1);
        }
        if (RecipeTabletItem.isWritten(tablet)) {
            return RecipeTabletItem.recipeOf(tablet).result().copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }

    private static Optional<WorkshopInfo> orreryInfo(ServerLevel level, BlockPos pos) {
        Optional<Workshop> found = workshopAt(level, pos);
        if (found.isEmpty()) {
            return Optional.of(new WorkshopInfo.Unlinked());
        }
        Workshop workshop = found.get();
        ProductionCapacity.Capacity capacity = ProductionCapacity.of(level, workshop);
        OrreryCapacity.Result result = ProductionCapacity.bestResult(level, workshop)
                .orElseGet(() -> OrreryCapacity.evaluate(OrreryCapacity.Scan.EMPTY, 0));
        return Optional.of(new WorkshopInfo.Orrery(Productions.activeIn(level, workshop.id()), capacity.places(), capacity.depth(),
                result.researchCap(), result.depthCapped(), result.clocks(), result.rings(), result.mirroredPairs()));
    }

    private static Optional<WorkshopInfo> waterClockInfo(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof WaterClockBlockEntity clock)) {
            return Optional.empty();
        }
        boolean inRange = WaterClockBlockEntity.hasOrreryInRange(level, pos);
        Optional<ItemStack> item = inRange && clock.isTracking() && !clock.trackedItem().isEmpty()
                ? Optional.of(clock.trackedItem().copyWithCount(1)) : Optional.empty();
        return Optional.of(new WorkshopInfo.WaterClock(inRange, item, item.isPresent() ? clock.progress() : 0.0F));
    }

    private static Optional<WorkshopInfo> matInfo(ServerLevel level, BlockPos pos) {
        if (workshopAt(level, pos).isEmpty()) {
            return Optional.of(new WorkshopInfo.Unlinked());
        }
        Optional<WorkshopInfo.MatHolder> holder = WorkReservations.holderOf(level, pos).flatMap(golemId -> {
            if (!(level.getEntity(golemId) instanceof GolemEntity golem)) {
                return Optional.empty();
            }
            Optional<ItemStack> crafting = Optional.ofNullable(golem.getCraftRun()).map(CraftRun::result)
                    .filter(stack -> !stack.isEmpty()).map(stack -> stack.copyWithCount(1))
                    .or(() -> productionCrafting(level, golem, pos));
            return Optional.of(new WorkshopInfo.MatHolder(bounded(golem.getDisplayName().getString()), crafting));
        });
        return Optional.of(new WorkshopInfo.WorkMat(holder));
    }

    /**
     * The item a golem makes on a production step at this mat, if its work is at this mat: the step's first produced item.
     */
    private static Optional<ItemStack> productionCrafting(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Production> production = ProductionFlow.productionOf(level, golem.getUUID());
        if (production.isEmpty()) {
            return Optional.empty();
        }
        return production.get().workOf(golem.getUUID())
                .filter(work -> work.mat().equals(pos))
                .filter(work -> work.step() >= 0 && work.step() < production.get().plan().steps().size())
                .map(work -> production.get().plan().steps().get(work.step()))
                .filter(step -> !step.produces().isEmpty())
                .map(step -> step.produces().getFirst().item().copyWithCount(1));
    }

    private static Optional<WorkshopInfo> machineInfo(ServerLevel level, BlockPos pos, Workshop workshop, WorkshopPart part) {
        Optional<WorkshopInfo.MachineBatchInfo> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos))
                .filter(found -> found.workshop().equals(workshop.id()))
                .map(found -> new WorkshopInfo.MachineBatchInfo(found.recipe().result().copyWithCount(1), found.collected(),
                        Math.max(1, found.crafts() * Math.max(1, found.recipe().result().getCount()))));
        return Optional.of(new WorkshopInfo.Machine(batch));
    }

    /**
     * @return the workshop that links a part at the position, if one does
     */
    private static Optional<Workshop> workshopAt(ServerLevel level, BlockPos pos) {
        return Workshops.of(level).all().stream()
                .filter(workshop -> workshop.partAt(pos).isPresent())
                .findFirst();
    }

    private static String bounded(String text) {
        return text.length() <= 32 ? text : text.substring(0, 32);
    }
}
