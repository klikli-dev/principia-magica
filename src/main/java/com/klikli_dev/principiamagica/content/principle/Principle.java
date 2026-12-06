// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle;

import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Optional;

/**
 * A magical essence. Principles are not items: they are released by washing items and accumulate in libations.
 * <p>
 * Primal principles have no components. Compound principles are formed from exactly two components by a union, see
 * {@link Principles}. Exalted principles are the rarest, they are not produced by unions.
 * <p>
 * The {@link #weight()} of a principle is how much it contributes to the weight of a chain of principles.
 *
 * @param color      RGB color (0xRRGGBB) used for tooltips and liquid tinting.
 * @param grade      the grade of the principle, see {@link Grade}.
 * @param weight     the weight of one unit of this principle in a chain (primal 1, compound 2, exalted 2 or 3).
 * @param components empty for primal principles, two entries for compound and exalted principles.
 * @param opposite   the opposed principle, if any. Opposed principles do not combine when they meet in a chain: they sit side by side (see Settling).
 * @param polarity   the polarity of a compound principle, which decides which union it is formed by. Absent for primal and exalted.
 */
public record Principle(int color, Grade grade, int weight, List<Holder<Principle>> components, Optional<Holder<Principle>> opposite,
                        Optional<Polarity> polarity) {

    public static final String PREFIXED_NAME_KEY = "principle.principiamagica.prefixed";

    /**
     * The grade of a principle.
     */
    public enum Grade {
        /**
         * Basic principles, weight 1. Unions of two primals form compounds.
         */
        PRIMAL,
        /**
         * Compound principles, weight 2. Each has a {@link Polarity}.
         */
        COMPOUND,
        /**
         * Exalted principles, weight 2 or 3. Not produced by unions yet.
         */
        EXALTED
    }

    /**
     * The polarity of a compound principle. A union of two primals is made of the compound of matching polarity.
     */
    public enum Polarity {
        LIGHT,
        DARK
    }

    /**
     * @return a primal principle, weight 1, opposed to the given principle.
     */
    public static Principle primal(int color, Holder<Principle> opposite) {
        return new Principle(color, Grade.PRIMAL, 1, List.of(), Optional.of(opposite), Optional.empty());
    }

    /**
     * @return a compound principle, weight 2, formed from the two components and opposed to the given principle.
     */
    public static Principle compound(int color, Holder<Principle> first, Holder<Principle> second, Holder<Principle> opposite, Polarity polarity) {
        return new Principle(color, Grade.COMPOUND, 2, List.of(first, second), Optional.of(opposite), Optional.of(polarity));
    }

    /**
     * @return an exalted principle with the given weight, formed from the two components. Exalted principles have no opposite and no polarity.
     */
    public static Principle exalted(int color, int weight, Holder<Principle> first, Holder<Principle> second) {
        return new Principle(color, Grade.EXALTED, weight, List.of(first, second), Optional.empty(), Optional.empty());
    }

    public boolean isPrimal() {
        return this.grade == Grade.PRIMAL;
    }

    public String getDescriptionId() {
        Identifier id = PrincipiaMagicaRegistries.PRINCIPLE.getKey(this);
        return "principle." + id.getNamespace() + "." + id.getPath();
    }

    /**
     * @return the translated name, coloured with the principle colour.
     */
    public Component name() {
        return Component.translatable(this.getDescriptionId()).withColor(this.color);
    }

    /**
     * Player-facing name that makes clear this is a principle, e.g. "Principle: Loam". Also makes principles searchable by
     * the word "principle" in JEI.
     *
     * @return the coloured name with the principle prefix.
     */
    public Component prefixedName() {
        return Component.translatable(PREFIXED_NAME_KEY, this.name());
    }

    /**
     * Icon texture for the principle with the given registry id, following the {@code <ns>:textures/principle/<path>.png} convention.
     */
    public static Identifier texture(Identifier principleId) {
        return principleId.withPath("textures/principle/" + principleId.getPath() + ".png");
    }
}
