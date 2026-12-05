// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.spec;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * The spec of a golem: its material, its job and the imbuement of the axiom that gives the job.
 * <p>
 * The imbuement is only present while the golem has a job. It is the imbuement the axiom came with, so removing the axiom returns it
 * with the same potency and modifiers, see {@link Imbuement#of} for the default of an axiom without one.
 *
 * @param imbuement the imbuement of the job's axiom, empty if the golem has no job or its axiom has no imbuement
 */
public record GolemSpec(Holder<GolemMaterial> material, Optional<Holder<GolemJob>> job, Optional<Imbuement> imbuement) {

    public static final Codec<GolemSpec> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PrincipiaMagicaRegistries.GOLEM_MATERIAL.holderByNameCodec().fieldOf("material").forGetter(GolemSpec::material),
            PrincipiaMagicaRegistries.GOLEM_JOB.holderByNameCodec().optionalFieldOf("job").forGetter(GolemSpec::job),
            Imbuement.CODEC.optionalFieldOf("imbuement").forGetter(GolemSpec::imbuement)
    ).apply(instance, GolemSpec::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GolemSpec> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.holderRegistry(PrincipiaMagicaRegistries.Keys.GOLEM_MATERIAL), GolemSpec::material,
            ByteBufCodecs.optional(ByteBufCodecs.holderRegistry(PrincipiaMagicaRegistries.Keys.GOLEM_JOB)), GolemSpec::job,
            ByteBufCodecs.optional(Imbuement.STREAM_CODEC), GolemSpec::imbuement,
            GolemSpec::new
    );

    public static GolemSpec of(Holder<GolemMaterial> material) {
        return new GolemSpec(material, Optional.empty(), Optional.empty());
    }

    /**
     * @return this spec with the job, and the imbuement of its axiom if there is one
     */
    public GolemSpec withJob(Holder<GolemJob> job, @Nullable Imbuement imbuement) {
        return new GolemSpec(this.material, Optional.of(job), Optional.ofNullable(imbuement));
    }

    /**
     * @return this spec with the job and no imbuement, i.e. an axiom of potency one without modifiers
     */
    public GolemSpec withJob(Holder<GolemJob> job) {
        return this.withJob(job, null);
    }

    public GolemSpec withoutJob() {
        return new GolemSpec(this.material, Optional.empty(), Optional.empty());
    }

    /**
     * @return the imbuement the job's axiom counts with: its imbuement, or potency one without modifiers.
     */
    public Imbuement effectiveImbuement() {
        return Imbuement.of(this.imbuement.orElse(null));
    }
}
