// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;

public class JeiRecipeTypes {
    public static final IRecipeType<Dissolution> DISSOLUTION = IRecipeType.create(PrincipiaMagica.loc("dissolution"), Dissolution.class);
    public static final IRecipeHolderType<DryingRecipe> DRYING = IRecipeHolderType.create(PrincipiaMagica.loc("drying"));
}
