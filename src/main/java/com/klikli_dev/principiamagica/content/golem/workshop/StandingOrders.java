// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEdits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The standing orders of a workshop: the stock targets of its sorted containers' seals. A standing order keeps an amount of an item in its container,
 * and the golems craft it whenever the container falls short, see {@link CraftPlanning#findGoal}. The targets are set on the seals, through
 * {@link SealEdits}; {@link #setAmount} is the one edit the order board makes, and it is checked against the seal as it is now.
 */
public final class StandingOrders {

    /**
     * One standing order: an item a filtering seal keeps in its container, and how many.
     *
     * @param container the canonical position of the sorted container
     * @param seal      the position of the seal that holds the target
     * @param index     the Items entry of the seal that holds the target
     * @param kind      the item, a stack of one
     * @param amount    how many the container keeps
     */
    public record Standing(BlockPos container, BlockPos seal, int index, ItemStack kind, int amount) {
    }

    /**
     * The outcome of an edit of a standing order.
     */
    public enum EditResult {
        /** The amount is set on the seal. */
        CHANGED,
        /** The target is not a standing order of the workshop now: its seal, golems or chunk are not loaded, or it was removed. */
        NOT_FOUND,
        /** The target's item or amount is not what the player saw: it was changed meanwhile. Nothing changed. */
        CHANGED_MEANWHILE,
        /** The seal refuses the amount, for example one above its limit. Nothing changed. */
        REFUSED
    }

    private StandingOrders() {
    }

    /**
     * @return the standing orders of the workshop's deposit containers, in container order, then in the order of the seals' entries. Empty if the
     * workshop has no loaded golem to read its links from. Only loaded seals are read.
     */
    public static List<Standing> list(ServerLevel level, Workshop workshop) {
        List<Standing> standing = new ArrayList<>();
        for (CraftContainer container : depositContainers(level, workshop)) {
            for (StorageItems.FilteringSeal seal : StorageItems.filteringSeals(level, container.key())) {
                if (!(seal.config() instanceof SealConfig.ItemsSettings items)) {
                    continue;
                }

                List<ItemStack> slots = SealConfig.itemSlots(items.items());
                for (int index = 0; index < slots.size(); index++) {
                    int amount = items.stockAt(index);
                    if (!slots.get(index).isEmpty() && amount > 0) {
                        standing.add(new Standing(container.key(), seal.pos(), index, slots.get(index).copyWithCount(1), amount));
                    }
                }
            }
        }
        return List.copyOf(standing);
    }

    /**
     * @return the loaded deposit containers of the workshop, read from the links of its first loaded golem with a workplace, as the crafting planner
     * reads them. Empty if no loaded golem has a workplace.
     */
    public static List<CraftContainer> depositContainers(ServerLevel level, Workshop workshop) {
        for (var golem : OrderAccounting.loadedGolems(level, workshop)) {
            Optional<Workplace> place = golem.getWorkplace(level);
            if (place.isPresent()) {
                return new StorageIndex(level, place.get()).deposits();
            }
        }
        return List.of();
    }

    /**
     * How many of the item a deposit container holds, counted as the crafting planner counts stock: the items of the kind in the container's handler,
     * see {@link CraftPlanning#countKind}.
     *
     * @return the count, or -1 if the container is not one of the given containers, so it is not loaded
     */
    public static int stockIn(List<CraftContainer> containers, BlockPos container, ItemStack kind) {
        for (CraftContainer found : containers) {
            if (found.key().equals(container)) {
                return CraftPlanning.countKind(found.handler(), kind.copyWithCount(1));
            }
        }
        return -1;
    }

    /**
     * Sets the amount a standing order keeps, on its seal. The order must still be one of the workshop's standing orders, with the item and the amount
     * the player saw, and its seal must be loaded. Zero removes the target. The seal's config is changed only through {@link SealEdits}.
     *
     * @param level      the level the workshop is saved in
     * @param workshop   the workshop the order belongs to
     * @param seal       the position of the seal that holds the target
     * @param index      the Items entry of the seal
     * @param seenItem   the item the player saw
     * @param seenAmount the amount the player saw
     * @param amount     the new amount
     * @return what happened; anything but {@link EditResult#CHANGED} changed nothing
     */
    public static EditResult setAmount(ServerLevel level, Workshop workshop, BlockPos seal, int index, ItemStack seenItem, int seenAmount, int amount) {
        Optional<Standing> current = list(level, workshop).stream()
                .filter(standing -> standing.seal().equals(seal) && standing.index() == index)
                .findFirst();
        if (current.isEmpty()) {
            return EditResult.NOT_FOUND;
        }

        Standing now = current.get();
        if (!ItemStack.isSameItemSameComponents(now.kind(), seenItem) || now.amount() != seenAmount) {
            return EditResult.CHANGED_MEANWHILE;
        }

        if (!level.isLoaded(now.seal())) {
            return EditResult.NOT_FOUND;
        }

        BlockEntity blockEntity = level.getBlockEntity(now.seal());
        if (!(blockEntity instanceof SealBlockEntity sealEntity)) {
            return EditResult.NOT_FOUND;
        }

        Optional<SealConfig> next = SealEdits.apply(sealEntity.config(), new SealAction(SealAction.Kind.SET_STOCK, now.index(), amount, ItemStack.EMPTY), level);
        if (next.isEmpty()) {
            return EditResult.REFUSED;
        }

        sealEntity.setConfig(next.get());
        return EditResult.CHANGED;
    }
}
