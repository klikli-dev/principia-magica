// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * The board a portable order board is bound to: the workshop it was bound to, and the board's dimension and position. The workshop id is checked
 * on every use, so a binding goes stale when the board is taken down and another workshop takes its place.
 *
 * @param workshop the id of the workshop the board had when the item was bound
 * @param board    the dimension and position of the board
 */
public record BoardBinding(UUID workshop, GlobalPos board) {

    public static final Codec<BoardBinding> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("workshop").forGetter(BoardBinding::workshop),
            GlobalPos.CODEC.fieldOf("board").forGetter(BoardBinding::board)
    ).apply(instance, BoardBinding::new));

    public static final StreamCodec<ByteBuf, BoardBinding> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, BoardBinding::workshop,
            GlobalPos.STREAM_CODEC, BoardBinding::board,
            BoardBinding::new
    );
}
