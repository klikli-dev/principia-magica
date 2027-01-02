// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.Optional;
import java.util.UUID;

/**
 * Central dispatcher routing Casting Stylus interactions to the currently active Cut Lens.
 */
public final class LensCasting {

    private LensCasting() {
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, UseOnContext context) {
        return useOn(player, stylus, context, player.isShiftKeyDown());
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, UseOnContext context, boolean sneaking) {
        Optional<StylusLensKind> lensOpt = CastingStylusData.activeLens(stylus);
        if (lensOpt.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        return switch (lensOpt.get()) {
            case CLEAVING -> {
                player.startUsingItem(context.getHand());
                yield InteractionResult.CONSUME;
            }
            case MENDING -> {
                if (sneaking && CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
                    yield MendingLens.selfHeal(player, stylus, level) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
                }
                player.startUsingItem(context.getHand());
                yield InteractionResult.CONSUME;
            }
            case SEARING -> {
                player.startUsingItem(context.getHand());
                yield InteractionResult.CONSUME;
            }
            case ILLUMINATION -> IlluminationLens.useOn(player, stylus, level, context.getClickedPos(), context.getClickedFace(), sneaking);
            case VERDURE -> VerdureLens.useOn(player, stylus, level, context.getClickedPos(), sneaking);
            case PASSAGE -> PassageLens.useOn(player, stylus, context.getClickedPos(), context.getClickedFace());
            case WARDING -> WardingLens.useOn(player, stylus, context.getClickedPos(), context.getClickedFace());
        };
    }

    public static InteractionResult use(ServerPlayer player, ItemStack stylus, InteractionHand hand) {
        return use(player, stylus, hand, player.isShiftKeyDown());
    }

    public static InteractionResult use(ServerPlayer player, ItemStack stylus, InteractionHand hand, boolean sneaking) {
        Optional<StylusLensKind> lensOpt = CastingStylusData.activeLens(stylus);
        if (lensOpt.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        return switch (lensOpt.get()) {
            case CLEAVING -> {
                player.startUsingItem(hand);
                yield InteractionResult.CONSUME;
            }
            case MENDING -> {
                if (sneaking && CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
                    yield MendingLens.selfHeal(player, stylus, level) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
                }
                player.startUsingItem(hand);
                yield InteractionResult.CONSUME;
            }
            case SEARING -> {
                player.startUsingItem(hand);
                yield InteractionResult.CONSUME;
            }
            case ILLUMINATION -> IlluminationLens.use(player, stylus, level, sneaking);
            case VERDURE -> VerdureLens.use(player, stylus, level, sneaking);
            case PASSAGE -> PassageLens.useInAir(player, stylus);
            case WARDING -> WardingLens.useInAir(player, stylus);
        };
    }

    public static InteractionResult useOnEntity(ServerPlayer player, ItemStack stylus, InteractionHand hand, boolean sneaking) {
        return use(player, stylus, hand, sneaking);
    }

    public static void onUseTick(ServerPlayer player, ItemStack stylus, int elapsedTicks) {
        Optional<StylusLensKind> lensOpt = CastingStylusData.activeLens(stylus);
        StylusLightMode mode = CastingStylusData.activeMode(stylus);
        if (lensOpt.isEmpty() || !StylusLensBalance.isChanneled(lensOpt.get(), mode)) {
            stopChannel(player);
            if (player.isUsingItem()) {
                player.stopUsingItem();
            }
            return;
        }
        StylusLensKind lens = lensOpt.get();
        LensChannels.Session session = LensChannels.obtain(player, lens, mode, elapsedTicks);
        int elapsed = elapsedTicks - session.startElapsed;
        switch (lens) {
            case CLEAVING -> CleavingLens.tick(player, stylus, elapsed, session);
            case SEARING -> SearingLens.tick(player, stylus, elapsed, session);
            case MENDING -> MendingLens.tick(player, stylus, elapsed, session);
            default -> {
            }
        }
    }

    public static void onStopUsing(ServerPlayer player) {
        stopChannel(player);
    }

    public static void stopChannel(ServerPlayer player) {
        LensChannels.stop(player);
    }

    public static void onPlayerTick(ServerPlayer player) {
        LensChannels.onPlayerTick(player);
    }

    public static void clearPlayerState(UUID playerId) {
        LensChannels.clearPlayerState(playerId);
    }
}
