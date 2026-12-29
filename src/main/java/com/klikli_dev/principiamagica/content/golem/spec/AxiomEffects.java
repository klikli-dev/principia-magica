// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.spec;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.golem.job.SapEffect;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.AttributeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

/**
 * What the axiom of a golem does, from its imbuement. The strength of a primal principle is the number of its units in the extra principles: a
 * link adds its multiplicity to its primal, a compound link adds its multiplicity to each of its two component primals, and an exalted
 * link adds it to every primal its components reach.
 * <p>
 * The primals do:
 * <ul>
 *     <li>Silt: endurance, {@link #SILT_HEALTH} max health per strength.</li>
 *     <li>Gleam: speed, {@link #GLEAM_SPEED} movement and work speed per strength.</li>
 *     <li>Sap: yield, {@link #SAP_CHANCE} chance per strength to duplicate the main drop of a harvested block.</li>
 *     <li>Ash: reach, {@link #ASH_REACH} blocks of interaction reach per strength.</li>
 * </ul>
 * The attribute effects are transient modifiers with a stable id per source, see {@link GolemSpecModifiers}.
 */
public final class AxiomEffects {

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
        return ImbuementStrength.primalShare(principle, primal);
    }

    /**
     * @return the strength of the primal in the extra principles of the imbuement
     */
    public static int strength(Imbuement imbuement, ResourceKey<Principle> primal) {
        return ImbuementStrength.strength(imbuement, primal);
    }

    /**
     * @return the strength of the primal in the axiom of the spec, 0 if the spec has no axiom
     */
    public static int strength(GolemSpec spec, ResourceKey<Principle> primal) {
        return strength(spec.effectiveImbuement(), primal);
    }

    /**
     * The extra carried stacks per strength of Sap, for jobs whose Sap carries, see {@link SapEffect#CARRY_STACKS}.
     */
    public static final int CARRY_STACKS_PER_SAP = 1;

    /**
     * @return what the Sap of the spec's job does, see {@link SapEffect}. Without a job, Sap duplicates drops.
     */
    public static SapEffect sapEffect(GolemSpec spec) {
        return spec.job().map(job -> job.value().sapEffect()).orElse(SapEffect.DUPLICATE_DROPS);
    }

    /**
     * @return the chance per harvested block that the main drop is duplicated, capped at 100%. Zero for a job whose Sap carries.
     */
    public static double sapChance(GolemSpec spec) {
        if (sapEffect(spec) != SapEffect.DUPLICATE_DROPS) {
            return 0.0;
        }

        return Math.min(1.0, SAP_CHANCE * strength(spec, SAP));
    }

    /**
     * @return how many extra item stacks the golem carries beyond its hand and back, for a job whose Sap carries. Zero otherwise.
     */
    public static int extraCarrySlots(GolemSpec spec) {
        if (sapEffect(spec) != SapEffect.CARRY_STACKS) {
            return 0;
        }

        return CARRY_STACKS_PER_SAP * strength(spec, SAP);
    }

    /**
     * @return how many blocks the golem's interaction reach grows by. Added to both the horizontal and vertical reach.
     */
    public static double ashReach(GolemSpec spec) {
        return ASH_REACH * strength(spec, ASH);
    }

    /**
     * The lines of an axiom's tooltip, shaped like the other imbued variants: the extra principles header of the imbuement,
     * then one gray effect line per primal present, at that primal's total strength in the imbuement, e.g.
     * {@code Extra principles: Gleam²} followed by {@code Gleam² — +20% movement speed, +20% work speed}.
     * The Sap line describes the job's meaning of Sap, see {@link SapEffect}.
     */
    public static List<Component> tooltip(Imbuement imbuement, SapEffect sapEffect) {
        List<Component> lines = new ArrayList<>(imbuement.tooltip());

        int silt = strength(imbuement, SILT);
        if (silt > 0) {
            lines.add(effectLine(PrincipleRegistry.SILT, silt,
                    Component.translatable("tooltip.principiamagica.axiom.effect.silt", number(SILT_HEALTH * silt))));
        }

        int gleam = strength(imbuement, GLEAM);
        if (gleam > 0) {
            lines.add(effectLine(PrincipleRegistry.GLEAM, gleam,
                    Component.translatable("tooltip.principiamagica.axiom.effect.gleam", number(GLEAM_SPEED * 100 * gleam), number(GLEAM_WORK_SPEED * 100 * gleam))));
        }

        int sap = strength(imbuement, SAP);
        if (sap > 0) {
            lines.add(effectLine(PrincipleRegistry.SAP, sap, sapText(sap, sapEffect)));
        }

        int ash = strength(imbuement, ASH);
        if (ash > 0) {
            lines.add(effectLine(PrincipleRegistry.ASH, ash,
                    Component.translatable("tooltip.principiamagica.axiom.effect.ash", number(ASH_REACH * ash))));
        }

        return lines;
    }

    /**
     * @return the Sap effect text for the job's meaning of Sap: the drop chance, or the extra carried stacks
     */
    private static Component sapText(int sap, SapEffect sapEffect) {
        return switch (sapEffect) {
            case DUPLICATE_DROPS -> Component.translatable("tooltip.principiamagica.axiom.effect.sap", number(Math.min(100.0, SAP_CHANCE * 100 * sap)));
            case CARRY_STACKS -> Component.translatable("tooltip.principiamagica.axiom.effect.sap_carry", number(CARRY_STACKS_PER_SAP * sap));
            case NONE -> Component.translatable("tooltip.principiamagica.axiom.effect.sap_none");
        };
    }

    private static Component effectLine(Holder<Principle> primal, int strength, Component effect) {
        Component heading = Chain.of(new Link(primal, strength)).text();
        return Component.translatable("tooltip.principiamagica.axiom.effect", heading, effect).withStyle(ChatFormatting.GRAY);
    }

    /**
     * @return the value without a fraction if it has none, otherwise with one decimal, e.g. {@code 4} or {@code 1.5}
     */
    static String number(double value) {
        long whole = Math.round(value);
        if (Math.abs(value - whole) < 1.0E-9) {
            return Long.toString(whole);
        }

        return String.format(Locale.ROOT, "%.1f", value);
    }

    /**
     * Adds the attribute effects of the spec's axiom to the consumer. Zero effects are not added.
     */
    public static void collectModifiers(GolemSpec spec, BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        Imbuement imbuement = spec.effectiveImbuement();
        int silt = strength(imbuement, SILT);
        int gleam = strength(imbuement, GLEAM);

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
