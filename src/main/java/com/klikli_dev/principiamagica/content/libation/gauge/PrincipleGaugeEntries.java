// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.Holder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Returns a flat, ordered list of registered principles matching a search string for the gauge picker.
 * Ordered Primal -> Compound -> Exalted, preserving registry order within each grade.
 */
public final class PrincipleGaugeEntries {

    private PrincipleGaugeEntries() {
    }

    /**
     * Filters all registered principles by the search query and returns them in one continuous list.
     *
     * @param search     the raw search string (trimmed and matched case-insensitively)
     * @param nameLookup returns the plain display name for a principle holder
     * @return matching principle holders ordered Primal, Compound, Exalted
     */
    public static List<Holder.Reference<Principle>> filtered(String search, Function<Holder<Principle>, String> nameLookup) {
        String query = search.trim().toLowerCase(Locale.ROOT);
        List<Holder.Reference<Principle>> primal = new ArrayList<>();
        List<Holder.Reference<Principle>> compound = new ArrayList<>();
        List<Holder.Reference<Principle>> exalted = new ArrayList<>();

        PrincipiaMagicaRegistries.PRINCIPLE.listElements().forEach(holder -> {
            if (!query.isEmpty()) {
                String name = nameLookup.apply(holder).toLowerCase(Locale.ROOT);
                String path = holder.key().identifier().getPath().toLowerCase(Locale.ROOT);
                if (!name.contains(query) && !path.contains(query)) {
                    return;
                }
            }
            switch (holder.value().grade()) {
                case PRIMAL -> primal.add(holder);
                case COMPOUND -> compound.add(holder);
                case EXALTED -> exalted.add(holder);
            }
        });

        List<Holder.Reference<Principle>> result = new ArrayList<>(primal.size() + compound.size() + exalted.size());
        result.addAll(primal);
        result.addAll(compound);
        result.addAll(exalted);
        return result;
    }
}
