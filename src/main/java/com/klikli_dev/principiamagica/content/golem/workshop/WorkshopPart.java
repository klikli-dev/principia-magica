// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * A block linked to a workshop's board that the workshop uses without being a container of the golems' storage: a tablet shelf supplies recipes,
 * a machine takes items in and gives items out. The position is in the board's dimension, see {@link Workshop#board()}.
 * <p>
 * A part is linked by its position: the block there may be any block of the kind's rules, see {@link WorkshopParts}. Only a machine has data beyond
 * its kind, see {@link Machine}; a shelf has none. Parts saved before machines existed have no machine data and load as they were.
 *
 * @param pos     the position of the part's block
 * @param kind    what kind of part it is, see {@link PartKind}
 * @param machine the machine's data, present exactly for a {@link PartKind#MACHINE} part
 */
public record WorkshopPart(BlockPos pos, PartKind kind, Optional<Machine> machine) {

    public static final Codec<WorkshopPart> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(WorkshopPart::pos),
            PartKind.CODEC.fieldOf("kind").forGetter(WorkshopPart::kind),
            Machine.CODEC.optionalFieldOf("machine").forGetter(WorkshopPart::machine)
    ).apply(instance, WorkshopPart::new));

    public static final StreamCodec<ByteBuf, WorkshopPart> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, WorkshopPart::pos,
            PartKind.STREAM_CODEC, WorkshopPart::kind,
            ByteBufCodecs.optional(Machine.STREAM_CODEC), WorkshopPart::machine,
            WorkshopPart::new
    );

    /**
     * A part without machine data: a shelf, or a part that is not a machine.
     */
    public WorkshopPart(BlockPos pos, PartKind kind) {
        this(pos, kind, Optional.empty());
    }

    public WorkshopPart {
        machine = machine == null || kind != PartKind.MACHINE ? Optional.empty() : machine;
    }

    /**
     * @return the part with its machine data replaced. Does nothing to a part that is not a machine.
     */
    public WorkshopPart withMachine(Machine newMachine) {
        return new WorkshopPart(this.pos, this.kind, Optional.of(newMachine));
    }
}
