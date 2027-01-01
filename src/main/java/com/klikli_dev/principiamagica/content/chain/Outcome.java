// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

/**
 * Result of a libation rule (settling, union, distillation, purification): either the value, or the reason it was blocked.
 * <p>
 * A blocked rule leaves the inputs untouched, the vessel idles and the HUD shows the reason.
 *
 * @param <T> the value type.
 */
public sealed interface Outcome<T> permits Outcome.Ok, Outcome.Blocked {

    /**
     * Why a rule did not apply.
     */
    enum Reason {
        /**
         * The libation is empty, there is nothing to act on.
         */
        EMPTY,
        /**
         * The chain has fewer links than the operation needs.
         */
        TOO_FEW_LINKS,
        /**
         * No two neighbouring primals can be unioned with the polarity of the union.
         */
        NO_UNITABLE_PAIR,
        /**
         * Purification would leave the main chain empty.
         */
        MAIN_WOULD_EMPTY,
        /**
         * The result would have more links than the vessel allows.
         */
        TOO_MANY_LINKS,
        /**
         * The result would have a multiplicity above the vessel limit.
         */
        TOO_HIGH_MULTIPLICITY,
        /**
         * The result would have a volume above the vessel limit.
         */
        TOO_MUCH_VOLUME,
        /**
         * A slab has no water for the dissolved volume of its next item.
         */
        NOT_ENOUGH_WATER,
        /**
         * A slab holds a different libation, so the next item cannot dissolve into it. The slab takes only the identical chain.
         */
        DIFFERENT_LIBATION,
        /**
         * A Wabet Basin is not lit enough to run its union.
         */
        TOO_DARK,
        /**
         * The Drying Slab needs light to dry, and the Imbuing Trough needs light to crystallise.
         */
        NO_LIGHT,
        /**
         * No recipe takes the item in the input, so nothing is made from it.
         */
        NO_RECIPE,
        /**
         * The libation is not the exact chain of the recipe.
         */
        WRONG_CHAIN,
        /**
         * The libation has too little Ka for the recipe.
         */
        NOT_ENOUGH_KA,
        /**
         * The result does not fit into the output, so the process waits.
         */
        OUTPUT_FULL,
        /**
         * The Sema Table has no Lotus Vase beside it, the base of its joins.
         */
        NO_BASE_VASE,
        /**
         * The Sema Table has more than one Lotus Vase beside it, so it does not know which to take.
         */
        TOO_MANY_BASE_VASES,
        /**
         * The Sema Table has no Papyrus Vase beside it, the addition of its joins.
         */
        NO_ADDITION_VASE,
        /**
         * The Sema Table has more than one Papyrus Vase beside it, so it does not know which to take.
         */
        TOO_MANY_ADDITION_VASES,
        /**
         * One of the vases of the Sema Table holds less than one measure.
         */
        NO_MEASURE,
        /**
         * The output of the Sema Table holds another libation than the join makes, so the join waits.
         */
        OUTPUT_OTHER_CHAIN,
        /**
         * A redstone signal pauses the Sema Table.
         */
        PAUSED_BY_REDSTONE,
        /**
         * Fermentation cannot act: the first link has no opposite, as an exalted principle has none.
         */
        NO_OPPOSITE,
        /**
         * A Lustral Basin needs a directed Solar beam from Meridian Optics. Open sky alone is not enough.
         */
        NO_SOLAR_BEAM,
        /**
         * An Abzu Basin needs a directed Lunar beam from Meridian Optics. Open sky alone is not enough.
         */
        NO_LUNAR_BEAM;

        /**
         * @return the reason with the given name, or null if there is none.
         */
        public static Reason byName(String name) {
            for (Reason reason : values()) {
                if (reason.name().equals(name)) {
                    return reason;
                }
            }
            return null;
        }
    }

    record Ok<T>(T value) implements Outcome<T> {
    }

    record Blocked<T>(Reason reason) implements Outcome<T> {
    }

    default boolean isOk() {
        return this instanceof Ok<T>;
    }
}
