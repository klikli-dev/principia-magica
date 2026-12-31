// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a principle gauge's filter screen edits: a gauge placed in the level, or a gauge item in the player's inventory.
 */
public sealed interface GaugeTarget {

    /**
     * A placed principle gauge.
     *
     * @param pos the gauge's position
     */
    record Placed(BlockPos pos) implements GaugeTarget {
    }

    /**
     * A principle gauge item in the player's inventory.
     *
     * @param slot the inventory slot of the item
     */
    record Held(int slot) implements GaugeTarget {
    }

    StreamCodec<RegistryFriendlyByteBuf, GaugeTarget> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public GaugeTarget decode(RegistryFriendlyByteBuf buf) {
            return buf.readBoolean() ? new Placed(buf.readBlockPos()) : new Held(buf.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, GaugeTarget target) {
            switch (target) {
                case Placed placed -> {
                    buf.writeBoolean(true);
                    buf.writeBlockPos(placed.pos());
                }
                case Held held -> {
                    buf.writeBoolean(false);
                    buf.writeVarInt(held.slot());
                }
            }
        }
    };
}
