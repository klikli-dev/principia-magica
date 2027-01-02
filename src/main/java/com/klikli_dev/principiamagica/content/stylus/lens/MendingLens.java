// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Lens of Mending:
 * - Solar (Vital Ray): channeled beam healing allies, Golems, tamed pets and villagers, clearing harmful effects and
 * extinguishing fire; Shift+Right-Click is an instant self-heal, and sneaking while channelling turns the ray on
 * yourself. Consumes light only when there is something to mend; an already healthy caster still sees the effect.
 * - Lunar (Withering Ray): channeled beam draining health from living mobs (or heavy bonus damage to undead) and
 * applying brief Glowing to the target.
 */
public final class MendingLens {

    private MendingLens() {
    }

    public static void tick(ServerPlayer player, ItemStack stylus, int elapsedTicks, LensChannels.Session session) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        StylusLightMode mode = CastingStylusData.activeMode(stylus);
        int pulseInterval = StylusLensBalance.pulseInterval(stylus, StylusLensKind.MENDING, mode);
        if (elapsedTicks % pulseInterval != 0) {
            return;
        }
        boolean effect = mode == StylusLightMode.SOLAR
                ? pulseVitalRay(player, stylus, level, session)
                : pulseWitheringRay(player, stylus, level, session);
        if (effect) {
            LensChannels.clearWeak(session);
        }
    }

    /**
     * @return whether the caster may heal the target: other players, Golems they own or that have no owner,
     * any tamed pet and any villager.
     */
    public static boolean canHelp(ServerPlayer caster, LivingEntity entity) {
        if (entity == caster) {
            return true;
        }
        if (!entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        if (entity instanceof Player) {
            return true;
        }
        if (entity instanceof GolemEntity golem) {
            UUID owner = golem.getOwnerUUID();
            return owner == null || caster.getUUID().equals(owner) || caster.isCreative();
        }
        if (entity instanceof TamableAnimal pet) {
            return pet.isTame();
        }
        return entity instanceof Villager;
    }

    public static boolean needsVital(LivingEntity target) {
        if (target.getHealth() < target.getMaxHealth() - 1.0E-4F) {
            return true;
        }
        if (target.isOnFire() || target.getRemainingFireTicks() > 0) {
            return true;
        }
        for (MobEffectInstance instance : target.getActiveEffects()) {
            if (!instance.getEffect().value().isBeneficial()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Instant Shift+Right-Click self-heal: heals the caster, clears every harmful effect and extinguishes fire.
     * At full health it still shows the effect on the caster without consuming any light.
     */
    public static boolean selfHeal(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return false;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        boolean need = needsVital(player);
        if (need) {
            int cost = collet.scaleCost(StylusLensBalance.MENDING_SELF_HEAL_COST);
            if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.SOLAR, cost)) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                        StylusLightMode.SOLAR.displayName()));
                return false;
            }
            applyVital(player, StylusLensBalance.SELF_HEAL_AMOUNT * collet.potencyMultiplier(), level);
        } else {
            spawnVitalVisual(player, level);
        }
        CastingStylusItem.sendPulse(player, player.position().add(0.0, 0.1, 0.0), 1.4F,
                StylusLightMode.SOLAR.highlightColor(), 10, StylusVfxKind.RING);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.25F);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(StylusLensBalance.MENDING_SELF_HEAL_COOLDOWN));
        return true;
    }

    public static boolean pulseVitalRay(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        return pulseVitalRay(player, stylus, level, null);
    }

    public static boolean pulseVitalRay(ServerPlayer player, ItemStack stylus, ServerLevel level,
                                        LensChannels.@Nullable Session session) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        float healAmount;
        LivingEntity target;
        boolean self = player.isShiftKeyDown();
        if (self) {
            target = player;
            healAmount = StylusLensBalance.VITAL_SELF_HEAL * collet.potencyMultiplier();
        } else {
            double range = StylusLensBalance.mendingRange(stylus);
            LensRaycast.EntityRayHit hit = LensRaycast.raycastEntity(level, player, range, 0.4,
                    entity -> canHelp(player, entity));
            if (hit == null) {
                return false;
            }
            target = hit.entity();
            healAmount = StylusLensBalance.VITAL_ALLY_HEAL * collet.potencyMultiplier();
        }
        if (!needsVital(target)) {
            // Nothing to mend: no light is spent; a self-channel still shows a soft glow on the caster.
            if (self) {
                spawnVitalVisual(player, level);
                return true;
            }
            return false;
        }
        int cost = collet.scaleCost(StylusLensBalance.MENDING_VITAL_COST);
        if (!player.isCreative() && CastingStylusData.getLight(stylus, StylusLightMode.SOLAR) < cost) {
            LensChannels.reportStarved(player, session, StylusLightMode.SOLAR);
            return false;
        }
        if (!player.isCreative()) {
            CastingStylusData.consumeLight(stylus, StylusLightMode.SOLAR, cost);
        }
        applyVital(target, healAmount, level);
        return true;
    }

    public static boolean pulseWitheringRay(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        return pulseWitheringRay(player, stylus, level, null);
    }

    public static boolean pulseWitheringRay(ServerPlayer player, ItemStack stylus, ServerLevel level,
                                            LensChannels.@Nullable Session session) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        double range = StylusLensBalance.mendingRange(stylus);
        LensRaycast.EntityRayHit hit = LensRaycast.raycastEntity(level, player, range, 0.4, entity -> {
            if (entity instanceof GolemEntity golem && player.getUUID().equals(golem.getOwnerUUID())) {
                return false;
            }
            return true;
        });
        if (hit == null) {
            return false;
        }

        int cost = collet.scaleCost(StylusLensBalance.MENDING_WITHER_COST);
        if (!player.isCreative() && CastingStylusData.getLight(stylus, StylusLightMode.LUNAR) < cost) {
            LensChannels.reportStarved(player, session, StylusLightMode.LUNAR);
            return false;
        }

        LivingEntity target = hit.entity();
        boolean undead = target.is(EntityTypeTags.UNDEAD);
        float damage = (undead ? StylusLensBalance.WITHER_UNDEAD_DAMAGE : StylusLensBalance.WITHER_LIVING_DAMAGE)
                * collet.potencyMultiplier();
        boolean hurt = target.hurtServer(level, level.damageSources().indirectMagic(player, player), damage);
        if (!hurt) {
            return false;
        }
        if (!player.isCreative()) {
            CastingStylusData.consumeLight(stylus, StylusLightMode.LUNAR, cost);
        }
        if (!undead) {
            player.heal(StylusLensBalance.WITHER_DRAIN_HEAL * collet.potencyMultiplier());
        }
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));

        Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0);
        level.sendParticles(new DustParticleOptions(StylusLightMode.LUNAR.color(), 0.9F),
                to.x, to.y, to.z, 6, 0.25, 0.25, 0.25, 0.02);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.LUNAR.highlightColor()).size(0.08F).age(20),
                to.x, to.y, to.z, 4, 0.2, 0.25, 0.2, 0.01);
        return true;
    }

    private static void applyVital(LivingEntity target, float healAmount, ServerLevel level) {
        boolean wasOnFire = target.isOnFire() || target.getRemainingFireTicks() > 0;
        target.heal(healAmount);
        clearHarmfulEffects(target);
        target.clearFire();
        target.setRemainingFireTicks(0);
        spawnVitalVisual(target, level);
        if (wasOnFire) {
            level.playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.PLAYERS, 0.5F, 1.2F);
        }
    }

    private static void spawnVitalVisual(LivingEntity target, ServerLevel level) {
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
        level.sendParticles(new DustParticleOptions(StylusLightMode.SOLAR.highlightColor(), 0.9F),
                at.x, at.y, at.z, 6, 0.25, 0.25, 0.25, 0.02);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.SOLAR.highlightColor()).size(0.09F).age(20),
                at.x, at.y, at.z, 4, 0.2, 0.25, 0.2, 0.01);
    }

    private static void clearHarmfulEffects(LivingEntity entity) {
        List<MobEffectInstance> harmful = entity.getActiveEffects().stream()
                .filter(instance -> !instance.getEffect().value().isBeneficial())
                .toList();
        for (MobEffectInstance instance : harmful) {
            entity.removeEffect(instance.getEffect());
        }
    }
}
