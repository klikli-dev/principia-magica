// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

/**
 * The bounds of a production plan: how large a plan may be, and how much work the planner may spend on one plan. A plan that reaches a bound is
 * {@link ProductionPlan.Outcome#TOO_LARGE}, so a saved plan stays small and a search never runs on.
 */
public final class ProductionLimits {

    /**
     * The most of the target an order may ask a plan for.
     */
    public static final int MAX_AMOUNT = 4096;

    /**
     * The deepest plan: the final recipe counts as 1, every recipe below it one more.
     */
    public static final int MAX_DEPTH = 8;

    /**
     * The most crafts a plan holds, all of its steps together.
     */
    public static final int MAX_CRAFTS = 4096;

    /**
     * The most steps a plan holds.
     */
    public static final int MAX_STEPS = 128;

    /**
     * The most entries one list of a plan holds: the raw items, the surplus, and the missing items.
     */
    public static final int MAX_KINDS = 256;

    /**
     * The most entries one list of a step holds: the items it consumes, and the items it produces.
     */
    public static final int MAX_STEP_KINDS = 64;

    /**
     * The largest count of one entry, in a list or in a step.
     */
    public static final int MAX_COUNT = 65536;

    /**
     * The most archive slots a plan needs, see {@link ProductionPlan#slots()}.
     */
    public static final int MAX_SLOTS = 65536;

    /**
     * The most ledger entries the search holds at once: the stock kinds and the items the steps produce.
     */
    public static final int MAX_ENTRIES = 2048;

    /**
     * The most cells one method holds: the ingredients of one craft.
     */
    public static final int MAX_CELLS = 16;

    /**
     * The most options one cell holds: the items that may fill it.
     */
    public static final int MAX_OPTIONS = 64;

    /**
     * The most characters a method's id holds.
     */
    public static final int MAX_ID = 128;

    /**
     * The work a plan may spend when the caller gives no budget: about the cost of a few hundred cell checks per planned step.
     */
    public static final int DEFAULT_WORK = 50_000;

    private ProductionLimits() {
    }
}
