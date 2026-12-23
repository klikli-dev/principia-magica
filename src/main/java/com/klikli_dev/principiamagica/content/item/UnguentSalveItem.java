// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.item;

import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Unguent salve, imbued at the Imbuing Trough from honeycomb with an Unguent chain. Used on oneself it heals and cures poison;
 * Sap in its imbuement heals more, Silt grants Absorption. Used on a golem it fully repairs every golem within 8 blocks.
 */
public class UnguentSalveItem extends Item {

    public static final float HEALING = 6.0F;
    public static final float HEALING_PER_SAP = 2.0F;
    public static final int ABSORPTION_DURATION_TICKS = 600;
    public static final double GOLEM_REPAIR_RADIUS = 8.0;

    public UnguentSalveItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            int sap = ImbuementStrength.strength(stack, ImbuementStrength.SAP);
            int silt = ImbuementStrength.strength(stack, ImbuementStrength.SILT);

            entity.heal(HEALING + HEALING_PER_SAP * sap);
            entity.removeEffect(MobEffects.POISON);
            if (silt > 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ABSORPTION_DURATION_TICKS, silt - 1));
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof GolemEntity) || !target.isAlive()) {
            return InteractionResult.PASS;
        }

        if (!(target.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        AABB area = target.getBoundingBox().inflate(GOLEM_REPAIR_RADIUS);
        for (GolemEntity golem : level.getEntitiesOfClass(GolemEntity.class, area)) {
            golem.heal(golem.getMaxHealth());
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY(0.5), target.getZ(), 16, 0.4, 0.5, 0.4, 0.0);
        level.playSound(null, target.blockPosition(), SoundRegistry.GOLEM_HEAL.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        player.swing(hand);

        return InteractionResult.SUCCESS;
    }
}
