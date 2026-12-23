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
 * @param value the mode, the Items mode or the attribute mode, where the edit has one
 * @param stack the item the edit uses: the item of an Items slot, the display item, or the reference item. Empty where the edit has none.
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
        NONE(null),
        /**
         * Sets the Items mode to allow or deny; the value is the {@code ListFilterMode} ordinal. An item seal's edit.
         */
        ITEMS_MODE(SealKind.ITEMS),
        /**
         * Sets whether Items entries match the data components of the item, or only its item; the value is 1 to respect the data, 0 to ignore it.
         * An item seal's edit.
         */
        RESPECT_DATA(SealKind.ITEMS),
        /**
         * Sets the Items entry slot at the index to one item of the stack, or clears the slot if the stack is empty. An item seal's edit.
         */
        SET_ITEM(SealKind.ITEMS),
        /**
         * Sets the reference item of an attribute seal, or clears it when the stack is empty.
         */
        SET_REFERENCE(SealKind.ATTRIBUTES),
        /**
         * Sets the attribute seal's match mode; the value is the {@code AttributeFilterMode} ordinal.
         */
        ATTRIBUTE_MODE(SealKind.ATTRIBUTES),
        /**
         * Adds the rule, which must be one of the rules the library offers for the reference item. An attribute seal's edit.
         */
        ADD_RULE(SealKind.ATTRIBUTES),
        /**
         * Removes the attribute rule at the index. An attribute seal's edit.
         */
        REMOVE_RULE(SealKind.ATTRIBUTES),
        /**
         * Inverts the attribute rule at the index. An attribute seal's edit.
         */
        INVERT_RULE(SealKind.ATTRIBUTES),
        /**
         * Sets the item an attribute seal shows: a single item that passes the rules. An empty stack shows the container's contents again.
         */
        SET_DISPLAY(SealKind.ATTRIBUTES),
        /**
         * Removes every attribute rule of an attribute seal. The reference item and the match mode stay.
         */
        CLEAR_RULES(SealKind.ATTRIBUTES),
        /**
         * Sets the amount to keep in stock for the Items entry at the index; the value is the amount, zero clears the target. Only an entry that
         * holds an item can have a target. An item seal's edit.
         */
        SET_STOCK(SealKind.ITEMS);

        private final SealKind sealKind;

        Kind(SealKind sealKind) {
            this.sealKind = sealKind;
        }

        /**
         * @return the kind of seal the edit is for; null for {@link #NONE}, which no seal takes. A seal refuses an edit of another kind.
         */
        public SealKind sealKind() {
            return this.sealKind;
        }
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
