// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One edit of a Recipe Tablet's pattern, asked for by the tablet screen. The server applies it with {@link RecipeTabletMenu#apply}, which checks
 * the Stylus, the tablet in the slot and the cell, and resolves the recipe itself.
 *
 * @param kind  the edit
 * @param index the cell of the 3x3 grid, row by row, for {@link Kind#SET_CELL}
 * @param stack the item the cell gets: one item, or empty to clear the cell
 */
public record TabletAction(Kind kind, int index, ItemStack stack) {

    public enum Kind {
        /**
         * Sent by a client that knows no edit of this number. The server ignores it.
         */
        NONE,
        /**
         * Sets the cell at the index to one of the stack's item, or clears it if the stack is empty.
         */
        SET_CELL,
        /**
         * Clears every cell of the pattern: the tablet becomes blank.
         */
        CLEAR
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TabletAction> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(TabletAction::kindOf, Kind::ordinal), TabletAction::kind,
            ByteBufCodecs.VAR_INT, TabletAction::index,
            ItemStack.OPTIONAL_STREAM_CODEC, TabletAction::stack,
            TabletAction::new
    );

    /**
     * An unknown kind from a client becomes {@link Kind#NONE}, so decoding never fails on it.
     */
    private static Kind kindOf(int id) {
        return id >= 0 && id < Kind.values().length ? Kind.values()[id] : Kind.NONE;
    }
}
