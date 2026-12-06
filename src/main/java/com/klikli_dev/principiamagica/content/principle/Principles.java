// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import java.util.List;
import java.util.Optional;

/**
 * Rules about how principles relate to each other: opposition and the union table of primal principles.
 * <p>
 * Works on the holders of registered principles. Pairs are compared by registry key, so the order of the arguments never matters.
 * Opposed principles are refused by union and do not annul in joins, see Settling. Later tiers are expected to reconcile opposed
 * principles into exalted principles; that is not implemented.
 */
public final class Principles {

    /**
     * A union of two primal principles, with the compound formed for each polarity.
     */
    private record Union(String first, String second, String light, String dark) {
    }

    /**
     * T1 union table. Pair order is irrelevant, see {@link #union}.
     */
    private static final List<Union> UNIONS = List.of(
            new Union("silt", "sap", "loam", "mire"),
            new Union("silt", "ash", "shard", "bitumen"),
            new Union("gleam", "sap", "myrrh", "unguent"),
            new Union("gleam", "ash", "glaze", "kohl")
    );

    private Principles() {
    }

    /**
     * Unions two principles into a compound of the given polarity, see the T1 union table.
     * <p>
     * Only two different, non-opposed primal principles can be unioned, and only if the table has a compound for the pair.
     *
     * @return the compound principle, or empty if the two cannot be unioned with the given polarity.
     */
    public static Optional<Holder<Principle>> union(Holder<Principle> a, Holder<Principle> b, Principle.Polarity polarity) {
        Optional<Identifier> idA = idOf(a);
        Optional<Identifier> idB = idOf(b);
        if (idA.isEmpty() || idB.isEmpty() || idA.get().equals(idB.get())) {
            return Optional.empty();
        }
        if (!a.value().isPrimal() || !b.value().isPrimal() || isOpposed(a, b)) {
            return Optional.empty();
        }

        for (Union union : UNIONS) {
            boolean matches = (isBuiltIn(union.first, idA.get()) && isBuiltIn(union.second, idB.get()))
                    || (isBuiltIn(union.first, idB.get()) && isBuiltIn(union.second, idA.get()));
            if (matches) {
                String result = polarity == Principle.Polarity.LIGHT ? union.light : union.dark;
                return lookup(result);
            }
        }
        return Optional.empty();
    }

    /**
     * @return true if the two principles are each other's opposite.
     */
    public static boolean isOpposed(Holder<Principle> a, Holder<Principle> b) {
        return a.value().opposite().map(opposite -> isSame(opposite, b)).orElse(false)
                || b.value().opposite().map(opposite -> isSame(opposite, a)).orElse(false);
    }

    /**
     * @return true if both holders refer to the same registered principle.
     */
    public static boolean isSame(Holder<Principle> a, Holder<Principle> b) {
        return a == b || a.equals(b) || (idOf(a).isPresent() && idOf(a).equals(idOf(b)));
    }

    private static Optional<Identifier> idOf(Holder<Principle> holder) {
        return holder.unwrapKey().map(ResourceKey::identifier);
    }

    /**
     * @return true if the identifier is the built-in principle of the name. Principles of other namespaces never match the table.
     */
    private static boolean isBuiltIn(String name, Identifier id) {
        return id.equals(PrincipiaMagica.loc(name));
    }

    private static Optional<Holder<Principle>> lookup(String name) {
        return PrincipiaMagicaRegistries.PRINCIPLE.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, PrincipiaMagica.loc(name)))
                .map(holder -> holder);
    }
}
