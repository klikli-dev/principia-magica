// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A production: the saved plan of an order that the golems cannot make in one step. Its raw items are taken from the storage of its workshop into the
 * silos of the workshop, which are owned by the order until the production ends. The items the production still has to collect are the raw items of
 * its plan minus {@link #collected}; while it collects, those are reserved in the storage, see {@link Productions}.
 * <p>
 * At most one production exists per order. A production is saved with the workshop's data, and a saved production that does not keep its rules is
 * dropped alone when the save loads.
 *
 * @param order     the order the production makes the items of
 * @param workshop  the workshop of the order
 * @param storage   the shared storage of the workshop, which holds the raw items
 * @param plan      the complete plan, see {@link ProductionPlan}
 * @param stage     where the production is, see {@link Stage}
 * @param silos     the silos the production owns, at their lower positions
 * @param collected how many of each raw item of the plan the production has collected into its silos, never above the plan's raw count
 * @param carried   what each golem carries for the production, by golem: the items are out of the storage and not yet in a silo. Collected and carried
 *                  together never pass the plan's raw count of an item, see {@link #problem()}
 */
public record Production(UUID order, UUID workshop, UUID storage, ProductionPlan plan, Stage stage, List<BlockPos> silos, List<Amount> collected,
                         List<Carry> carried) {

    /**
     * The most silos one production owns. Bounds the saved form.
     */
    public static final int MAX_SILOS = 64;

    /**
     * The most golems that carry items for one production at once. Bounds the saved form.
     */
    public static final int MAX_CARRIES = 64;

    /**
     * Where a production is. Appended only: the names are saved.
     */
    public enum Stage implements StringRepresentable {
        /** The golems collect the raw items from the storage into the silos. The items are reserved in the storage while the stage lasts. */
        COLLECTING,
        /** The golems craft the steps from the silos, see the crafting slice. */
        CRAFTING,
        /** The production ends, and its silos still hold items the golems give back to the storage. */
        RETURNING;

        public static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<Production> CODEC = RecordCodecBuilder.<Production>create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("order").forGetter(Production::order),
            UUIDUtil.CODEC.fieldOf("workshop").forGetter(Production::workshop),
            UUIDUtil.CODEC.fieldOf("storage").forGetter(Production::storage),
            ProductionPlan.CODEC.fieldOf("plan").forGetter(Production::plan),
            Stage.CODEC.fieldOf("stage").forGetter(Production::stage),
            ProductionCodecs.bounded(BlockPos.CODEC, MAX_SILOS).fieldOf("silos").forGetter(Production::silos),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("collected").forGetter(Production::collected),
            ProductionCodecs.bounded(Carry.CODEC, MAX_CARRIES).optionalFieldOf("carried", List.of()).forGetter(Production::carried)
    ).apply(instance, Production::new)).comapFlatMap(
            production -> {
                Optional<String> problem = production.problem();
                return problem.isPresent() ? DataResult.error(problem::get) : DataResult.success(production);
            },
            production -> production);

    /**
     * A production saved before the carried items: none is carried.
     */
    public Production(UUID order, UUID workshop, UUID storage, ProductionPlan plan, Stage stage, List<BlockPos> silos, List<Amount> collected) {
        this(order, workshop, storage, plan, stage, silos, collected, List.of());
    }

    public Production {
        stage = stage == null ? Stage.COLLECTING : stage;
        silos = List.copyOf(silos == null ? List.of() : silos);
        collected = List.copyOf(collected == null ? List.of() : collected);
        carried = List.copyOf(carried == null ? List.of() : carried);
    }

    /**
     * @return what is wrong with the production, or empty if it keeps its rules: a complete plan of at least one item, silos named once, and collected
     * items that the plan takes, never more than the plan takes of each item
     */
    public Optional<String> problem() {
        if (this.plan == null || this.plan.outcome() != ProductionPlan.Outcome.COMPLETE || this.plan.amount() < 1) {
            return Optional.of("a production has a complete plan of at least one item");
        }
        if (this.plan.problem().isPresent()) {
            return Optional.of("a production has a plan that does not hold: " + this.plan.problem().get());
        }
        for (int index = 0; index < this.plan.raw().size(); index++) {
            for (int other = index + 1; other < this.plan.raw().size(); other++) {
                if (ItemStack.isSameItemSameComponents(this.plan.raw().get(index).item(), this.plan.raw().get(other).item())) {
                    return Optional.of("a production's plan takes an item in two entries");
                }
            }
        }
        Set<BlockPos> distinct = new HashSet<>(this.silos);
        if (distinct.size() != this.silos.size()) {
            return Optional.of("a production names a silo twice");
        }
        for (Amount made : this.collected) {
            if (made.count() < 1) {
                return Optional.of("a production collected no items of a kind");
            }
            if (this.collectedOf(made.item()) > this.rawOf(made.item())) {
                return Optional.of("a production collected more than its plan takes");
            }
        }
        Set<UUID> golems = new HashSet<>();
        for (Carry carry : this.carried) {
            if (carry.count() < 1) {
                return Optional.of("a production carries no items of a kind");
            }
            if (!golems.add(carry.golem())) {
                return Optional.of("a production carries for one golem twice");
            }
            if (this.collectedOf(carry.item()) + this.carriedOf(carry.item()) > this.rawOf(carry.item())) {
                return Optional.of("a production carries and collects more than its plan takes");
            }
        }
        return Optional.empty();
    }

    /**
     * @return how many of the kind the golems carry for the production, over all golems
     */
    public int carriedOf(ItemStack kind) {
        int total = 0;
        for (Carry carry : this.carried) {
            if (ItemStack.isSameItemSameComponents(carry.item(), kind)) {
                total += carry.count();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the plan takes from the storage in all
     */
    public int rawOf(ItemStack kind) {
        int total = 0;
        for (Amount raw : this.plan.raw()) {
            if (ItemStack.isSameItemSameComponents(raw.item(), kind)) {
                total += raw.count();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the production has collected so far
     */
    public int collectedOf(ItemStack kind) {
        int total = 0;
        for (Amount made : this.collected) {
            if (ItemStack.isSameItemSameComponents(made.item(), kind)) {
                total += made.count();
            }
        }
        return total;
    }

    /**
     * @return how many raw items the production still has to collect, all kinds together
     */
    public int outstandingCount() {
        int total = 0;
        for (Amount raw : this.plan.raw()) {
            total += Math.max(0, raw.count() - this.collectedOf(raw.item()));
        }
        return total;
    }

    /**
     * @return the production with the collected items replaced
     */
    public Production withCollected(List<Amount> newCollected) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.silos, newCollected, this.carried);
    }

    /**
     * @return the production in another stage
     */
    public Production withStage(Stage newStage) {
        return new Production(this.order, this.workshop, this.storage, this.plan, newStage, this.silos, this.collected, this.carried);
    }

    /**
     * @return the production with its silos replaced
     */
    public Production withSilos(List<BlockPos> newSilos) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, newSilos, this.collected, this.carried);
    }

    /**
     * @return the production with what the golems carry replaced
     */
    public Production withCarried(List<Carry> newCarried) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.silos, this.collected, newCarried);
    }
}
