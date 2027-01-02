// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.stylus.lens.LensCasting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Single place for the Casting Stylus use priority: Shift+Right-Click siphons a Sunfire/Moonveil Lamp's light buffer
 * or sips from a valid libation container, otherwise it falls through to the active lens' contextual block action;
 * a plain right-click casts the active lens (or falls through to the block when no lens is equipped).
 */
public final class CastingStylusActions {

    private CastingStylusActions() {
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, UseOnContext context) {
        CastingStylusRecharge.clearChannel(player);
        if (player.isShiftKeyDown()) {
            if (player.level().getBlockEntity(context.getClickedPos()) instanceof CelestialLampBlockEntity lamp
                    && CastingStylusData.canAccept(stylus, lamp.lightMode())) {
                return CastingStylusRecharge.startLampRecharge(player, stylus, context.getHand(), lamp);
            }
            if (CastingStylusRecharge.startSipping(player, stylus, context.getHand(), context.getClickedPos())) {
                return InteractionResult.SUCCESS;
            }
        }
        return LensCasting.useOn(player, stylus, context);
    }

    public static InteractionResult use(ServerPlayer player, ItemStack stylus, InteractionHand hand) {
        CastingStylusRecharge.clearChannel(player);
        return LensCasting.use(player, stylus, hand, player.isShiftKeyDown());
    }

    public static InteractionResult useOnEntity(ServerPlayer player, ItemStack stylus, InteractionHand hand) {
        CastingStylusRecharge.clearChannel(player);
        return LensCasting.useOnEntity(player, stylus, hand, player.isShiftKeyDown());
    }
}
