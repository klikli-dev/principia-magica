// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import net.minecraft.resources.Identifier;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * An action the Scribe's Desk screen asks the server for. The server validates it, see {@link ScribesDeskMenu}.
 * <ul>
 *     <li>{@link Kind#READ}: fill one place the reading {@code chain} fits, the one covering the selected {@code gap}.</li>
 *     <li>{@link Kind#CANDIDATE}: cross the principle {@code principle} out as a candidate of {@code gap}, or undo it with {@code crossedOut}.</li>
 *     <li>{@link Kind#ACT}: the offering slot's action, a sacrifice or a pour, made on the selected {@code gap}.</li>
 * </ul>
 *
 * @param kind      the action.
 * @param chain     the reading, for {@link Kind#READ}. Empty otherwise.
 * @param gap       the position of the gap, for {@link Kind#CANDIDATE} and {@link Kind#ACT}.
 * @param principle the principle id, for {@link Kind#CANDIDATE}.
 * @param crossedOut true to cross the principle out, false to undo it. For {@link Kind#CANDIDATE}.
 */
public record MessageScribesDeskAction(Kind kind, Chain chain, int gap, Identifier principle, boolean crossedOut) implements Message {

    public enum Kind {
        READ,
        CANDIDATE,
        ACT
    }

    /**
     * Placeholder for the fields a kind does not use. The server ignores it.
     */
    private static final Identifier UNUSED = PrincipiaMagica.loc("unused");

    public static final Type<MessageScribesDeskAction> TYPE = new Type<>(PrincipiaMagica.loc("scribes_desk_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageScribesDeskAction> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Kind.values()[i], Kind::ordinal), MessageScribesDeskAction::kind,
            Chain.STREAM_CODEC, MessageScribesDeskAction::chain,
            ByteBufCodecs.VAR_INT, MessageScribesDeskAction::gap,
            Identifier.STREAM_CODEC, MessageScribesDeskAction::principle,
            ByteBufCodecs.BOOL, MessageScribesDeskAction::crossedOut,
            MessageScribesDeskAction::new
    );

    /**
     * @return the message that uses the reading {@code chain} to fill one place it fits, the one covering the selected {@code gap}.
     */
    public static MessageScribesDeskAction read(Chain chain, int gap) {
        return new MessageScribesDeskAction(Kind.READ, chain, gap, UNUSED, false);
    }

    /**
     * @return the message that crosses the principle out as a candidate of the gap, or undoes that.
     */
    public static MessageScribesDeskAction candidate(int gap, Identifier principle, boolean crossedOut) {
        return new MessageScribesDeskAction(Kind.CANDIDATE, Chain.EMPTY, gap, principle, crossedOut);
    }

    /**
     * @return the message that runs the offering slot's action on the selected gap.
     */
    public static MessageScribesDeskAction act(int gap) {
        return new MessageScribesDeskAction(Kind.ACT, Chain.EMPTY, gap, UNUSED, false);
    }

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof ScribesDeskMenu menu) {
            switch (this.kind) {
                case READ -> menu.readChain(player, this.chain, this.gap);
                case CANDIDATE -> menu.toggleCandidate(player, this.gap, this.principle, this.crossedOut);
                case ACT -> menu.act(player, this.gap);
            }
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
