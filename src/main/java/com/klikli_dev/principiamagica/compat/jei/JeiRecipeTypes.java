// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;

public class JeiRecipeTypes {
    public static final IRecipeType<Dissolution> DISSOLUTION = IRecipeType.create(PrincipiaMagica.loc("dissolution"), Dissolution.class);
    public static final IRecipeHolderType<DryingRecipe> DRYING = IRecipeHolderType.create(PrincipiaMagica.loc("drying"));
    public static final IRecipeHolderType<ImbuingRecipe> IMBUING = IRecipeHolderType.create(PrincipiaMagica.loc("imbuing"));
    public static final IRecipeHolderType<CrystallisationRecipe> CRYSTALLISATION = IRecipeHolderType.create(PrincipiaMagica.loc("crystallisation"));
    public static final IRecipeHolderType<MeridianRecipe> MERIDIAN = IRecipeHolderType.create(PrincipiaMagica.loc("meridian"));
}
