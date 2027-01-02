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
import com.klikli_dev.principiamagica.content.stylus.world.StylusBlockProtection;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lens of Warding:
 * - Solar (Blinding Flare): radial burst around the caster knocking mobs back and applying Blindness + brief stun.
 * - Lunar (Seal of Ma'at): marks a targeted block or door as unbreakable and mob-proof (toggleable by caster).
 */
public final class WardingLens {

    private static final double FLARE_BASE_RADIUS = 5.0;
    private static final int FLARE_BASE_COST = 30;
    private static final int FLARE_BASE_COOLDOWN = 30;
    /**
     * Lunar light per block actually sealed (each half of a door, bed, tall plant or double chest counts once).
     */
    public static final int SEAL_COST_PER_BLOCK = 2;
    private static final int SEAL_BASE_COOLDOWN = 8;

    private WardingLens() {
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, BlockPos pos) {
        return useOn(player, stylus, pos, WardedBlocksData.faceFromPointToBlock(player.getEyePosition(), pos));
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, BlockPos pos, Direction face) {
        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
            return blindingFlare(player, stylus, level);
        }
        return toggleSeal(player, stylus, level, pos, face);
    }

    public static InteractionResult useInAir(ServerPlayer player, ItemStack stylus) {
        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
            return blindingFlare(player, stylus, level);
        }
        return InteractionResult.PASS;
    }

    public static InteractionResult blindingFlare(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        int cost = collet.scaleCost(FLARE_BASE_COST);
        if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.SOLAR, cost)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.SOLAR.displayName()));
            return InteractionResult.FAIL;
        }

        double radius = FLARE_BASE_RADIUS * collet.rangeMultiplier();
        double knockback = 1.2 * collet.potencyMultiplier();
        AABB area = player.getBoundingBox().inflate(radius, 3.0, radius);

        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area, entity -> {
            if (!entity.isAlive() || entity.getUUID().equals(player.getUUID())) {
                return false;
            }
            if (entity instanceof Player other && !player.canHarmPlayer(other)) {
                return false;
            }
            if (entity instanceof GolemEntity golem && player.getUUID().equals(golem.getOwnerUUID())) {
                return false;
            }
            if (entity instanceof TamableAnimal pet && pet.isTame() && player.getUUID().equals(pet.getOwnerReference() != null ? pet.getOwnerReference().getUUID() : null)) {
                return false;
            }
            return entity.distanceToSqr(player) <= radius * radius;
        });

        Vec3 center = player.position();
        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(center);
            Vec3 horiz = new Vec3(away.x, 0.0, away.z);
            if (horiz.lengthSqr() < 1.0E-4) {
                horiz = new Vec3(1.0, 0.0, 0.0);
            } else {
                horiz = horiz.normalize();
            }
            target.push(horiz.x * knockback, 0.35, horiz.z * knockback);
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 4));
        }

        CastingStylusItem.sendPulse(player, center.add(0.0, 0.1, 0.0), (float) radius,
                StylusLightMode.SOLAR.color(), 16, StylusVfxKind.RING);
        int rays = 16;
        for (int i = 0; i < rays; i++) {
            double angle = Math.PI * 2.0 * i / rays;
            double ringRadius = radius * 0.38;
            double px = center.x + Math.cos(angle) * ringRadius;
            double pz = center.z + Math.sin(angle) * ringRadius;
            double py = center.y + 1.0;
            level.sendParticles(new DustParticleOptions(StylusLightMode.SOLAR.highlightColor(), 1.15F),
                    px, py, pz, 2, 0.04, 0.1, 0.04, 0.015);
            level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.SOLAR.highlightColor()).size(0.10F).age(22),
                    px, py, pz, 1, 0.05, 0.1, 0.05, 0.0);
        }
        level.sendParticles(new DustParticleOptions(StylusLightMode.SOLAR.color(), 1.3F),
                center.x, center.y + 1.0, center.z, 24, radius * 0.25, 0.4, radius * 0.25, 0.06);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.SOLAR.color()).size(0.12F).age(18),
                center.x, center.y + 1.0, center.z, 10, radius * 0.18, 0.25, radius * 0.18, 0.02);
        level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.9F, 1.4F);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 0.85F);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(FLARE_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult toggleSeal(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos pos) {
        return toggleSeal(player, stylus, level, pos, WardedBlocksData.faceFromPointToBlock(player.getEyePosition(), pos));
    }

    public static InteractionResult toggleSeal(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos pos,
                                               Direction face) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        if (!StylusBlockProtection.canEditBlock(player, level, pos)) {
            return InteractionResult.FAIL;
        }
        StylusHandle handle = CastingStylusData.handle(stylus);
        WardedBlocksData data = WardedBlocksData.of(level);
        Optional<UUID> existingOwner = data.ownerOf(pos);

        if (existingOwner.isPresent()) {
            if (!existingOwner.get().equals(player.getUUID()) && !player.isCreative()) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.warded_other"));
                return InteractionResult.FAIL;
            }
            data.unward(level, pos);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.7F, 1.1F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.unsealed"));
            player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(SEAL_BASE_COOLDOWN));
            return InteractionResult.SUCCESS;
        }

        if (!WardedBlocksData.isValidWardTarget(level, pos)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        int sealedBlocks = 0;
        for (BlockPos target : WardedBlocksData.affectedPositions(level, pos)) {
            if (!data.isWarded(target)) {
                sealedBlocks++;
            }
        }
        int cost = sealedBlocks * collet.scaleCost(SEAL_COST_PER_BLOCK);
        if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.LUNAR, cost)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.LUNAR.displayName()));
            return InteractionResult.FAIL;
        }

        data.ward(level, pos, player.getUUID());
        Vec3 center = Vec3.atCenterOf(pos);
        CastingStylusItem.sendBeam(player, CastingStylusItem.stylusTip(player), center, StylusLightMode.LUNAR.color(), 6);
        // The sealing mark is the same face-fitted seal decal as a ward hit, shown to every nearby viewer.
        WardedBlocksData.tryWardHitBroadcast(level, pos, face, WardedBlocksData.faceCenter(pos, face), null);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 0.9F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.sealed"));
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(SEAL_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }
}
