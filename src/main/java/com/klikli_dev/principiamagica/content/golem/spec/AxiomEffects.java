// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.spec;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.AttributeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.function.BiConsumer;

/**
 * What the axiom of a golem does, from its imbuement. The strength of a primal principle is the number of its units in the modifiers: a
 * link adds its multiplicity to its primal, a compound link adds its multiplicity to each of its two component primals, and an exalted
 * link adds it to every primal its components reach.
 * <p>
 * Potency raises work speed. The primals do:
 * <ul>
 *     <li>Silt: endurance, {@link #SILT_HEALTH} max health per strength.</li>
 *     <li>Gleam: speed, {@link #GLEAM_SPEED} movement and work speed per strength.</li>
 *     <li>Sap: yield, {@link #SAP_CHANCE} chance per strength to duplicate the main drop of a harvested block.</li>
 *     <li>Ash: reach, {@link #ASH_REACH} blocks of interaction reach per strength.</li>
 * </ul>
 * The attribute effects are transient modifiers with a stable id per source, see {@link GolemSpecModifiers}.
 */
public final class AxiomEffects {

    /**
     * Work speed per potency level above one.
     */
    public static final double POTENCY_WORK_SPEED = 0.15;
    public static final double SILT_HEALTH = 2.0;
    public static final double GLEAM_SPEED = 0.10;
    public static final double GLEAM_WORK_SPEED = 0.10;
    public static final double SAP_CHANCE = 0.15;
    public static final double ASH_REACH = 0.5;

    public static final ResourceKey<Principle> SILT = PrincipleRegistry.SILT.getKey();
    public static final ResourceKey<Principle> GLEAM = PrincipleRegistry.GLEAM.getKey();
    public static final ResourceKey<Principle> SAP = PrincipleRegistry.SAP.getKey();
    public static final ResourceKey<Principle> ASH = PrincipleRegistry.ASH.getKey();

    private AxiomEffects() {
    }

    /**
     * @return how many units of the primal the principle contains: 1 for the primal itself, the sum over the components for a compound or exalted principle, 0 if the principle does not contain it
     */
    public static int primalShare(Holder<Principle> principle, ResourceKey<Principle> primal) {
        if (principle.is(primal)) {
            return 1;
        }

        int share = 0;
        for (Holder<Principle> component : principle.value().components()) {
            share += primalShare(component, primal);
        }
        return share;
    }

    /**
     * @return the strength of the primal in the modifiers of the imbuement
     */
    public static int strength(Imbuement imbuement, ResourceKey<Principle> primal) {
        int strength = 0;
        for (Link link : imbuement.modifiers()) {
            strength += link.multiplicity() * primalShare(link.principle(), primal);
        }
        return strength;
    }

    /**
     * @return the strength of the primal in the axiom of the spec, 0 if the spec has no axiom
     */
    public static int strength(GolemSpec spec, ResourceKey<Principle> primal) {
        return strength(spec.effectiveImbuement(), primal);
    }

    /**
     * @return the chance per harvested block that the main drop is duplicated, capped at 100%
     */
    public static double sapChance(GolemSpec spec) {
        return Math.min(1.0, SAP_CHANCE * strength(spec, SAP));
    }

    /**
     * @return how many blocks the golem's interaction reach grows by. Added to both the horizontal and vertical reach.
     */
    public static double ashReach(GolemSpec spec) {
        return ASH_REACH * strength(spec, ASH);
    }

    /**
     * Adds the attribute effects of the spec's axiom to the consumer. Zero effects are not added.
     */
    public static void collectModifiers(GolemSpec spec, BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        Imbuement imbuement = spec.effectiveImbuement();
        int silt = strength(imbuement, SILT);
        int gleam = strength(imbuement, GLEAM);

        add(consumer, AttributeRegistry.GOLEM_WORK_SPEED, "axiom/potency", POTENCY_WORK_SPEED * (imbuement.potency() - 1),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        add(consumer, Attributes.MAX_HEALTH, "axiom/silt", SILT_HEALTH * silt, AttributeModifier.Operation.ADD_VALUE);
        add(consumer, Attributes.MOVEMENT_SPEED, "axiom/gleam_speed", GLEAM_SPEED * gleam, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        add(consumer, AttributeRegistry.GOLEM_WORK_SPEED, "axiom/gleam_work_speed", GLEAM_WORK_SPEED * gleam,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void add(BiConsumer<Holder<Attribute>, AttributeModifier> consumer, Holder<Attribute> attribute, String path, double amount,
                            AttributeModifier.Operation operation) {
        if (amount != 0.0) {
            consumer.accept(attribute, new AttributeModifier(PrincipiaMagica.loc(path), amount, operation));
        }
    }
}
