// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job;

/**
 * What the Sap of an axiom does for its job. Sap is one primal, but its meaning depends on what the golem does: the harvesting jobs get
 * extra drops, the storage job gets extra carried stacks. The storage job never duplicates items.
 */
public enum SapEffect {
    /**
     * Each harvested block may give one extra unit of its main drop, see {@link GolemDrops#withSapYield}.
     */
    DUPLICATE_DROPS,
    /**
     * The golem carries one more item stack per strength, see {@link com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects#extraCarrySlots}.
     */
    CARRY_STACKS,
    /**
     * Sap has no effect for the job yet, e.g. the crafting job.
     */
    NONE
}
