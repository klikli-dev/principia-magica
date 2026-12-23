// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * One edit of a seal's settings, asked for by the seal screen. The server applies it with {@link SealEdits#apply}, which validates every
 * field against the config and the world, so a client cannot set anything a seal could not hold.
 *
 * @param kind  the edit
 * @param index the entry or rule the edit is about, where the edit has one
 * @param value the mode, the attribute mode or the index of a tag, where the edit has one
 * @param stack the item the edit uses: the item to add, the icon of a tag entry, or the reference item. Empty where the edit has none.
 * @param rule  the attribute rule an {@link Kind#ADD_RULE} adds. Empty otherwise.
 */
public record SealAction(Kind kind, int index, int value, ItemStack stack, Optional<AttributeRule> rule) {

    public SealAction(Kind kind, int index, int value, ItemStack stack) {
        this(kind, index, value, stack, Optional.empty());
    }

    public enum Kind {
        /**
         * Sent by a client that knows no edit of this number. The server ignores it.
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
         * Turns an item entry into a tag entry of its item's first tag, or a tag entry back into an item entry.
         */
        TOGGLE_TAG,
        /**
         * Sets the tag of a tag entry to the tag at the value, in the order the icon item's tags are listed.
         */
        SET_ENTRY_TAG,
        /**
         * Sets the icon of a tag entry to the stack, which must be an item of the entry's tag.
         */
        SET_ICON,
        /**
         * Sets the reference item of the Attributes mode, or clears it when the stack is empty.
         */
        SET_REFERENCE,
        /**
         * Sets the Attributes match mode; the value is the {@code AttributeFilterMode} ordinal.
         */
        ATTRIBUTE_MODE,
        /**
         * Adds the rule, which must be one of the rules the library offers for the reference item.
         */
        ADD_RULE,
        /**
         * Removes the attribute rule at the index.
         */
        REMOVE_RULE,
        /**
         * Inverts the attribute rule at the index.
         */
        INVERT_RULE,
        /**
         * Sets the item the attribute filter shows: a single item that passes the rules. An empty stack shows the container's contents again.
         */
        SET_DISPLAY,
        /**
         * Removes every attribute rule. The reference item and the match mode stay.
         */
        CLEAR_RULES
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, SealAction> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(SealAction::kindOf, Kind::ordinal), SealAction::kind,
            ByteBufCodecs.VAR_INT, SealAction::index,
            ByteBufCodecs.VAR_INT, SealAction::value,
            ItemStack.OPTIONAL_STREAM_CODEC, SealAction::stack,
            ByteBufCodecs.optional(AttributeRule.STREAM_CODEC), SealAction::rule,
            SealAction::new
    );

    /**
     * An unknown kind from a client becomes {@link Kind#NONE}, so decoding never fails on it.
     */
    private static Kind kindOf(int id) {
        return id >= 0 && id < Kind.values().length ? Kind.values()[id] : Kind.NONE;
    }
}
