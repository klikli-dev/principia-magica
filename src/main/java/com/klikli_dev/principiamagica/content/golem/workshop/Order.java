// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * An order for a number of one item, placed on a workshop's board. The golems of the workshop craft it and deliver it to the target container.
 * <p>
 * The amount is always a whole number of crafts of the item's recipe, see {@link Workshop} for how it is rounded. The delivered count only grows
 * when the crafted items go into the target, so every item of the order is counted once.
 *
 * @param id        the id of the order, unique within the workshop
 * @param result    the item, a stack of one
 * @param amount    how many items the order asks for
 * @param delivered how many of them went into the target so far
 * @param target    the canonical position of the container the items go to; empty for the place the storage rules choose, and for an order to the player
 * @param placedBy  the player who placed the order, if known
 * @param created   the game time the order was placed
 * @param toPlayer  whether the items go to the player who placed the order, in a delivery record, instead of a container. Only a player can choose it,
 *                  so it is never set without {@code placedBy}, and it never has a {@code target}
 */
public record Order(UUID id, ItemStack result, int amount, int delivered, Optional<BlockPos> target, Optional<UUID> placedBy, long created,
                    boolean toPlayer) {

    /**
     * The largest amount an order asks for. Bounds the saved form.
     */
    public static final int MAX_AMOUNT = 4096;

    public static final Codec<Order> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Order::id),
            ItemStack.CODEC.validate(stack -> stack.isEmpty()
                            ? DataResult.error(() -> "An order needs an item")
                            : DataResult.success(stack))
                    .fieldOf("result").forGetter(Order::result),
            Codec.intRange(1, MAX_AMOUNT).fieldOf("amount").forGetter(Order::amount),
            Codec.intRange(0, MAX_AMOUNT).optionalFieldOf("delivered", 0).forGetter(Order::delivered),
            BlockPos.CODEC.optionalFieldOf("target").forGetter(Order::target),
            UUIDUtil.CODEC.optionalFieldOf("placed_by").forGetter(Order::placedBy),
            Codec.LONG.optionalFieldOf("created", 0L).forGetter(Order::created),
            Codec.BOOL.optionalFieldOf("to_player", false).forGetter(Order::toPlayer)
    ).apply(instance, Order::new));

    /**
     * An order to a container, or to the player when {@code toPlayer} is false: the form before the destination kind existed.
     */
    public Order(UUID id, ItemStack result, int amount, int delivered, Optional<BlockPos> target, Optional<UUID> placedBy, long created) {
        this(id, result, amount, delivered, target, placedBy, created, false);
    }

    public Order {
        result = result.copyWithCount(1);
        amount = Math.max(1, Math.min(MAX_AMOUNT, amount));
        delivered = Math.max(0, Math.min(amount, delivered));
        target = target == null ? Optional.empty() : target;
        placedBy = placedBy == null ? Optional.empty() : placedBy;
        // An order to the player needs the player, and names no container: both are kept only together with the flag
        toPlayer = toPlayer && placedBy.isPresent();
        if (toPlayer) {
            target = Optional.empty();
        }
    }

    /**
     * Stacks compare by their item and components, see {@link ItemStack#matches}, so an order compares by value.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof Order that
                && this.id.equals(that.id)
                && ItemStack.isSameItemSameComponents(this.result, that.result)
                && this.amount == that.amount
                && this.delivered == that.delivered
                && this.target.equals(that.target)
                && this.placedBy.equals(that.placedBy)
                && this.created == that.created
                && this.toPlayer == that.toPlayer;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id, this.result.getItem(), this.amount, this.delivered, this.target, this.placedBy, this.created, this.toPlayer);
    }

    /**
     * @return how many items the order still needs, counting the delivered ones as done
     */
    public int remaining() {
        return this.amount - this.delivered;
    }

    /**
     * @return true once every item of the order went into the target
     */
    public boolean finished() {
        return this.delivered >= this.amount;
    }

    /**
     * @return the order with {@code count} more items delivered, never more than the amount
     */
    public Order withDelivered(int count) {
        return new Order(this.id, this.result, this.amount, Math.min(this.amount, this.delivered + Math.max(0, count)), this.target, this.placedBy,
                this.created, this.toPlayer);
    }
}
