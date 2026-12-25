// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The items of an order to the player, kept in the workshop's saved data until the player has them. The record owns the items: a golem carries them
 * only while it is in the middle of a step, and the player holds them only once they are in the player's inventory. So each item is in exactly one
 * place at any time.
 * <p>
 * A record is for one player and one workshop. While an order to the player is being collected, its items sit in a record of their own, named by the
 * order. When the order is complete, its record is joined into the player's record that waits for pickup, see {@link DeliveryRecords#collected}.
 * A record leaves when it is empty, not when one of its items is taken.
 *
 * @param id      the id of the record
 * @param workshop the workshop whose golems made the items
 * @param player  the player the items are for
 * @param stacks  the items, one stack per slot of the record: at most {@link #MAX_STACKS} stacks, none of them empty
 * @param stage   where the items are, see {@link Stage}
 * @param courier the golem carrying the items, while they are on the way
 * @param created the game time the record was started
 * @param order   the order whose items are being collected into the record; empty once the record is complete
 */
public record DeliveryRecord(UUID id, UUID workshop, UUID player, List<ItemStack> stacks, Stage stage, Optional<UUID> courier, long created,
                             Optional<UUID> order) {

    /**
     * The most stacks one record holds. Bounds the saved form; a record that is full takes no more items until the player takes some.
     */
    public static final int MAX_STACKS = 64;

    /**
     * Where the items of a record are. Appended only: the names are saved.
     */
    public enum Stage implements StringRepresentable {
        /** The items are being made or fetched, and they wait in the record until the player is ready for them. */
        COLLECTING,
        /** A courier golem carries the items to the player. */
        ON_THE_WAY,
        /** The items wait in the workshop's pickup chest or in the record for the player to take them. */
        WAITING_PICKUP;

        public static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<DeliveryRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(DeliveryRecord::id),
            UUIDUtil.CODEC.fieldOf("workshop").forGetter(DeliveryRecord::workshop),
            UUIDUtil.CODEC.fieldOf("player").forGetter(DeliveryRecord::player),
            LenientLists.of(ItemStack.CODEC, "delivered stack")
                    .validate(stacks -> stacks.size() > MAX_STACKS ? DataResult.error(() -> "Too many stacks") : DataResult.success(stacks))
                    .optionalFieldOf("stacks", List.of()).forGetter(DeliveryRecord::stacks),
            Stage.CODEC.optionalFieldOf("stage", Stage.COLLECTING).forGetter(DeliveryRecord::stage),
            UUIDUtil.CODEC.optionalFieldOf("courier").forGetter(DeliveryRecord::courier),
            Codec.LONG.optionalFieldOf("created", 0L).forGetter(DeliveryRecord::created),
            UUIDUtil.CODEC.optionalFieldOf("order").forGetter(DeliveryRecord::order)
    ).apply(instance, DeliveryRecord::new));

    public DeliveryRecord {
        stacks = List.copyOf(stacks == null ? List.of() : stacks.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList());
        stage = stage == null ? Stage.COLLECTING : stage;
        courier = courier == null ? Optional.empty() : courier;
        order = order == null ? Optional.empty() : order;
    }

    /**
     * Stacks compare by their item and components, see {@link ItemStack#isSameItemSameComponents}, as {@link Order} does: a stack that was saved and loaded
     * is the same stack, whatever the component map of its loaded form looks like.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof DeliveryRecord that
                && this.id.equals(that.id)
                && this.workshop.equals(that.workshop)
                && this.player.equals(that.player)
                && sameStacks(this.stacks, that.stacks)
                && this.stage == that.stage
                && this.courier.equals(that.courier)
                && this.created == that.created
                && this.order.equals(that.order);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id, this.workshop, this.player, this.stacks.stream().map(ItemStack::getItem).toList(), this.stage, this.courier,
                this.created, this.order);
    }

    private static boolean sameStacks(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) {
            return false;
        }

        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).getCount() != b.get(i).getCount() || !ItemStack.isSameItemSameComponents(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return how many items the record holds, all stacks together
     */
    public int count() {
        return this.stacks.stream().mapToInt(ItemStack::getCount).sum();
    }

    /**
     * @return the record with the stacks replaced, the rest kept
     */
    public DeliveryRecord withStacks(List<ItemStack> newStacks) {
        return new DeliveryRecord(this.id, this.workshop, this.player, newStacks, this.stage, this.courier, this.created, this.order);
    }

    /**
     * @return the record once its order is complete: no order is collected into it any more, and it is in the given stage
     */
    public DeliveryRecord complete(Stage next) {
        return new DeliveryRecord(this.id, this.workshop, this.player, this.stacks, next, this.courier, this.created, Optional.empty());
    }

    /**
     * @return the complete record on its way: the golem carries it to the player, and the items stay in the record
     */
    public DeliveryRecord onTheWay(UUID golem) {
        return new DeliveryRecord(this.id, this.workshop, this.player, this.stacks, Stage.ON_THE_WAY, Optional.of(golem), this.created, this.order);
    }

    /**
     * @return the record back to waiting for pickup, with no courier: the items stay in it
     */
    public DeliveryRecord released() {
        return new DeliveryRecord(this.id, this.workshop, this.player, this.stacks, Stage.WAITING_PICKUP, Optional.empty(), this.created, this.order);
    }
}
