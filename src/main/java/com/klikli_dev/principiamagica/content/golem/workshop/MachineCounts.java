// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/**
 * The machine counts of a workshop as the order board's lines show them: each marked machine is in one group only, making or idle, and a marked
 * machine with no batch is idle.
 *
 * @param marked the marked machines
 * @param making the machines whose batch runs
 */
public record MachineCounts(int marked, int making) {

    public static final StreamCodec<ByteBuf, MachineCounts> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MachineCounts::marked,
            ByteBufCodecs.VAR_INT, MachineCounts::making,
            MachineCounts::new);

    /**
     * @return the counts of the workshop's marked machines
     */
    public static MachineCounts of(ServerLevel level, Workshop workshop) {
        int marked = 0;
        int making = 0;
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.MACHINE || part.machine().isEmpty()) {
                continue;
            }
            marked++;
            Optional<MachineBatch> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), part.pos()));
            if (batch.isPresent()) {
                making++;
            }
        }
        return new MachineCounts(marked, making);
    }
}
