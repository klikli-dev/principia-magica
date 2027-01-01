// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.item;

import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Endgame T3 artifact of balance. Used on a Meridian Dais it calms Isfet and restores slipped optics; used in the air
 * it cleanses harmful effects and grants brief Absorption and Regeneration.
 */
public class AegisOfMaatItem extends Item {

    public static final int DAIS_COOLDOWN_TICKS = 200;
    public static final int SELF_COOLDOWN_TICKS = 400;

    public AegisOfMaatItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof MeridianDaisBlockEntity dais)) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        ServerPlayer player = context.getPlayer() instanceof ServerPlayer sp ? sp : null;
        dais.calmIsfet(serverLevel, player);
        if (player != null) {
            player.getCooldowns().addCooldown(context.getItemInHand(), DAIS_COOLDOWN_TICKS);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        List<MobEffectInstance> harmful = player.getActiveEffects().stream()
                .filter(instance -> !instance.getEffect().value().isBeneficial())
                .toList();
        for (MobEffectInstance instance : harmful) {
            player.removeEffect(instance.getEffect());
        }
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.1F);
        player.getCooldowns().addCooldown(stack, SELF_COOLDOWN_TICKS);
        return InteractionResult.SUCCESS;
    }
}
