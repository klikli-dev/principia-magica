// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.item;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Natron pellets: salt pressed for the road. Eating one washes out every harmful mob effect, keeping the beneficial and
 * neutral ones.
 */
public class NatronPelletsItem extends Item {

    public NatronPelletsItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            List<MobEffectInstance> harmful = new ArrayList<>();
            for (MobEffectInstance effect : entity.getActiveEffects()) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    harmful.add(effect);
                }
            }
            harmful.forEach(effect -> entity.removeEffect(effect.getEffect()));
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
