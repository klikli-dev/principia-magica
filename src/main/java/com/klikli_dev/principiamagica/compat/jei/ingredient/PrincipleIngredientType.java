// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei.ingredient;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.Principle;
import mezz.jei.api.ingredients.IIngredientType;
import net.minecraft.core.Holder;

/**
 * JEI ingredient type of the principles. A principle is an ingredient of its own, not an item: it is shown with its icon, and a cheat
 * give hands out a phial filled with it, or joins it onto the phial on the cursor, see {@link PrincipleIngredientHelper}.
 */
public final class PrincipleIngredientType implements IIngredientType<Holder<Principle>> {

    public static final PrincipleIngredientType INSTANCE = new PrincipleIngredientType();

    private PrincipleIngredientType() {
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<? extends Holder<Principle>> getIngredientClass() {
        return (Class<? extends Holder<Principle>>) (Class<?>) Holder.class;
    }

    @Override
    public String getUid() {
        return PrincipiaMagica.loc("principle").toString();
    }
}
