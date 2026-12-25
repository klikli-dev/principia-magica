// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * One edit of a Recipe Tablet's machine form, asked for by the tablet screen. The server applies it with {@link RecipeTabletMenu#applyMachine}, which
 * checks the Stylus, the tablet in the slot, and the edit itself, see {@link MachineTabletEdits}.
 * <p>
 * The fields each kind reads: {@link Kind#SET_INPUT} and the input kinds read {@link #index}; the cell's item is {@link #stack}; the counts and the time
 * limit read {@link #amount}; the tie reads {@link #pos}. Other fields are ignored.
 *
 * @param kind   the edit
 * @param index  the input cell, for the input kinds
 * @param stack  the item the cell or the output gets, or a stack of the block item for {@link Kind#SET_MACHINE}
 * @param amount the count of an input or the output, or the time limit in seconds, zero for the default
 * @param pos    the machine position for {@link Kind#SET_TIE}
 */
public record MachineTabletAction(Kind kind, int index, ItemStack stack, int amount, Optional<BlockPos> pos) {

    public enum Kind {
        /**
         * Sent by a client that knows no edit of this number. The server ignores it.
         */
        NONE,
        /**
         * Sets the machine to the block of the block item in {@link #stack}. A tie to another block is dropped.
         */
        SET_MACHINE,
        /**
         * Sets the input at the index to one of the stack's item, or appends it when the index is one past the last input. The count is kept, or one.
         */
        SET_INPUT,
        /**
         * Removes the input at the index. The inputs after it move up.
         */
        CLEAR_INPUT,
        /**
         * Sets the count of the input at the index, see {@link #amount}.
         */
        SET_INPUT_COUNT,
        /**
         * Sets the output to one of the stack's item, keeping its count, or clears it if the stack is empty.
         */
        SET_OUTPUT,
        /**
         * Sets the count of the output, see {@link #amount}.
         */
        SET_OUTPUT_COUNT,
        /**
         * Sets the time limit in seconds, see {@link #amount}. Zero is the default time limit.
         */
        SET_TIME_LIMIT,
        /**
         * Ties the machine to the machine at {@link #pos}, which must be of the machine's block.
         */
        SET_TIE,
        /**
         * Unties the machine: any marked machine of its block is used.
         */
        CLEAR_TIE,
        /**
         * Removes the machine form altogether: the tablet holds no machine form.
         */
        CLEAR
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, MachineTabletAction> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(MachineTabletAction::kindOf, Kind::ordinal), MachineTabletAction::kind,
            ByteBufCodecs.VAR_INT, MachineTabletAction::index,
            ItemStack.OPTIONAL_STREAM_CODEC, MachineTabletAction::stack,
            ByteBufCodecs.VAR_INT, MachineTabletAction::amount,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MachineTabletAction::pos,
            MachineTabletAction::new
    );

    /**
     * An unknown kind from a client becomes {@link Kind#NONE}, so decoding never fails on it.
     */
    private static Kind kindOf(int id) {
        return id >= 0 && id < Kind.values().length ? Kind.values()[id] : Kind.NONE;
    }

    /**
     * @return the edit that sets the machine to the block item
     */
    public static MachineTabletAction setMachine(ItemStack blockItem) {
        return new MachineTabletAction(Kind.SET_MACHINE, 0, blockItem, 0, Optional.empty());
    }

    /**
     * @return the edit that sets the input at the index to one of the stack's item
     */
    public static MachineTabletAction setInput(int index, ItemStack item) {
        return new MachineTabletAction(Kind.SET_INPUT, index, item, 0, Optional.empty());
    }

    /**
     * @return the edit that removes the input at the index
     */
    public static MachineTabletAction clearInput(int index) {
        return new MachineTabletAction(Kind.CLEAR_INPUT, index, ItemStack.EMPTY, 0, Optional.empty());
    }

    /**
     * @return the edit that sets the count of the input at the index
     */
    public static MachineTabletAction setInputCount(int index, int count) {
        return new MachineTabletAction(Kind.SET_INPUT_COUNT, index, ItemStack.EMPTY, count, Optional.empty());
    }

    /**
     * @return the edit that sets the output to the stack's item, or clears it
     */
    public static MachineTabletAction setOutput(ItemStack item) {
        return new MachineTabletAction(Kind.SET_OUTPUT, 0, item, 0, Optional.empty());
    }

    /**
     * @return the edit that sets the output's count
     */
    public static MachineTabletAction setOutputCount(int count) {
        return new MachineTabletAction(Kind.SET_OUTPUT_COUNT, 0, ItemStack.EMPTY, count, Optional.empty());
    }

    /**
     * @return the edit that sets the time limit in seconds, zero for the default
     */
    public static MachineTabletAction setTimeLimit(int seconds) {
        return new MachineTabletAction(Kind.SET_TIME_LIMIT, 0, ItemStack.EMPTY, seconds, Optional.empty());
    }

    /**
     * @return the edit that ties the machine to the machine at the position
     */
    public static MachineTabletAction setTie(BlockPos machine) {
        return new MachineTabletAction(Kind.SET_TIE, 0, ItemStack.EMPTY, 0, Optional.of(machine));
    }

    /**
     * @return the edit that unties the machine
     */
    public static MachineTabletAction clearTie() {
        return new MachineTabletAction(Kind.CLEAR_TIE, 0, ItemStack.EMPTY, 0, Optional.empty());
    }

    /**
     * @return the edit that removes the machine form
     */
    public static MachineTabletAction clearMachine() {
        return new MachineTabletAction(Kind.CLEAR, 0, ItemStack.EMPTY, 0, Optional.empty());
    }
}
