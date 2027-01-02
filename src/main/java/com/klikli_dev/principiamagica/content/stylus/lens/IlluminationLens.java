// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.sight.SightPulse;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageStylusRevealPulse;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Lens of Illumination:
 * - Solar (Sun-Mote): places a floating, collisionless level-15 light block on a targeted face, or in mid-air ahead
 * when sneaking.
 * - Lunar (Revealing Pulse): highlights nearby ores, containers and suspicious blocks through walls for a few seconds
 * with a bounded scan and a short expanding pulse ring.
 */
public final class IlluminationLens {

    public static final double MOTE_BASE_RANGE = 4.0;
    public static final int MOTE_BASE_COST = 12;
    public static final int MOTE_BASE_COOLDOWN = 12;

    public static final double PULSE_BASE_RADIUS = 8.0;
    public static final int PULSE_BASE_DURATION = 100;
    public static final int PULSE_BASE_COST = 25;
    public static final int PULSE_BASE_COOLDOWN = 30;
    public static final int PULSE_SCAN_BUDGET = 8192;
    public static final int PULSE_MAX_TARGETS = 48;

    private IlluminationLens() {
    }

    public static double sunMoteRange(StylusCollet collet) {
        return MOTE_BASE_RANGE * collet.rangeMultiplier();
    }

    public static int revealRadius(StylusCollet collet) {
        return Math.max(1, (int) Math.ceil(PULSE_BASE_RADIUS * collet.rangeMultiplier()));
    }

    public static int revealDuration(StylusCollet collet) {
        return Math.max(1, Math.round(PULSE_BASE_DURATION * collet.potencyMultiplier()));
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos clickedPos, Direction face, boolean sneaking) {
        if (CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
            if (sneaking) {
                return castSunMoteMidAir(player, stylus, level);
            }
            return castSunMoteOnFace(player, stylus, level, clickedPos, face);
        }
        return castRevealingPulse(player, stylus, level);
    }

    public static InteractionResult use(ServerPlayer player, ItemStack stylus, ServerLevel level, boolean sneaking) {
        if (CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
            if (sneaking) {
                return castSunMoteMidAir(player, stylus, level);
            }
            return castSunMoteAtLookedBlock(player, stylus, level);
        }
        return castRevealingPulse(player, stylus, level);
    }

    public static InteractionResult castSunMoteOnFace(ServerPlayer player, ItemStack stylus, ServerLevel level,
                                                      BlockPos clickedPos, Direction face) {
        BlockState clicked = level.getBlockState(clickedPos);
        BlockPos target = !clicked.is(BlockRegistry.SUN_MOTE.get()) && clicked.canBeReplaced() && clicked.getFluidState().isEmpty()
                ? clickedPos : clickedPos.relative(face);
        return placeSunMote(player, stylus, level, target, face);
    }

    public static InteractionResult castSunMoteAtLookedBlock(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        double range = MOTE_BASE_RANGE * CastingStylusData.collet(stylus).rangeMultiplier();
        BlockHitResult hit = LensRaycast.clipBlock(level, player, range);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.FAIL;
        }
        return castSunMoteOnFace(player, stylus, level, hit.getBlockPos(), hit.getDirection());
    }

    public static InteractionResult castSunMoteMidAir(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        double range = sunMoteRange(collet);
        Vec3 from = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 to = from.add(look.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        BlockPos target;
        Direction face;
        if (hit.getType() == HitResult.Type.BLOCK) {
            face = hit.getDirection();
            BlockPos hitPos = hit.getBlockPos();
            Vec3 lookNorm = look.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 0.0, 1.0) : look.normalize();
            // The free cell in front of the obstruction along the look vector; fall back to the hit face adjacency.
            BlockPos front = BlockPos.containing(hit.getLocation().subtract(lookNorm.scale(0.05)));
            if (front.equals(hitPos)) {
                front = hitPos.relative(face);
            }
            BlockState frontState = level.getBlockState(front);
            if (!frontState.canBeReplaced() || !frontState.getFluidState().isEmpty()) {
                front = hitPos.relative(face);
            }
            target = front;
        } else {
            target = BlockPos.containing(to);
            face = Direction.orderedByNearest(player)[0];
        }
        return placeSunMote(player, stylus, level, target, face);
    }

    public static boolean canPlaceSunMote(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos target, Direction face) {
        if (!level.isLoaded(target)) {
            return false;
        }
        if (!player.mayBuild() || !player.mayUseItemAt(target, face, stylus) || !level.mayInteract(player, target)) {
            return false;
        }
        BlockState replacing = level.getBlockState(target);
        if (replacing.is(BlockRegistry.SUN_MOTE.get()) || !replacing.canBeReplaced()
                || !replacing.getFluidState().isEmpty()) {
            return false;
        }
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, target);
        BlockState against = level.getBlockState(target.relative(face.getOpposite()));
        BlockEvent.EntityPlaceEvent event = new BlockEvent.EntityPlaceEvent(snapshot, against, player);
        NeoForge.EVENT_BUS.post(event);
        return !event.isCanceled();
    }

    public static InteractionResult placeSunMote(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos target, Direction face) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        if (!canPlaceSunMote(player, stylus, level, target, face)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        int cost = collet.scaleCost(MOTE_BASE_COST);
        if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.SOLAR, cost)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.SOLAR.displayName()));
            return InteractionResult.FAIL;
        }

        BlockState state = BlockRegistry.SUN_MOTE.get().defaultBlockState();
        level.setBlock(target, state, Block.UPDATE_ALL);
        level.gameEvent(GameEvent.BLOCK_PLACE, target, GameEvent.Context.of(player, state));

        Vec3 center = Vec3.atCenterOf(target);
        CastingStylusItem.sendBeam(player, CastingStylusItem.stylusTip(player), center, StylusLightMode.SOLAR.color(), 6);
        CastingStylusItem.sendPulse(player, center, 0.55F, StylusLightMode.SOLAR.color(), 8, StylusVfxKind.RING);
        level.playSound(null, target, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.55F);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(MOTE_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult castRevealingPulse(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        int cost = collet.scaleCost(PULSE_BASE_COST);
        if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.LUNAR, cost)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.LUNAR.displayName()));
            return InteractionResult.FAIL;
        }

        int radius = revealRadius(collet);
        int duration = revealDuration(collet);
        SightPulse.Result result = SightPulse.find(level, player.blockPosition(), radius, PULSE_SCAN_BUDGET, PULSE_MAX_TARGETS);
        Networking.sendTo(player, MessageStylusRevealPulse.of(result.hits(), duration));

        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        CastingStylusItem.sendPulse(player, player.position().add(0.0, 0.1, 0.0), radius, StylusLightMode.LUNAR.color(), 14, StylusVfxKind.RING);
        level.sendParticles(new DustParticleOptions(StylusLightMode.LUNAR.color(), 1.1F),
                center.x, center.y, center.z, 24, radius * 0.18, 0.35, radius * 0.18, 0.04);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.LUNAR.highlightColor()).size(0.09F).age(26),
                center.x, center.y, center.z, 14, radius * 0.12, 0.25, radius * 0.12, 0.02);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.35F);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(PULSE_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }
}
