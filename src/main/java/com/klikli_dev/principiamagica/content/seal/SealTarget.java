// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a seal's settings edit: a seal placed in the level, or a seal item in the player's inventory. The config of a placed seal is its
 * block entity's, the config of a held seal is the one on its item stack, and the placed seal takes it over when it is placed.
 */
public sealed interface SealTarget {

    /**
     * A placed seal.
     *
     * @param pos the seal's position
     */
    record Placed(BlockPos pos) implements SealTarget {
    }

    /**
     * A seal item in the player's inventory.
     *
     * @param slot the inventory slot of the item, see {@link net.minecraft.world.entity.player.Inventory}
     */
    record Held(int slot) implements SealTarget {
    }

    StreamCodec<RegistryFriendlyByteBuf, SealTarget> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SealTarget decode(RegistryFriendlyByteBuf buf) {
            return buf.readBoolean() ? new Placed(buf.readBlockPos()) : new Held(buf.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, SealTarget target) {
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
