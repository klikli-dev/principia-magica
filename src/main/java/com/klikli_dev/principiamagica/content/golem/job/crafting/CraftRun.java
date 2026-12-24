// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.Optional;

/**
 * One run of a crafting golem: a batch of crafts of a workshop recipe, for a purpose. The stages are gather, craft and deliver, in that order.
 * <p>
 * The run carries its own copy of the recipe it makes. The copy is taken when the run starts, from the golem's own tablet or from the workshop's
 * shelves, so the run does not depend on the tablet staying where it was: a tablet taken off a shelf mid-run does not end it, while the golem's own
 * tablet taken or swapped does, see {@link com.klikli_dev.principiamagica.content.golem.entity.GolemEntity}.
 * <p>
 * The recipe is a {@link TabletRecipe} for a crafting run, which the golem crafts from its pouch, or a {@link MachineRecipe} for a machine run.
 * A saved crafting run keeps its {@code tablet} key; a machine run is saved under {@code machine}.
 * <p>
 * The run's claim on the stock is the results it still owes: the results of the crafts left plus the results held in the pouch, see
 * {@link #remaining}. Other golems of a shared storage count the claim as stock, so they do not craft the same items again.
 * <p>
 * Saved runs of PRINCIPIA-4 hold the result alone. They load with the result as the tablet's result and a blank pattern; the golem fixes the
 * pattern up from its own tablet when it loads, see {@link com.klikli_dev.principiamagica.content.golem.entity.GolemEntity}.
 *
 * @param stage   the stage the run is in
 * @param purpose what the crafted items are for, see {@link CraftPurpose}
 * @param recipe  the recipe the run makes: its result, and the tablet or machine form it is made from
 * @param crafts  how many crafts are left in the batch
 */
public record CraftRun(CraftStage stage, CraftPurpose purpose, WorkshopRecipe recipe, int crafts) {

    /**
     * The most crafts a saved run can have left. A batch is at most {@link CraftPlanning#BATCH_MAX}, the bound only guards decoding.
     */
    public static final int MAX_CRAFTS = 64;

    /**
     * The saved form: one of the two recipe forms, the other one absent.
     */
    private record Stored(CraftStage stage, CraftPurpose purpose, Optional<TabletRecipe> tablet, Optional<MachineRecipe> machine, int crafts) {
    }

    private static final Codec<Stored> STORED = RecordCodecBuilder.create(instance -> instance.group(
            CraftStage.CODEC.fieldOf("stage").forGetter(Stored::stage),
            CraftPurpose.CODEC.fieldOf("purpose").forGetter(Stored::purpose),
            TabletRecipe.CODEC.optionalFieldOf("tablet").forGetter(Stored::tablet),
            MachineRecipe.CODEC.optionalFieldOf("machine").forGetter(Stored::machine),
            Codec.intRange(0, MAX_CRAFTS).fieldOf("crafts").forGetter(Stored::crafts)
    ).apply(instance, Stored::new));

    private static final Codec<CraftRun> CURRENT = STORED.comapFlatMap(
            stored -> {
                if (stored.tablet().isPresent() == stored.machine().isPresent()) {
                    return DataResult.error(() -> "A craft run holds exactly one recipe, a tablet or a machine");
                }

                WorkshopRecipe recipe = stored.tablet().isPresent() ? stored.tablet().get() : stored.machine().get();
                if (recipe.result().isEmpty()) {
                    return DataResult.error(() -> "A craft run needs a recipe with a result");
                }
                return DataResult.success(new CraftRun(stored.stage(), stored.purpose(), recipe, stored.crafts()));
            },
            run -> new Stored(run.stage(), run.purpose(),
                    run.recipe() instanceof TabletRecipe tablet ? Optional.of(tablet) : Optional.empty(),
                    run.recipe() instanceof MachineRecipe machine ? Optional.of(machine) : Optional.empty(),
                    run.crafts()));

    /**
     * The PRINCIPIA-4 form, read only: the result of one craft, and no tablet.
     */
    private record Legacy(CraftStage stage, CraftPurpose purpose, ItemStack result, int crafts) {

