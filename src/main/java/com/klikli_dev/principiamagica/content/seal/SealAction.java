// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One edit of a seal's settings, asked for by the seal screen. The server applies it with {@link SealEdits#apply}, which validates every
 * field, so a client cannot set anything a seal could not hold.
 *
 * @param kind  the edit
 * @param index the entry or rule the edit is about, where the edit has one
 * @param value the mode, attribute mode or tag index the edit sets, where the edit has one
 * @param stack the item the edit uses: the item to add, or the reference item. Empty where the edit has none.
 */
public record SealAction(Kind kind, int index, int value, ItemStack stack) {

    public enum Kind {
        /**
         * Asked for by a client that sent no known edit. The server ignores it.
         */
        NONE,
        /**
         * Sets the mode; the value is the {@link SealMode} ordinal.
         */
        MODE,
        /**
         * Toggles whether Items entries match the components of the item.
         */
        RESPECT_COMPONENTS,
        /**
         * Adds the stack as an item entry.
         */
        ADD_ITEM,
        /**
         * Removes the entry at the index.
         */
        REMOVE_ENTRY,
        /**
         * Turns the entry at the index into a tag entry of its item's first tag, or back into an item entry.
         */
        TOGGLE_TAG,
        /**
         * Moves a tag entry's icon to the next item of its tag.
         */
        NEXT_TAG_ICON,
        /**
         * Sets the reference item of the Attributes mode, or clears it when the stack is empty.
         */
        SET_REFERENCE,
        /**
         * Sets the Attributes match mode; the value is the {@code AttributeFilterMode} ordinal.
         */
        ATTRIBUTE_MODE,
        /**
         * Adds a rule that the item is in the tag at the value of the reference item's tags.
         */
        ADD_TAG_RULE,
        /**
         * Removes the attribute rule at the index.
         */
        REMOVE_RULE,
        /**
         * Inverts the attribute rule at the index.
         */
        INVERT_RULE
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, SealAction> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(SealAction::kindOf, Kind::ordinal), SealAction::kind,
            ByteBufCodecs.VAR_INT, SealAction::index,
            ByteBufCodecs.VAR_INT, SealAction::value,
            ItemStack.OPTIONAL_STREAM_CODEC, SealAction::stack,
            SealAction::new
    );

    /**
     * An unknown kind from a client becomes {@link Kind#NONE}, so decoding never fails on it.
     */
    private static Kind kindOf(int id) {
        return id >= 0 && id < Kind.values().length ? Kind.values()[id] : Kind.NONE;
    }
}
