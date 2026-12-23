// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;

/**
 * A block linked to a workshop's board that the workshop uses without being a container of the golems' storage: a tablet shelf supplies recipes.
 * The position is in the board's dimension, see {@link Workshop#board()}.
 *
 * @param pos  the position of the part's block
 * @param kind what kind of part it is, see {@link PartKind}
 */
public record WorkshopPart(BlockPos pos, PartKind kind) {

    public static final Codec<WorkshopPart> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(WorkshopPart::pos),
            PartKind.CODEC.fieldOf("kind").forGetter(WorkshopPart::kind)
    ).apply(instance, WorkshopPart::new));

    public static final StreamCodec<ByteBuf, WorkshopPart> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, WorkshopPart::pos,
            PartKind.STREAM_CODEC, WorkshopPart::kind,
            WorkshopPart::new
    );
}