        private static final Codec<Legacy> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                CraftStage.CODEC.fieldOf("stage").forGetter(Legacy::stage),
                CraftPurpose.CODEC.fieldOf("purpose").forGetter(Legacy::purpose),
                ItemStack.CODEC.validate(stack -> stack.isEmpty()
                                ? DataResult.error(() -> "A craft run needs a result")
                                : DataResult.success(stack))
                        .fieldOf("result").forGetter(Legacy::result),
                Codec.intRange(0, MAX_CRAFTS).fieldOf("crafts").forGetter(Legacy::crafts)
        ).apply(instance, Legacy::new));
    }

    /**
     * Writes the saved form. Reads the saved form, or the PRINCIPIA-4 form with the result alone.
     */
    public static final Codec<CraftRun> CODEC = CURRENT.withAlternative(Legacy.CODEC.xmap(
            legacy -> new CraftRun(legacy.stage(), legacy.purpose(), TabletRecipe.withResult(legacy.result()), legacy.crafts()),
            run -> new Legacy(run.stage(), run.purpose(), run.result(), run.crafts())));

    /**
     * The network form: a flag says which recipe form follows, then the form itself.
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftRun> STREAM_CODEC = StreamCodec.of(
            (buf, run) -> {
                CraftStage.STREAM_CODEC.encode(buf, run.stage());
                CraftPurpose.STREAM_CODEC.encode(buf, run.purpose());
                boolean machine = run.recipe() instanceof MachineRecipe;
                ByteBufCodecs.BOOL.encode(buf, machine);
                if (run.recipe() instanceof MachineRecipe recipe) {
                    MachineRecipe.STREAM_CODEC.encode(buf, recipe);
                } else if (run.recipe() instanceof TabletRecipe recipe) {
                    TabletRecipe.STREAM_CODEC.encode(buf, recipe);
                }
                ByteBufCodecs.VAR_INT.encode(buf, run.crafts());
            },
            buf -> {
                CraftStage stage = CraftStage.STREAM_CODEC.decode(buf);
                CraftPurpose purpose = CraftPurpose.STREAM_CODEC.decode(buf);
                WorkshopRecipe recipe = ByteBufCodecs.BOOL.decode(buf)
                        ? MachineRecipe.STREAM_CODEC.decode(buf)
                        : TabletRecipe.STREAM_CODEC.decode(buf);
                return new CraftRun(stage, purpose, recipe, ByteBufCodecs.VAR_INT.decode(buf));
            });

    public CraftRun {
        crafts = Math.max(0, Math.min(MAX_CRAFTS, crafts));
    }

    /**
     * @return the result of one craft: the recipe's result, a stack of at least one
     */
    public ItemStack result() {
        return this.recipe.result().copyWithCount(Math.max(1, this.recipe.result().getCount()));
    }

    /**
     * @return the tablet the run crafts from, if it is a crafting run. A machine run has no tablet.
     */
    public Optional<TabletRecipe> tablet() {
        return this.recipe instanceof TabletRecipe tablet ? Optional.of(tablet) : Optional.empty();
    }

    /**
     * The recipes compare by their values, see {@link TabletRecipe#equals} and {@link MachineRecipe#equals}: a record of stacks compares by identity
     * otherwise.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof CraftRun that
                && this.stage == that.stage
                && this.purpose.equals(that.purpose)
                && this.recipe.equals(that.recipe)
                && this.crafts == that.crafts;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.stage, this.purpose, this.recipe, this.crafts);
    }

    /**
     * @return the run in another stage
     */
    public CraftRun withStage(CraftStage newStage) {
        return new CraftRun(newStage, this.purpose, this.recipe, this.crafts);
    }

    /**
     * @return the run with another number of crafts left
     */
    public CraftRun withCrafts(int newCrafts) {
        return new CraftRun(this.stage, this.purpose, this.recipe, newCrafts);
    }

    /**
     * @return the run crafting from another tablet, used to fix up a PRINCIPIA-4 run
     */
    public CraftRun withTablet(TabletRecipe newTablet) {
        return new CraftRun(this.stage, this.purpose, newTablet, this.crafts);
    }

    /**
     * @return the results the run still owes: the results of the crafts left, plus the results of this kind held in the pouch
     */
    public int remaining(CraftPouch pouch) {
        return this.crafts * this.result().getCount() + pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, this.result()));
    }

    /**
     * @return the claim the run makes on the stock of its purpose, see {@link CraftClaim}
     */
    public CraftClaim claim(CraftPouch pouch) {
        return new CraftClaim(this.purpose, this.result(), this.remaining(pouch));
    }
}
