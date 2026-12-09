// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabTarget;
import com.klikli_dev.principiamagica.content.archaeology.scarab.client.ScarabClientState;
import com.klikli_dev.principiamagica.network.Message;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Triggers client-side glow flashes and palm particles for Seeking Scarab actions.
 */
public record MessageScarabFeedback(InteractionHand hand, Feedback kind, ScarabTarget target) implements Message {

    public enum Feedback {
        SWITCH,
        LAUNCH,
        NONE_IN_RANGE,
        EMPTY;

        public static final StreamCodec<ByteBuf, Feedback> STREAM_CODEC =
                ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);
    }

    private static final StreamCodec<ByteBuf, InteractionHand> HAND_CODEC =
            ByteBufCodecs.idMapper(i -> InteractionHand.values()[i], Enum::ordinal);

    public static final Type<MessageScarabFeedback> TYPE = new Type<>(PrincipiaMagica.loc("scarab_feedback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageScarabFeedback> STREAM_CODEC = StreamCodec.composite(
            HAND_CODEC, MessageScarabFeedback::hand,
            Feedback.STREAM_CODEC, MessageScarabFeedback::kind,
            ScarabTarget.STREAM_CODEC, MessageScarabFeedback::target,
            MessageScarabFeedback::new
    );

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ScarabClientState.onFeedback(this.hand, this.kind, this.target);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
