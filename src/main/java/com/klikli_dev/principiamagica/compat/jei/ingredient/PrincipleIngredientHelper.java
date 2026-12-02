// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei.ingredient;

import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class PrincipleIngredientHelper implements IIngredientHelper<Holder<Principle>> {

    @Override
    public IIngredientType<Holder<Principle>> getIngredientType() {
        return PrincipleIngredientType.INSTANCE;
    }

    /**
     * The name is the prefixed name, "Principle: Loam", so the word principle finds them in the JEI search.
     */
    @Override
    public String getDisplayName(Holder<Principle> ingredient) {
        return ingredient.value().prefixedName().getString();
    }

    @Override
    public Object getUid(Holder<Principle> ingredient, UidContext context) {
        return this.getIdentifier(ingredient);
    }

    @Override
    public Identifier getIdentifier(Holder<Principle> ingredient) {
        return PrincipiaMagicaRegistries.PRINCIPLE.getKey(ingredient.value());
    }

    @Override
    public Holder<Principle> copyIngredient(Holder<Principle> ingredient) {
        return ingredient;
    }

    @Override
    public String getErrorInfo(@Nullable Holder<Principle> ingredient) {
        if (ingredient == null || !ingredient.isBound()) {
            return "unbound principle holder";
        }
        return String.valueOf(this.getIdentifier(ingredient));
    }

    @Override
    public boolean isValidIngredient(Holder<Principle> ingredient) {
        return ingredient != null && ingredient.isBound();
    }

    /**
     * The cheat give hands out a full Clay Phial of the principle, see {@link ClayPhialItem#createFilled(Holder)}.
     */
    @Override
    public ItemStack getCheatItemStack(Holder<Principle> ingredient) {
        return ClayPhialItem.createFilled(ingredient);
    }
}
