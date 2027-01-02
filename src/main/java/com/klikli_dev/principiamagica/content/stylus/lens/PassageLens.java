// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import com.klikli_dev.principiamagica.content.stylus.world.PassageTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Lens of Passage:
 * - Solar (Anchor Step): teleports to a Travel Anchor. Right-click goes to the aimed anchor within 48/64/96 blocks by
 * collet; Shift+Right-Click opens the anchor chooser screen (256/512/unlimited by collet). Costs Solar light scaled by
 * distance and collet, charged only on success.
 * - Lunar (Moon-Step): short-range blink up to 12/15/18 blocks by collet through gaps or thin walls, never into
 * unloaded chunks, outside the world border or inside blocks, and charging only when a destination exists.
 */
public final class PassageLens {

    private static final int BLINK_BASE_COST = 35;
    private static final int BLINK_BASE_COOLDOWN = 24;
    public static final int ANCHOR_STEP_BASE_COOLDOWN = 10;

    private PassageLens() {
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, BlockPos pos, Direction face) {
        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        return switch (CastingStylusData.activeMode(stylus)) {
            case LUNAR -> moonStep(player, stylus, level);
            case SOLAR -> anchorStep(player, stylus, level);
        };
    }

    public static InteractionResult useInAir(ServerPlayer player, ItemStack stylus) {
        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        return switch (CastingStylusData.activeMode(stylus)) {
            case LUNAR -> moonStep(player, stylus, level);
            case SOLAR -> anchorStep(player, stylus, level);
        };
    }

    /**
     * Anchor Step: teleports to the aimed Travel Anchor within the collet's direct range.
     */
    public static InteractionResult anchorStep(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        BlockPos target = PassageTeleport.findAimedAnchor(level, player, PassageTeleport.directRange(collet));
        if (target == null) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.passage.no_target"));
            return InteractionResult.FAIL;
        }
        PassageTeleport.Result result = PassageTeleport.teleportSolar(player, stylus, target, false);
        if (!result.success()) {
            return InteractionResult.FAIL;
        }
        StylusHandle handle = CastingStylusData.handle(stylus);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(ANCHOR_STEP_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult moonStep(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        int cost = collet.scaleCost(BLINK_BASE_COST);
        if (!player.isCreative() && CastingStylusData.getLight(stylus, StylusLightMode.LUNAR) < cost) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.LUNAR.displayName()));
            return InteractionResult.FAIL;
        }

        double maxDist = collet.blinkDistance();
        Vec3 origin = player.position();
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-8) {
            look = new Vec3(0.0, 0.0, 1.0);
        } else {
            look = look.normalize();
        }

        Vec3 bestDest = null;
        int solidRun = 0;
        boolean passedSolid = false;
        double[] stepUps = {0.0, 0.5, 1.0};

        for (double dist = 1.5; dist <= maxDist; dist += 0.5) {
            // Blink from the feet along the look vector, so a horizontal blink keeps the current height.
            Vec3 base = origin.add(look.scale(dist));
            BlockPos candidatePos = BlockPos.containing(base);
            if (!level.isInWorldBounds(candidatePos) || !level.isLoaded(candidatePos)) {
                // Never blink into unloaded chunks or outside world bounds.
                break;
            }
            if (!level.getWorldBorder().isWithinBounds(candidatePos)) {
                break;
            }
            Vec3 chosen = null;
            boolean leftBorder = false;
            boolean steppedUp = false;
            for (double stepUp : stepUps) {
                Vec3 candidate = base.add(0.0, stepUp, 0.0);
                AABB playerBox = player.getBoundingBox().move(candidate.subtract(origin));
                if (!level.getWorldBorder().isWithinBounds(playerBox)) {
                    leftBorder = true;
                    break;
                }
                if (level.noCollision(player, playerBox)) {
                    chosen = candidate;
                    steppedUp = stepUp > 0.0;
                    break;
                }
            }
            if (leftBorder) {
                break;
            }
            if (chosen == null) {
                solidRun++;
                if (solidRun > 8) {
                    // Wall thicker than ~4 blocks stops the blink scan
                    break;
                }
                passedSolid = true;
            } else {
                solidRun = 0;
                bestDest = chosen;
                if (steppedUp || passedSolid) {
                    // Landed on a ledge or just past a thin wall
                    break;
                }
            }
        }

        if (bestDest == null) {
            // No destination: consume no light.
            return InteractionResult.FAIL;
        }

        if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.LUNAR, cost)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.LUNAR.displayName()));
            return InteractionResult.FAIL;
        }

        CastingStylusItem.sendPulse(player, origin.add(0.0, 0.1, 0.0), 0.9F, StylusLightMode.LUNAR.color(), 10, StylusVfxKind.RING);
        level.sendParticles(new DustParticleOptions(StylusLightMode.LUNAR.color(), 1.0F),
                origin.x, origin.y + 1.0, origin.z, 12, 0.3, 0.6, 0.3, 0.03);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.LUNAR.highlightColor()).size(0.09F).age(18),
                origin.x, origin.y + 1.0, origin.z, 6, 0.2, 0.45, 0.2, 0.01);
        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.isSleeping()) {
            player.stopSleeping();
        }
        boolean moved = player.teleportTo(level, bestDest.x, bestDest.y, bestDest.z, Set.of(),
                player.getYRot(), player.getXRot(), false);
        if (!moved) {
            if (!player.isCreative()) {
                CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, cost);
            }
            return InteractionResult.FAIL;
        }
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        CastingStylusItem.sendPulse(player, bestDest.add(0.0, 0.1, 0.0), 0.9F, StylusLightMode.LUNAR.color(), 10, StylusVfxKind.RING);
        level.sendParticles(new DustParticleOptions(StylusLightMode.LUNAR.color(), 1.0F),
                bestDest.x, bestDest.y + 1.0, bestDest.z, 12, 0.3, 0.6, 0.3, 0.03);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.LUNAR.highlightColor()).size(0.09F).age(18),
                bestDest.x, bestDest.y + 1.0, bestDest.z, 6, 0.2, 0.45, 0.2, 0.01);
        level.playSound(null, BlockPos.containing(bestDest), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.25F);
        level.playSound(null, BlockPos.containing(bestDest), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.45F);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(BLINK_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }
}
