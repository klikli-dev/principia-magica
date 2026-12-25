// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/**
 * The machine counts of a workshop as the order board's lines show them: each marked machine is in one group only, stuck, waiting for fuel, or making,
 * and a marked machine with no batch is in none.
 *
 * @param marked  the marked machines
 * @param making  the machines whose batch runs
 * @param waiting the machines whose batch waits for fuel, see {@link OrderAccounting#waitsForFuel}
 * @param stuck   the machines whose batch is stuck, see {@link OrderAccounting#isStuck}
 */
public record MachineCounts(int marked, int making, int waiting, int stuck) {

    /**
     * @return the counts of the workshop's marked machines
     */
    public static MachineCounts of(ServerLevel level, Workshop workshop) {
        int marked = 0;
        int making = 0;
        int waiting = 0;
        int stuck = 0;
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.MACHINE || part.machine().isEmpty()) {
                continue;
            }
            marked++;
            Optional<MachineBatch> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), part.pos()));
            if (batch.isEmpty()) {
                continue;
            }
            if (OrderAccounting.isStuck(level, batch.get())) {
                stuck++;
            } else if (OrderAccounting.waitsForFuel(level, batch.get())) {
                waiting++;
            } else {
                making++;
            }
        }
        return new MachineCounts(marked, making, waiting, stuck);
    }
}
