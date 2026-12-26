// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * STUB: the planner is written after its tests, see the production gametests.
 */
public final class ProductionPlanner {

    private ProductionPlanner() {
    }

    /**
     * A planned production, and the work the search spent on it.
     *
     * @param plan the plan
     * @param work the work spent, in search steps
     */
    public record Result(ProductionPlan plan, int work) {
    }

    public static Result plan(List<ItemStack> stock, List<Method> methods, ItemStack target, int amount, int depthLimit, int workLimit) {
        return new Result(new ProductionPlan(ProductionPlan.Outcome.MISSING, target, amount, 0, 0, 0, List.of(), List.of(),
                List.of(new Amount(target, amount)), List.of()), 0);
    }
}
