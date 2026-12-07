// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Kohl makeup, imbued at the Imbuing Trough from a kohl core. Its potency sets how long the Sight lasts, see
 * {@link SightEffect#kohlMakeupDuration}. The modifier links of the imbuement are the perks of later, nothing reads them yet.
 */
public class KohlMakeupItem extends Item {

    public KohlMakeupItem(Properties properties) {
        super(properties);
    }

    /**
     * Gives the Sight for the potency of the stack, then the usual consumption runs, which returns the container.
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            int potency = Imbuement.of(stack.get(DataComponentRegistry.IMBUEMENT.get())).potency();
            entity.addEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, SightEffect.kohlMakeupDuration(potency)));
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
