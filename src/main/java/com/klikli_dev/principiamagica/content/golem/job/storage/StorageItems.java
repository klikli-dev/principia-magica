// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The rules of the storage job that do not depend on the golem's behaviour: what counts as the same kind of item, which containers
 * the workplace storage links resolve to, which seals filter a sorted container, and where a stack has a home.
 * <p>
 * Kinds: two stacks are the same kind when they are the same item with the same data components, except the damage. Damaged tools
 * therefore group by type, while enchanted books and potions group by their content. A carried stack only merges with an exactly equal one,
 * so a damaged tool never takes the damage of another.
 * <p>
 * Containers: a double chest is one container with two halves, and each half exposes the handler of the whole chest. Links are resolved to
 * the canonical position of the chest, so the two halves of one chest are the same container. Items never move between halves, and linking
 * both halves gives one container, not two.
 * <p>
 * Seals: a sorted container with a seal that filters (see {@link SealConfig#filters}) admits exactly what the seals admit, combined with any,
 * even when it is empty. Its items the seals do not admit are {@link StorageRank#MISPLACED}. A sorted container without such a seal admits the
 * kinds it holds. Seals on a catch-all container are a label only.
 * <p>
 * Chunks are never loaded: a link or a seal in an unloaded chunk is skipped.
 * <p>
 * What the crafting golems keep in a container stays there, see {@link #takeable}.
 */
public final class StorageItems {

    private StorageItems() {
    }

    /**
     * @return the kind of the stack: a single item with the stack's data components minus the damage, see the class comment
     */
    public static ItemStack kindOf(ItemStack stack) {
        ItemStack kind = stack.copyWithCount(1);
        kind.remove(DataComponents.DAMAGE);
        return kind;
    }

    /**
     * @return true if both stacks are the same kind of item, see {@link #kindOf}
     */
    public static boolean sameKind(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(kindOf(a), kindOf(b));
    }

    /**
     * A usable container of the workplace storage links, resolved to its canonical position.
     *
     * @param pos     the position of the link the container was found by, which is the position the golem walks to
     * @param key     the canonical position: the same for both halves of a double chest
     * @param rank    the rank of the links the container was found by
     * @param handler the item handler of the container
     * @param filters the filtering seals of the container, empty unless it is sorted and some seal filters. Several combine with any.
     */
    public record StorageContainer(BlockPos pos, BlockPos key, StorageRank rank, ResourceHandler<ItemResource> handler, List<SealConfig> filters) {
    }

    /**
     * @return the canonical position of the container at pos: the lower of the two halves of a double chest, or pos itself. Requires a loaded pos.
     */
    public static BlockPos canonical(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (isDoubleChest(state)) {
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            return pos.compareTo(other) <= 0 ? pos : other;
        }

        return pos;
    }

    private static boolean isDoubleChest(BlockState state) {
        return state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE;
    }

    /**
     * The positions a container occupies: both halves of a double chest, or the key alone.
     */
    public static List<BlockPos> halves(ServerLevel level, BlockPos key) {
        BlockState state = level.getBlockState(key);
        if (isDoubleChest(state)) {
            return List.of(key, ChestBlock.getConnectedBlockPos(key, state));
        }

        return List.of(key);
    }

    /**
     * A filtering seal of a container, with its position: the seal is where a standing order's amount is set.
     *
     * @param pos    the seal's block position
     * @param config the seal's configuration, as it is now
     */
    public record FilteringSeal(BlockPos pos, SealConfig config) {
    }

    /**
     * The filtering seals of a container: every seal on an outward side of a half of the container, whose mode currently filters. Seals
     * look at their own block entity, so a seal's configuration is read as it is now. Only loaded chunks are read.
     */
    public static List<SealConfig> filtersOf(ServerLevel level, BlockPos key) {
        return filteringSeals(level, key).stream().map(FilteringSeal::config).toList();
    }

    /**
     * The same seals as {@link #filtersOf}, each with its position, in the same order.
     */
    public static List<FilteringSeal> filteringSeals(ServerLevel level, BlockPos key) {
        List<FilteringSeal> filters = new ArrayList<>();
        for (BlockPos half : halves(level, key)) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockPos sealPos = half.relative(facing);
                if (!level.isLoaded(sealPos)) {
                    continue;
                }

                BlockState state = level.getBlockState(sealPos);
                if (!(state.getBlock() instanceof SealBlock) || state.getValue(BlockStateProperties.HORIZONTAL_FACING) != facing) {
                    continue;
                }

                BlockEntity blockEntity = level.getBlockEntity(sealPos);
                if (blockEntity instanceof SealBlockEntity seal && seal.config().filters()) {
                    filters.add(new FilteringSeal(sealPos.immutable(), seal.config()));
                }
            }
        }

        return filters;
    }

    /**
     * How many of the stack's kind may leave the container: not what the stock target of one of its seals keeps for the crafting golems, nor what a
     * production of theirs reserves in it. A storage golem that took those would have them made or fetched again, over and over.
     */
    public static int takeable(ServerLevel level, StorageContainer container, ItemStack stack) {
        int target = 0;
        for (SealConfig seal : filtersOf(level, container.key())) {
            target = Math.max(target, seal.stockFor(stack, level));
        }
        return Math.max(0, CraftPlanning.countKind(container.handler(), stack) - target - Productions.reservedAt(level, container.key(), stack));
    }

    /**
     * How many times {@link #containers} has scanned a workplace's links. Only the server thread scans, so a plain counter is enough; the gametests
     * read it to bound the work of a snapshot build.
     */
    private static long containerScans;

    /**
     * @return how many times {@link #containers} has scanned a workplace's links so far
     */
    public static long containerScans() {
        return containerScans;
    }

    /**
     * The usable containers of the given rank in the workplace, one per canonical position, in link order. Links in unloaded chunks
     * and links without an item handler are skipped.
     */
    public static List<StorageContainer> containers(ServerLevel level, Workplace workplace, StorageRank rank) {
        containerScans++;
        List<StorageContainer> containers = new ArrayList<>();
        Set<BlockPos> keys = new HashSet<>();
        for (ContainerLink link : workplace.links()) {
            if (StorageRank.ofRole(link.role()) != rank || !level.isLoaded(link.pos())) {
                continue;
            }

            var handler = ContainerAccess.itemHandler(level, link);
            if (handler == null) {
                continue;
            }

            StorageContainer container = containerOf(level, link, rank, handler);
            if (keys.add(container.key())) {
                containers.add(container);
            }
        }

        return containers;
    }

    /**
     * The container a link resolves to, with its filtering seals. Seals only filter sorted containers: a catch-all seal is a label only.
     */
    public static StorageContainer containerOf(ServerLevel level, ContainerLink link, StorageRank rank, ResourceHandler<ItemResource> handler) {
        BlockPos key = canonical(level, link.pos());
        List<SealConfig> filters = rank == StorageRank.SORTED ? filtersOf(level, key) : List.of();
        return new StorageContainer(link.pos(), key, rank, handler, filters);
    }

    /**
     * @return true if the workplace has a usable sorted or catch-all container. Used for the NO_STORAGE status.
     */
    public static boolean hasUsableLinks(ServerLevel level, Workplace workplace) {
        return !containers(level, workplace, StorageRank.SORTED).isEmpty() || !containers(level, workplace, StorageRank.CATCH_ALL).isEmpty();
    }

    /**
     * @return true if the handler holds a stack of the same kind as the stack, see {@link #sameKind}
     */
    public static boolean containsKind(ResourceHandler<ItemResource> handler, ItemStack stack) {
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (!resource.isEmpty() && sameKind(resource.toStack(), stack)) {
                return true;
            }
        }

        return false;
    }

    /**
     * @return true if the container admits the stack in principle, ignoring its room. A catch-all admits anything. A sorted container
     * admits what its filtering seals admit, combined with any, or, without such a seal, the kinds it holds.
     */
    public static boolean accepts(Level level, StorageContainer container, ItemStack stack) {
        return switch (container.rank()) {
            case CATCH_ALL -> true;
            case SORTED -> container.filters().isEmpty()
                    ? containsKind(container.handler(), stack)
                    : SealConfig.anyMatches(container.filters(), stack, level);
            default -> false;
        };
    }

    /**
     * @return the rank an item of the stack has in the container: {@link StorageRank#SEALED} or {@link StorageRank#MISPLACED} in a sealed
     * sorted container, depending on whether the seals admit it, otherwise the rank of the container.
     */
    public static StorageRank rankOf(Level level, StorageContainer container, ItemStack stack) {
        if (container.rank() != StorageRank.SORTED || container.filters().isEmpty()) {
            return container.rank();
        }

        return SealConfig.anyMatches(container.filters(), stack, level) ? StorageRank.SEALED : StorageRank.MISPLACED;
    }

    /**
     * @return how many of the stack the handler would take, up to the amount. The insert is simulated, nothing moves.
     */
    public static int simulateInsert(ResourceHandler<ItemResource> handler, ItemStack stack, int amount) {
        if (amount <= 0) {
            return 0;
        }

        try (Transaction transaction = Transaction.openRoot()) {
            // Closing a transaction without committing it aborts the insert.
            return handler.insert(ItemResource.of(stack), amount, transaction);
        }
    }

    /**
     * The sorted container that takes the stack, see {@link #home}.
     *
     * @param pos  the position of the container
     * @param room how many of the stack it takes
     */
    public record Home(BlockPos pos, int room) {
    }

    /**
     * The nearest sorted container of the workplace that takes some of the stack, up to the amount. The container at excludeKey is never a
     * home, so items do not move within one container (e.g. between the halves of a double chest). Only containers the golem can reach
     * (not reserved by another golem) are considered.
     */
    public static Optional<Home> home(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack stack, int amount, BlockPos excludeKey) {
        return containers(level, workplace, StorageRank.SORTED).stream()
                .filter(container -> !container.key().equals(excludeKey))
                .filter(container -> MoveToAndInteract.isAvailable(level, golem, container.pos()))
                .filter(container -> accepts(level, container, stack))
                .map(container -> new Home(container.pos(), simulateInsert(container.handler(), stack, amount)))
                .filter(home -> home.room() > 0)
                .min(Comparator.comparingDouble(home -> home.pos().distSqr(golem.blockPosition())));
    }

    /**
     * @return true if some sorted container of the workplace takes the stack right now, see {@link #home}
     */
    public static boolean hasSortedRoom(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack stack) {
        return home(level, golem, workplace, stack, stack.getMaxStackSize(), null).isPresent();
    }

    /**
     * @return the most of the stack (up to the amount) that one reachable catch-all container other than the one at excludeKey takes right now.
     * Zero if there is none. Used for items that leave a sealed container: they may only leave when a catch-all has room for them.
     */
    public static int catchAllRoom(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack stack, int amount, BlockPos excludeKey) {
        return containers(level, workplace, StorageRank.CATCH_ALL).stream()
                .filter(container -> !container.key().equals(excludeKey))
                .filter(container -> MoveToAndInteract.isAvailable(level, golem, container.pos()))
                .mapToInt(container -> simulateInsert(container.handler(), stack, amount))
                .max()
                .orElse(0);
    }

    /**
     * Where an item taken out of an intake container goes: the nearest sorted home, and if there is none and the caller allows it, the nearest
     * catch-all container with room. The container at excludeKey is never a destination.
     */
    public static Optional<Home> destination(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack stack, int amount, BlockPos excludeKey, boolean allowCatchAll) {
        Optional<Home> sorted = home(level, golem, workplace, stack, amount, excludeKey);
        if (sorted.isPresent() || !allowCatchAll) {
            return sorted;
        }

        return containers(level, workplace, StorageRank.CATCH_ALL).stream()
                .filter(container -> !container.key().equals(excludeKey))
                .filter(container -> MoveToAndInteract.isAvailable(level, golem, container.pos()))
                .map(container -> new Home(container.pos(), simulateInsert(container.handler(), stack, amount)))
                .filter(home -> home.room() > 0)
                .min(Comparator.comparingDouble(home -> home.pos().distSqr(golem.blockPosition())));
    }

    /**
     * @return true if the stack has a sorted home or a catch-all container with room right now, see {@link #destination}
     */
    public static boolean hasDestination(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack stack) {
        return destination(level, golem, workplace, stack, stack.getCount(), null, true).isPresent();
    }

    /**
     * The link role check of the storage job: whether a position is linked as the given rank in the workplace, see {@link StorageRank#ofRole}.
     */
    public static boolean isLinkedAs(Workplace workplace, BlockPos pos, StorageRank rank) {
        return workplace.links().stream().anyMatch(link -> link.pos().equals(pos) && StorageRank.ofRole(link.role()) == rank);
    }
}
