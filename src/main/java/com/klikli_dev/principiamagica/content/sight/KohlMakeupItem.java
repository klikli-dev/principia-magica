// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Kohl makeup, imbued at the Imbuing Trough with a kohl chain. It gives the Sight for three minutes, see
 * {@link SightEffect#KOHL_MAKEUP_DURATION_TICKS}. The extra principles of the imbuement are its perks, stored in the
 * {@link KohlPerks} attachment for the length of the Sight: Gleam also grants Night Vision, Sap lengthens the gaze, and Silt
 * lets the Sight sense ores. Kohl makeup without extra principles, like crude kohl, gives only the Sight.
 */
public class KohlMakeupItem extends Item {

    public KohlMakeupItem(Properties properties) {
        super(properties);
    }

    /**
     * Gives the Sight for a fixed duration, with the perks of the imbuement for as long as the Sight lasts, then the usual
     * consumption runs, which returns the container.
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            int gleam = ImbuementStrength.strength(stack, ImbuementStrength.GLEAM);
            int sap = ImbuementStrength.strength(stack, ImbuementStrength.SAP);
            int silt = ImbuementStrength.strength(stack, ImbuementStrength.SILT);

            entity.addEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, SightEffect.KOHL_MAKEUP_DURATION_TICKS));
            MobEffectInstance sight = entity.getEffect(MobEffectRegistry.SIGHT);
            int duration = sight != null ? sight.getDuration() : SightEffect.KOHL_MAKEUP_DURATION_TICKS;

            if (gleam > 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, duration));
            }
            if (entity instanceof Player player && (gleam > 0 || sap > 0 || silt > 0)) {
                KohlPerks.grant(player, new KohlPerks(gleam, sap, silt, level.getGameTime() + duration));
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
