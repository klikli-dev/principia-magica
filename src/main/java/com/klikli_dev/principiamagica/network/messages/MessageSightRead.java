// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.SightReading;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Sent when the Sight reads what the player looks at, through the eye slot or the eye of an open menu. The client names only the target, a
 * block, an entity or a slot of the open menu. The server resolves the item itself, see {@link SightReading}.
 *
 * @param target what is read
 */
public record MessageSightRead(Target target) implements Message {

    public static final Type<MessageSightRead> TYPE = new Type<>(PrincipiaMagica.loc("sight_read"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSightRead> STREAM_CODEC = Target.STREAM_CODEC.map(MessageSightRead::new, MessageSightRead::target);

    private static final int BLOCK = 0;
    private static final int ENTITY = 1;
    private static final int SLOT = 2;

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        SightReading.read(player, this.target);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * What the Sight reads. Each variant is checked against the player on the server.
     */
    public sealed interface Target permits Target.BlockTarget, Target.EntityTarget, Target.SlotTarget {

        StreamCodec<RegistryFriendlyByteBuf, Target> STREAM_CODEC = StreamCodec.of(MessageSightRead::encodeTarget, MessageSightRead::decodeTarget);

        /**
         * A block under the crosshair.
         *
         * @param pos the position of the block
         */
        record BlockTarget(BlockPos pos) implements Target {
        }

        /**
         * An entity under the crosshair.
         *
         * @param entityId the network id of the entity
         */
        record EntityTarget(int entityId) implements Target {
        }

        /**
         * A slot of the open menu, the eye of a container screen.
         *
         * @param containerId the id of the menu, it must be the id of the menu the player has open
         * @param slotIndex the index of the slot in the slots of the menu
         */
        record SlotTarget(int containerId, int slotIndex) implements Target {
        }
    }

    private static void encodeTarget(RegistryFriendlyByteBuf buf, Target target) {
        switch (target) {
            case Target.BlockTarget block -> {
                buf.writeVarInt(BLOCK);
                BlockPos.STREAM_CODEC.encode(buf, block.pos());
            }
            case Target.EntityTarget entity -> {
                buf.writeVarInt(ENTITY);
                buf.writeVarInt(entity.entityId());
            }
            case Target.SlotTarget slot -> {
                buf.writeVarInt(SLOT);
                buf.writeVarInt(slot.containerId());
                buf.writeVarInt(slot.slotIndex());
            }
        }
    }

    private static Target decodeTarget(RegistryFriendlyByteBuf buf) {
        int kind = buf.readVarInt();
        return switch (kind) {
            case BLOCK -> new Target.BlockTarget(BlockPos.STREAM_CODEC.decode(buf));
            case ENTITY -> new Target.EntityTarget(buf.readVarInt());
            case SLOT -> new Target.SlotTarget(buf.readVarInt(), buf.readVarInt());
            default -> throw new IllegalArgumentException("Unknown sight target kind " + kind);
        };
    }
}
