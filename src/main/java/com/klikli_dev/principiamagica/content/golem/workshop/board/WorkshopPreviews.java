// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionPreviews;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopLookups;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The server's answer to the order board's preview request. The checks run in this order, and a refused check answers at once without computing
 * anything: the player must be in reach of the board, the item must be a stack, and the amount must be from one to the order's maximum. Only then is
 * the request counted against the player's {@link PreviewLimiter}; the board's workshop, its recipe and its crafting golem are checked last.
 * A ready answer also says how the golems would make the order in steps, when one step does not cover it, see {@link ProductionPreviews}.
 */
public final class WorkshopPreviews {

    private WorkshopPreviews() {
    }

    /**
     * @param player  the player who asks
     * @param board   the board the player uses
     * @param item    the item of the order
     * @param amount  the amount asked for
     * @param limiter the player's limiter, which counts the asks
     * @param now     the game time
     * @return the answer
     */
    public static WorkshopPreview answer(ServerPlayer player, BlockPos board, ItemStack item, int amount, PreviewLimiter limiter, long now) {
        return answer(player, BoardAccess.atBoard(board), item, amount, limiter, now);
    }

    /**
     * The same answer, for the way the player reaches the board: a player who carries the bound portable board gets it from anywhere in the
     * dimension, see {@link BoardAccess}. Any refusal of the access is the board being unavailable to this player.
     *
     * @param player  the player who asks
     * @param access  how the player reaches the board
     * @param item    the item of the order
     * @param amount  the amount asked for
     * @param limiter the player's limiter, which counts the asks
     * @param now     the game time
     * @return the answer
     */
    public static WorkshopPreview answer(ServerPlayer player, BoardAccess access, ItemStack item, int amount, PreviewLimiter limiter, long now) {
        if (!access.valid(player)) {
            return WorkshopPreview.none(WorkshopPreview.Status.NO_BOARD);
        }

        if (item.isEmpty() || amount < 1 || amount > Order.MAX_AMOUNT) {
            return WorkshopPreview.none(WorkshopPreview.Status.REFUSED);
        }

        if (!limiter.allow(now)) {
            return WorkshopPreview.none(WorkshopPreview.Status.LIMITED);
        }

        ServerLevel level = (ServerLevel) player.level();
        Optional<Workshop> found = access.workshop(level);
        if (found.isEmpty()) {
            return WorkshopPreview.none(WorkshopPreview.Status.NO_WORKSHOP);
        }

        Workshop workshop = found.get();
        if (OrderAccounting.craftingGolems(level, workshop).isEmpty()) {
            return WorkshopPreview.none(WorkshopPreview.Status.NO_CRAFTER);
        }

        WorkshopLookups lookups = new WorkshopLookups(level);
        Optional<WorkshopOrders.Preview> preview = WorkshopOrders.preview(lookups, workshop, item, amount);
        if (preview.isEmpty()) {
            return WorkshopPreview.none(WorkshopPreview.Status.NO_RECIPE);
        }

        WorkshopOrders.Preview made = preview.get();
        return new WorkshopPreview(WorkshopPreview.Status.READY, made.amount(), made.crafts(), made.perCraft(), rows(made.ingredients()),
                made.machine(), made.marked(), ProductionPreviews.of(level, workshop, item, made.amount(), lookups));
    }

    /**
     * @return the ingredients as rows of the answer, at most {@link WorkshopPreview#MAX_INGREDIENTS}
     */
    private static List<WorkshopPreview.Row> rows(List<CraftPlanning.Ingredient> ingredients) {
        List<WorkshopPreview.Row> merged = new ArrayList<>();
        for (CraftPlanning.Ingredient ingredient : ingredients) {
            int index = -1;
            for (int i = 0; i < merged.size(); i++) {
                if (ItemStack.isSameItemSameComponents(merged.get(i).stack(), ingredient.example())) {
                    index = i;
                    break;
                }
            }
            if (index < 0) {
                merged.add(new WorkshopPreview.Row(ingredient.example().copyWithCount(1), ingredient.needed(), ingredient.available(),
                        ingredient.kept(), ingredient.inDeposit()));
            } else {
                WorkshopPreview.Row existing = merged.get(index);
                merged.set(index, new WorkshopPreview.Row(existing.stack(), existing.needed() + ingredient.needed(),
                        existing.available() + ingredient.available(), Math.max(existing.kept(), ingredient.kept()),
                        Math.max(existing.inDeposit(), ingredient.inDeposit())));
            }
        }
        return merged.stream().limit(WorkshopPreview.MAX_INGREDIENTS).toList();
    }
}
