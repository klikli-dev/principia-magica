// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * The answer to the order board's preview of an order: what the order would be, and the ingredients its crafts need, with how many the workshop
 * has of each. The server sends it to the player who asked, see {@link WorkshopPreviews}.
 *
 * @param status      how the answer went; anything but {@link Status#READY} carries no ingredients
 * @param amount      the amount the order would have, in whole crafts
 * @param crafts      how many crafts make the amount
 * @param perCraft    how many items one craft makes
 * @param ingredients the ingredients of the crafts, at most {@link #MAX_INGREDIENTS}
 * @param machine     the block item of the machine the item needs, when only a machine makes it; empty otherwise
 * @param marked      whether a machine of that kind is marked in the workshop
 * @param plan        how the golems would make the order in steps, when one step does not cover it, see {@link PlanPreview}
 */
public record WorkshopPreview(Status status, int amount, int crafts, int perCraft, List<Row> ingredients, ItemStack machine, boolean marked,
                              Optional<PlanPreview> plan) {

    /**
     * The most ingredients one answer carries. The screen scrolls through them.
     */
    public static final int MAX_INGREDIENTS = 32;

    /**
     * How an answer went.
     */
    public enum Status {
        /** The preview is made: the amount, the crafts and the ingredients are set. */
        READY,
        /** No tablet of the workshop makes the item. */
        NO_RECIPE,
        /** No crafting golem is loaded, so nothing makes the item now; the order would wait. */
        NO_CRAFTER,
        /** The request's item or amount is not valid. Nothing was computed. */
        REFUSED,
        /** The player asked too often. The screen may ask again later. */
        LIMITED,
        /** The player is not at the board, or the board is gone. */
        NO_BOARD,
        /** The board has no workshop. */
        NO_WORKSHOP;

        /**
         * The status on the wire, by its ordinal. An ordinal that is no status is rejected with a {@link DecoderException}, so a bad packet fails to
         * decode instead of showing another status.
         */
        public static final StreamCodec<ByteBuf, Status> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(ordinal -> ofOrdinal(ordinal, values()), Status::ordinal);

        private static Status ofOrdinal(int ordinal, Status[] statuses) {
            if (ordinal < 0 || ordinal >= statuses.length) {
                throw new DecoderException("No preview status " + ordinal);
            }
            return statuses[ordinal];
        }
    }

    /**
     * One ingredient: an item of the crafts, with how many they need, and how many the workshop may take for them.
     *
     * @param stack     the item, a stack of one
     * @param needed    how many the crafts need
     * @param available how many the workshop may take for them now
     * @param kept      how many the containers hold of the item that their stock targets keep back from the crafts
     * @param inDeposit how many lie in deposit-only containers, which the golems never take from; zero when nothing is missing
     */
    public record Row(ItemStack stack, int needed, int available, int kept, int inDeposit) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, Row::stack,
                ByteBufCodecs.VAR_INT, Row::needed,
                ByteBufCodecs.VAR_INT, Row::available,
                ByteBufCodecs.VAR_INT, Row::kept,
                ByteBufCodecs.VAR_INT, Row::inDeposit,
                Row::new);

        /**
         * @return how many are still missing for the crafts, never negative
         */
        public int missing() {
            return Math.max(0, this.needed - this.available);
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, WorkshopPreview> STREAM_CODEC = StreamCodec.composite(
            Status.STREAM_CODEC, WorkshopPreview::status,
            ByteBufCodecs.VAR_INT, WorkshopPreview::amount,
            ByteBufCodecs.VAR_INT, WorkshopPreview::crafts,
            ByteBufCodecs.VAR_INT, WorkshopPreview::perCraft,
            Row.STREAM_CODEC.apply(ByteBufCodecs.list()), WorkshopPreview::ingredients,
            ItemStack.OPTIONAL_STREAM_CODEC, WorkshopPreview::machine,
            ByteBufCodecs.BOOL, WorkshopPreview::marked,
            ByteBufCodecs.optional(PlanPreview.STREAM_CODEC), WorkshopPreview::plan,
            WorkshopPreview::new);

    /**
     * @return an answer with no amount, no ingredients and no machine, for the statuses that compute nothing
     */
    public static WorkshopPreview none(Status status) {
        return new WorkshopPreview(status, 0, 0, 0, List.of(), ItemStack.EMPTY, false, Optional.empty());
    }
}
