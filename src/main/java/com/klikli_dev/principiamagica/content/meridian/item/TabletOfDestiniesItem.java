// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.item;

import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Awakened T3 Great Work artifact. Using it grants extended Sight and reveals how many Principle Chains the bearer has read.
 */
public class TabletOfDestiniesItem extends Item {

    public static final int SIGHT_DURATION = 6000;
    public static final int COOLDOWN_TICKS = 20;

    public TabletOfDestiniesItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.addEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, SIGHT_DURATION, 0, false, false, true));
            level.playSound(null, serverPlayer.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.25F);
            int count = Readings.knownChains(serverPlayer).size();
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.tablet_of_destinies.used", count));
            serverPlayer.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        }
        return InteractionResult.SUCCESS;
    }
}
