// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuing;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.KaChargeable;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.RecipeSerializerRegistry;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Imbues an item in the Imbuing Trough. The libation must start with the core chain: the links after the core are the modifiers.
 * <p>
 * A {@link Cost.PerItem} recipe consumes a fixed amount of Ka per item. A {@link Cost.PerPotency} recipe turns the Ka into potency
 * levels and gives the result the {@link DataComponentRegistry#IMBUEMENT} component with its potency and modifiers.
 * <p>
 * The time is in ticks.
 *
 * @param input  the item to imbue.
 * @param core   the chain the libation must start with, matched link by link including the multiplicities.
 * @param result the item made from the input.
 * @param cost   the Ka the imbuing takes, see {@link Cost}.
 * @param time   the time of the imbuing in ticks.
 */
public record ImbuingRecipe(Ingredient input, Chain core, ItemStackTemplate result, Cost cost, int time) implements PrincipleRecipe<ImbuingInput> {

    public static final MapCodec<ImbuingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("input").forGetter(ImbuingRecipe::input),
            Chain.CODEC.fieldOf("core").forGetter(ImbuingRecipe::core),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(ImbuingRecipe::result),
            Cost.CODEC.fieldOf("cost").forGetter(ImbuingRecipe::cost),
            Codec.INT.fieldOf("time").forGetter(ImbuingRecipe::time)
    ).apply(instance, ImbuingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ImbuingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, ImbuingRecipe::input,
            Chain.STREAM_CODEC, ImbuingRecipe::core,
            ItemStackTemplate.STREAM_CODEC, ImbuingRecipe::result,
            Cost.STREAM_CODEC, ImbuingRecipe::cost,
            ByteBufCodecs.VAR_INT, ImbuingRecipe::time,
            ImbuingRecipe::new
    );

    /**
     * What an imbuing takes from the libation, and the imbuement or charges added to the result.
     *
     * @param consumedKa   the Ka removed from the libation.
     * @param imbuement    the imbuement of the result, null for per-item and per-charge recipes.
     * @param addedCharges the charges added to a {@link KaChargeable} item, zero otherwise.
     */
    public record Plan(int consumedKa, @Nullable Imbuement imbuement, int addedCharges) {
        public Plan(int consumedKa, @Nullable Imbuement imbuement) {
            this(consumedKa, imbuement, 0);
        }
    }

    /**
     * @return the outcome of imbuing the libation without an item context.
     */
    public Outcome<Plan> plan(Libation libation) {
        return this.plan(ItemStack.EMPTY, libation);
    }

    /**
     * @return the outcome of imbuing the input item with the libation: the plan, or the reason it cannot be imbued.
     */
    public Outcome<Plan> plan(ItemStack input, Libation libation) {
        if (this.cost instanceof Cost.PerCharge perCharge) {
            if (!libation.chain().equals(this.core)) {
                return new Outcome.Blocked<Plan>(Outcome.Reason.WRONG_CHAIN);
            }
            if (!(input.getItem() instanceof KaChargeable chargeable)) {
                return new Outcome.Blocked<Plan>(Outcome.Reason.NO_RECIPE);
            }
            int missing = chargeable.getMaxCharges(input) - chargeable.getCharges(input);
            if (missing <= 0) {
                return new Outcome.Blocked<Plan>(Outcome.Reason.OUTPUT_FULL);
            }
            int added = Math.min(missing, libation.ka() / perCharge.kaPerCharge());
            if (added < 1) {
                return new Outcome.Blocked<Plan>(Outcome.Reason.NOT_ENOUGH_KA);
            }
            return new Outcome.Ok<Plan>(new Plan(added * perCharge.kaPerCharge(), null, added));
        }

        Optional<List<Link>> modifiers = Imbuing.startsWithCore(libation.chain(), this.core);
        if (modifiers.isEmpty()) {
            return new Outcome.Blocked<Plan>(Outcome.Reason.NO_MATCHING_CORE);
        }
        return switch (this.cost) {
            case Cost.PerItem perItem -> libation.ka() < perItem.ka()
                    ? new Outcome.Blocked<Plan>(Outcome.Reason.NOT_ENOUGH_KA)
                    : new Outcome.Ok<Plan>(new Plan(perItem.ka(), null));
            case Cost.PerPotency perPotency -> {
                int maxPotency = Math.min(perPotency.maxPotency(), Imbuing.T1_MAX_POTENCY);
                int potency = Imbuing.potency(libation.ka(), perPotency.kaPerLevel(), maxPotency);
                yield potency < 1
                        ? new Outcome.Blocked<Plan>(Outcome.Reason.NOT_ENOUGH_KA)
                        : new Outcome.Ok<Plan>(new Plan(potency * perPotency.kaPerLevel(), new Imbuement(potency, modifiers.get())));
            }
            case Cost.PerCharge ignored -> throw new IllegalStateException("Handled above");
        };
    }

    /**
     * @return true if the item is taken by the input of this recipe, regardless of the libation.
     */
    public boolean acceptsItem(ItemStack stack) {
        if (!this.input.test(stack)) {
            return false;
        }
        if (this.cost instanceof Cost.PerCharge && stack.getItem() instanceof KaChargeable chargeable) {
            return chargeable.getCharges(stack) < chargeable.getMaxCharges(stack);
        }
        return true;
    }

    @Override
    public boolean matches(ImbuingInput input, Level level) {
        if (!this.acceptsItem(input.item())) {
            return false;
        }
        if (this.cost instanceof Cost.PerCharge) {
            return input.libation().chain().equals(this.core);
        }
        return Imbuing.startsWithCore(input.libation().chain(), this.core).isPresent();
    }

    /**
     * The result, with the imbuement of the potency and modifiers for per-potency recipes, or updated charges for per-charge recipes.
     */
    @Override
    public ItemStack assemble(ImbuingInput input) {
        if (this.cost instanceof Cost.PerCharge && input.item().getItem() instanceof KaChargeable chargeable) {
            if (this.plan(input.item(), input.libation()) instanceof Outcome.Ok<Plan> ok && ok.value().addedCharges() > 0) {
                return chargeable.withCharges(input.item(), chargeable.getCharges(input.item()) + ok.value().addedCharges());
            }
            return ItemStack.EMPTY;
        }
        ItemStack stack = this.result.create();
        if (this.plan(input.item(), input.libation()) instanceof Outcome.Ok<Plan> ok && ok.value().imbuement() != null) {
            stack.set(DataComponentRegistry.IMBUEMENT.get(), ok.value().imbuement());
        }
        return stack;
    }

    @Override
    public RecipeSerializer<? extends Recipe<ImbuingInput>> getSerializer() {
        return RecipeSerializerRegistry.IMBUING.get();
    }

    @Override
    public RecipeType<? extends Recipe<ImbuingInput>> getType() {
        return RecipeTypeRegistry.IMBUING.get();
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(this.input);
    }

    /**
     * The Ka an imbuing takes. Per item: a fixed amount per item. Per potency: a fixed amount per potency level, up to a maximum.
     */
    public sealed interface Cost {

        /**
         * @param ka the Ka that one item takes.
         */
        record PerItem(int ka) implements Cost {
        }

        /**
         * @param kaPerLevel the Ka that one potency level takes.
         * @param maxPotency the highest potency the recipe gives, capped at {@link Imbuing#T1_MAX_POTENCY} at T1.
         */
        record PerPotency(int kaPerLevel, int maxPotency) implements Cost {
        }

        /**
         * @param kaPerCharge the Ka that one restored charge takes.
         */
        record PerCharge(int kaPerCharge) implements Cost {
        }

        /**
         * The flat form of a cost, the type decides which of the amounts are used.
         */
        record Raw(String type, int ka, int kaPerLevel, int maxPotency, int kaPerCharge) {
        }

        Codec<Raw> RAW_CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("type").forGetter(Raw::type),
                Codec.INT.optionalFieldOf("ka", 0).forGetter(Raw::ka),
                Codec.INT.optionalFieldOf("ka_per_level", 0).forGetter(Raw::kaPerLevel),
                Codec.INT.optionalFieldOf("max_potency", 0).forGetter(Raw::maxPotency),
                Codec.INT.optionalFieldOf("ka_per_charge", 0).forGetter(Raw::kaPerCharge)
        ).apply(instance, Raw::new));

        /**
         * Reads {@code {"type": "per_item", "ka": 50}}, {@code {"type": "per_potency", ...}}, or {@code {"type": "per_charge", "ka_per_charge": 50}}.
         */
        Codec<Cost> CODEC = RAW_CODEC.comapFlatMap(Cost::fromRaw, Cost::toRaw);

        StreamCodec<RegistryFriendlyByteBuf, Raw> RAW_STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Raw::type,
                ByteBufCodecs.VAR_INT, Raw::ka,
                ByteBufCodecs.VAR_INT, Raw::kaPerLevel,
                ByteBufCodecs.VAR_INT, Raw::maxPotency,
                ByteBufCodecs.VAR_INT, Raw::kaPerCharge,
                Raw::new
        );

        StreamCodec<RegistryFriendlyByteBuf, Cost> STREAM_CODEC = RAW_STREAM_CODEC.map(
                raw -> fromRaw(raw).getOrThrow(),
                Cost::toRaw
        );

        private static DataResult<Cost> fromRaw(Raw raw) {
            return switch (raw.type()) {
                case "per_item" -> raw.ka() > 0
                        ? DataResult.success(new PerItem(raw.ka()))
                        : DataResult.error(() -> "per_item cost needs a positive ka");
                case "per_potency" -> raw.kaPerLevel() > 0 && raw.maxPotency() > 0
                        ? DataResult.success(new PerPotency(raw.kaPerLevel(), raw.maxPotency()))
                        : DataResult.error(() -> "per_potency cost needs a positive ka_per_level and max_potency");
                case "per_charge" -> raw.kaPerCharge() > 0
                        ? DataResult.success(new PerCharge(raw.kaPerCharge()))
                        : DataResult.error(() -> "per_charge cost needs a positive ka_per_charge");
                default -> DataResult.error(() -> "Unknown cost type " + raw.type() + ", expected per_item, per_potency or per_charge");
            };
        }

        private static Raw toRaw(Cost cost) {
            return switch (cost) {
                case PerItem perItem -> new Raw("per_item", perItem.ka(), 0, 0, 0);
                case PerPotency perPotency -> new Raw("per_potency", 0, perPotency.kaPerLevel(), perPotency.maxPotency(), 0);
                case PerCharge perCharge -> new Raw("per_charge", 0, 0, 0, perCharge.kaPerCharge());
            };
        }
    }
}
