// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lens of Searing:
 * - Solar (Solar Lance): channeled hitscan ray that damages the first mob it hits and sets it alight.
 * - Lunar (Lunar Crescent): channeled firing of piercing crescent projectiles with AoE damage + Slowness and Weakness.
 */
public final class SearingLens {

    private SearingLens() {
    }

    public static void tick(ServerPlayer player, ItemStack stylus, int elapsedTicks, LensChannels.Session session) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        StylusLightMode mode = CastingStylusData.activeMode(stylus);
        int interval = StylusLensBalance.pulseInterval(stylus, StylusLensKind.SEARING, mode);
        if (elapsedTicks % interval != 0) {
            return;
        }
        boolean effect = mode == StylusLightMode.SOLAR
                ? solarLanceStrike(player, stylus, level, session)
                : crescentShot(player, stylus, level, session);
        if (effect) {
            LensChannels.clearWeak(session);
        }
    }

    /**
     * One Solar Lance damage pulse on the first valid living entity along the aim. Light is consumed only when the
     * hit actually lands; the channel keeps running when there is no target or the shot is on invulnerability frames.
     */
    public static boolean solarLanceStrike(ServerPlayer player, ItemStack stylus, ServerLevel level,
                                           LensChannels.@Nullable Session session) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        double range = StylusLensBalance.lanceRange(stylus);
        float damage = StylusLensBalance.LANCE_BASE_DAMAGE * collet.potencyMultiplier();
        int igniteSeconds = Math.round(5.0F * collet.potencyMultiplier());

        LensRaycast.EntityRayHit hit = LensRaycast.raycastEntity(level, player, range, 0.35, target -> {
            if (target instanceof GolemEntity golem && player.getUUID().equals(golem.getOwnerUUID())) {
                return false;
            }
            return true;
        });
        if (hit == null) {
            return false;
        }
        int cost = collet.scaleCost(StylusLensBalance.LANCE_BASE_COST);
        if (!player.isCreative() && CastingStylusData.getLight(stylus, StylusLightMode.SOLAR) < cost) {
            LensChannels.reportStarved(player, session, StylusLightMode.SOLAR);
            return false;
        }
        boolean hurt = hit.entity().hurtServer(level, level.damageSources().playerAttack(player), damage);
        if (!hurt) {
            return false;
        }
        if (!player.isCreative()) {
            CastingStylusData.consumeLight(stylus, StylusLightMode.SOLAR, cost);
        }
        hit.entity().igniteForSeconds(igniteSeconds);
        Vec3 to = hit.location();
        level.sendParticles(ParticleTypes.FLAME, to.x, to.y, to.z, 12, 0.25, 0.25, 0.25, 0.04);
        level.sendParticles(ParticleTypes.SMALL_FLAME, to.x, to.y, to.z, 6, 0.18, 0.18, 0.18, 0.03);
        level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.55F, 1.35F);
        return true;
    }

    /**
     * One Lunar Crescent projectile. The channel fires it repeatedly at the lens' cast rate while use is held.
     */
    public static boolean crescentShot(ServerPlayer player, ItemStack stylus, ServerLevel level,
                                       LensChannels.@Nullable Session session) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        int cost = collet.scaleCost(StylusLensBalance.CRESCENT_BASE_COST);
        if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.LUNAR, cost)) {
            LensChannels.reportStarved(player, session, StylusLightMode.LUNAR);
            return false;
        }
        double maxDistance = StylusLensBalance.crescentRange(stylus);
        float damage = StylusLensBalance.CRESCENT_BASE_DAMAGE * collet.potencyMultiplier();
        Vec3 origin = player.getEyePosition().add(player.getLookAngle().scale(0.8));
        LunarCrescentProjectile projectile = LunarCrescentProjectile.create(
                level, player, origin, player.getLookAngle(), damage, maxDistance);
        level.addFreshEntity(projectile);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.55F, 1.5F);
        return true;
    }

    /**
     * One-shot Solar Lance helper kept for direct casts and tests.
     */
    public static InteractionResult castSolarLance(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        return solarLanceStrike(player, stylus, level, null) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /**
     * One-shot Lunar Crescent helper kept for direct casts and tests.
     */
    public static InteractionResult castLunarCrescent(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        return crescentShot(player, stylus, level, null) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }
}
