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
import java.util.Locale;

/**
 * The part of the order board's preview that shows how the golems would make an order in steps: what comes from stock, what they make first, what
 * is missing, the archive slots, and the plan as a tree. It is computed only; nothing is started or reserved, see
 * {@link com.klikli_dev.principiamagica.content.golem.workshop.ProductionPreviews}. Every list is bounded, so the packet is.
 *
 * @param blocker    why the production cannot start now, or {@link Blocker#NONE}
 * @param crafts     how many crafts the steps run; zero when no complete plan could be shown
 * @param steps      how many steps the plan has
 * @param slotsNeeded the archive slots the plan needs
 * @param slotsFree   the free slots in the workshop's loaded archives that no order owns
 * @param stock      what the plan takes from the storage, per item, at most {@link #MAX_ITEMS}
 * @param make       what the golems make before the item itself, per item, at most {@link #MAX_ITEMS}
 * @param missing    what is neither in stock nor craftable, per item, at most {@link #MAX_ITEMS}
 * @param tree       the plan as indented rows, the item of the order first, at most {@link #MAX_NODES}
 * @param cut        whether the tree has more rows than it carries
 */
public record PlanPreview(Blocker blocker, int crafts, int steps, int slotsNeeded, int slotsFree, List<Entry> stock, List<Make> make,
                          List<Entry> missing, List<Node> tree, boolean cut) {

    public static final int MAX_ITEMS = 24;
    public static final int MAX_NODES = 64;

    /**
     * Why the production cannot start now.
     */
    public enum Blocker {
        /** Nothing stands in the way. */
        NONE,
        /** No linked archive wall is loaded. */
        NO_ARCHIVE,
        /** The plan has a craft step, and no linked work mat is loaded. */
        NO_MAT,
        /** Every planning place of the workshop is taken. */
        NO_PLACE,
        /** The free archive slates do not hold the plan. */
        ARCHIVE_SPACE,
        /** The plan is beyond the planner's bounds. */
        TOO_LARGE,
        /** A step needs a machine, and none is marked for it. */
        NO_MACHINE,
        /** Some items are neither in stock nor craftable. */
        MISSING,
        /** The workshop lacks an archive or a work mat, and golems with both could make the item: the answer is only this hint. */
        NEEDS_PARTS
    }

    /**
     * How a row of the tree comes to be.
     */
    public enum How {
        /** A golem crafts it at a work mat. */
        HAND,
        /** A machine makes it. */
        MACHINE,
        /** The storage holds it. */
        STOCK,
        /** It is not there and cannot be made. */
        MISSING
    }

    /**
     * An item with a count.
     *
     * @param inDeposit how many lie in deposit-only containers, which the golems never take from; zero for entries that are not missing
     */
    public record Entry(ItemStack stack, int count, int inDeposit) {
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, Entry::stack,
                ByteBufCodecs.VAR_INT, Entry::count,
                ByteBufCodecs.VAR_INT, Entry::inDeposit,
                Entry::new);
    }

    /**
     * An item the golems make before the item of the order.
     *
     * @param machine whether a machine makes it
     */
    public record Make(ItemStack stack, int count, boolean machine) {
        static final StreamCodec<RegistryFriendlyByteBuf, Make> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, Make::stack,
                ByteBufCodecs.VAR_INT, Make::count,
                ByteBufCodecs.BOOL, Make::machine,
                Make::new);
    }

    /**
     * A row of the tree.
     *
     * @param indent    how deep the row is: zero for the item of the order
     * @param count     how many the row above takes of it
     * @param inDeposit how many lie in deposit-only containers, which the golems never take from; zero for rows that are not missing
     */
    public record Node(int indent, ItemStack stack, int count, How how, int inDeposit) {
        static final StreamCodec<RegistryFriendlyByteBuf, Node> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Node::indent,
                ItemStack.OPTIONAL_STREAM_CODEC, Node::stack,
                ByteBufCodecs.VAR_INT, Node::count,
                ordinal(How.values()), Node::how,
                ByteBufCodecs.VAR_INT, Node::inDeposit,
                Node::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PlanPreview> STREAM_CODEC = StreamCodec.of(
            PlanPreview::encode, PlanPreview::decode);

    /**
     * @return the answer that only hints at what an archive and a work mat would do, see {@link Blocker#NEEDS_PARTS}
     */
    public static PlanPreview needsParts() {
        return new PlanPreview(Blocker.NEEDS_PARTS, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of(), false);
    }

    private static <E extends Enum<E>> StreamCodec<ByteBuf, E> ordinal(E[] values) {
        return ByteBufCodecs.VAR_INT.map(ordinal -> {
            if (ordinal < 0 || ordinal >= values.length) {
                throw new DecoderException("No plan preview value " + ordinal);
            }
            return values[ordinal];
        }, Enum::ordinal);
    }

    private static void encode(RegistryFriendlyByteBuf buf, PlanPreview preview) {
        ordinal(Blocker.values()).encode(buf, preview.blocker);
        buf.writeVarInt(preview.crafts);
        buf.writeVarInt(preview.steps);
        buf.writeVarInt(preview.slotsNeeded);
        buf.writeVarInt(preview.slotsFree);
        Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ITEMS)).encode(buf, preview.stock);
        Make.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ITEMS)).encode(buf, preview.make);
        Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ITEMS)).encode(buf, preview.missing);
        Node.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_NODES)).encode(buf, preview.tree);
        buf.writeBoolean(preview.cut);
    }

    private static PlanPreview decode(RegistryFriendlyByteBuf buf) {
        return new PlanPreview(ordinal(Blocker.values()).decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ITEMS)).decode(buf),
                Make.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ITEMS)).decode(buf),
                Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ITEMS)).decode(buf),
                Node.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_NODES)).decode(buf),
                buf.readBoolean());
    }
}
