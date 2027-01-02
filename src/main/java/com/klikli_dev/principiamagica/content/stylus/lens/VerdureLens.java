// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.golem.job.farming.crop.CropHandler;
import com.klikli_dev.principiamagica.content.golem.job.farming.crop.CropHandlers;
import com.klikli_dev.principiamagica.content.golem.job.farming.crop.HarvestResult;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import com.klikli_dev.principiamagica.content.stylus.world.StylusBlockProtection;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockGuard;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lens of Verdure:
 * - Solar (Sun-Bloom): an area bone-meal pulse over crops, saplings and plants, 3x3 at Brass and growing with the
 * collet. Costs no light if nothing could grow.
 * - Lunar (Reaping Arc): harvests mature crops in a radius that grows with the collet, replants them by consuming a
 * seed from the drops or the caster's inventory, and collects the drops into the inventory.
 */
public final class VerdureLens {

    public static final double BASE_TARGET_RANGE = 8.0;
    public static final int BLOOM_BASE_COST = 20;
    public static final int BLOOM_BASE_COOLDOWN = 15;
    public static final double REAP_BASE_RADIUS = 3.0;
    public static final int REAP_BASE_COST = 25;
    public static final int REAP_BASE_COOLDOWN = 20;

    private record ReapTarget(BlockPos pos, CropHandler handler) {
    }

    private VerdureLens() {
    }

    /**
     * The square XZ radius of Sun-Bloom: 3x3 for Brass, 5x5 for Glazed and 7x7 for Lapis.
     */
    public static int bloomRadius(StylusCollet collet) {
        return switch (collet) {
            case BRASS -> 1;
            case GLAZED -> 2;
            case LAPIS -> 3;
        };
    }

    public static double reapRadius(StylusCollet collet) {
        return REAP_BASE_RADIUS * collet.rangeMultiplier();
    }

    public static InteractionResult useOn(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos clickedPos, boolean sneaking) {
        if (CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
            return castSunBloom(player, stylus, level, clickedPos);
        }
        return castReapingArc(player, stylus, level, clickedPos);
    }

    public static InteractionResult use(ServerPlayer player, ItemStack stylus, ServerLevel level, boolean sneaking) {
        BlockPos centre = resolveCentre(player, stylus, level);
        if (CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR) {
            return castSunBloom(player, stylus, level, centre);
        }
        return castReapingArc(player, stylus, level, centre);
    }

    private static BlockPos resolveCentre(ServerPlayer player, ItemStack stylus, ServerLevel level) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        BlockHitResult hit = LensRaycast.clipBlock(level, player, BASE_TARGET_RANGE * collet.rangeMultiplier());
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos();
        }
        return player.blockPosition();
    }

    public static InteractionResult castSunBloom(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos centre) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        int radius = bloomRadius(collet);
        RandomSource random = level.getRandom();
        List<BlockPos> targets = new ArrayList<>();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = centre.offset(dx, dy, dz);
                    if (WardedBlocksData.isWarded(level, pos)) {
                        continue;
                    }
                    if (!StylusBlockProtection.canPlaceBlock(player, level, pos, Direction.UP, stylus)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof BonemealableBlock bonemealable
                            && bonemealable.isValidBonemealTarget(level, pos, state)
                            && bonemealable.isBonemealSuccess(level, random, pos, state)) {
                        targets.add(pos.immutable());
                    }
                }
            }
        }
        if (targets.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.nothing_to_grow"));
            level.playSound(null, player.blockPosition(), SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 0.5F, 0.8F);
            return InteractionResult.FAIL;
        }
        int cost = collet.scaleCost(BLOOM_BASE_COST);
        if (!player.isCreative() && CastingStylusData.getLight(stylus, StylusLightMode.SOLAR) < cost) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.SOLAR.displayName()));
            return InteractionResult.FAIL;
        }

        int applications = collet.potencyMultiplier() >= 1.5F ? 2 : 1;
        int grown = 0;
        for (BlockPos pos : targets) {
            int targetGrown = 0;
            for (int i = 0; i < applications; i++) {
                if (WardedBlocksData.isWarded(level, pos)
                        || !StylusBlockProtection.canPlaceBlock(player, level, pos, Direction.UP, stylus)) {
                    break;
                }
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof BonemealableBlock bonemealable)
                        || !bonemealable.isValidBonemealTarget(level, pos, state)) {
                    break;
                }
                if (!bonemealable.isBonemealSuccess(level, random, pos, state)) {
                    continue;
                }
                WardedBlockGuard.pushAreaGrowth(level);
                try {
                    bonemealable.performBonemeal(level, random, pos, state);
                } finally {
                    WardedBlockGuard.popAreaGrowth(level);
                }
                level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
                targetGrown++;
            }
            if (targetGrown > 0) {
                grown += targetGrown;
                Vec3 at = Vec3.atCenterOf(pos).add(0.0, 0.2, 0.0);
                level.sendParticles(new DustParticleOptions(StylusLightMode.SOLAR.highlightColor(), 0.9F),
                        at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.015);
                level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.SOLAR.highlightColor()).size(0.075F).age(18),
                        at.x, at.y, at.z, 3, 0.18, 0.18, 0.18, 0.01);
            }
        }
        if (grown <= 0) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.nothing_to_grow"));
            level.playSound(null, player.blockPosition(), SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 0.5F, 0.8F);
            return InteractionResult.FAIL;
        }
        if (!player.isCreative()) {
            CastingStylusData.consumeLight(stylus, StylusLightMode.SOLAR, cost);
        }

        Vec3 center = Vec3.atCenterOf(centre);
        CastingStylusItem.sendBeam(player, CastingStylusItem.stylusTip(player), center, StylusLightMode.SOLAR.color(), 6);
        CastingStylusItem.sendPulse(player, center, radius + 0.55F, StylusLightMode.SOLAR.color(), 12, StylusVfxKind.RING);
        level.sendParticles(new DustParticleOptions(StylusLightMode.SOLAR.color(), 1.0F),
                center.x, center.y + 0.3, center.z, 16, radius * 0.35, 0.25, radius * 0.35, 0.03);
        level.playSound(null, centre, SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 0.85F, 1.05F);
        level.playSound(null, centre, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.25F);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(BLOOM_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult castReapingArc(ServerPlayer player, ItemStack stylus, ServerLevel level, BlockPos centre) {
        if (CastingStylusItem.isOnCooldown(player, stylus)) {
            return InteractionResult.FAIL;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        double radius = reapRadius(collet);
        double radiusSqr = radius * radius;
        int ceil = (int) Math.ceil(radius);
        List<ReapTarget> targets = new ArrayList<>();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -ceil; dx <= ceil; dx++) {
                for (int dz = -ceil; dz <= ceil; dz++) {
                    if (dx * dx + dz * dz > radiusSqr) {
                        continue;
                    }
                    BlockPos pos = centre.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    Optional<CropHandler> handler = CropHandlers.find(state);
                    if (handler.isEmpty() || !handler.get().isHarvestable(level, pos, state)) {
                        continue;
                    }
                    if (!canReapAt(level, player, pos)) {
                        continue;
                    }
                    targets.add(new ReapTarget(pos.immutable(), handler.get()));
                }
            }
        }
        if (targets.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.nothing_to_reap"));
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.45F, 0.8F);
            return InteractionResult.FAIL;
        }
        int cost = collet.scaleCost(REAP_BASE_COST);
        if (!player.isCreative() && !CastingStylusData.consumeLight(stylus, StylusLightMode.LUNAR, cost)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                    StylusLightMode.LUNAR.displayName()));
            return InteractionResult.FAIL;
        }

        int harvested = 0;
        for (ReapTarget target : targets) {
            BlockPos pos = target.pos();
            BlockState state = level.getBlockState(pos);
            Optional<CropHandler> currentHandler = CropHandlers.find(state);
            if (currentHandler.isEmpty() || !currentHandler.get().isHarvestable(level, pos, state)
                    || !canReapAt(level, player, pos)
                    || !StylusBlockProtection.canBreakBlock(player, level, pos, state)) {
                continue;
            }
            Optional<Item> seed = currentHandler.get().seedFor(level, pos, state);
            if (player.isCreative() && WardedBlocksData.isWarded(level, pos)) {
                WardedBlocksData.of(level).unward(level, pos);
            }
            HarvestResult result = currentHandler.get().harvest(level, pos, state, player);
            List<ItemStack> drops = new ArrayList<>(result.drops());
            if (result.removed() && seed.isPresent()) {
                replant(level, pos, seed.get(), player, drops, stylus);
            }
            for (ItemStack drop : drops) {
                collectDrop(level, player, drop);
            }
            harvested++;
            Vec3 at = Vec3.atCenterOf(pos);
            level.sendParticles(new DustParticleOptions(StylusLightMode.LUNAR.highlightColor(), 0.85F),
                    at.x, at.y + 0.2, at.z, 5, 0.2, 0.2, 0.2, 0.015);
            level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.LUNAR.highlightColor()).size(0.07F).age(16),
                    at.x, at.y + 0.2, at.z, 3, 0.18, 0.18, 0.18, 0.01);
        }
        if (harvested <= 0) {
            if (!player.isCreative()) {
                CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, cost);
            }
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.nothing_to_reap"));
            return InteractionResult.FAIL;
        }

        Vec3 center = Vec3.atCenterOf(centre);
        CastingStylusItem.sendBeam(player, CastingStylusItem.stylusTip(player), center, StylusLightMode.LUNAR.color(), 6);
        CastingStylusItem.sendPulse(player, center, (float) radius, StylusLightMode.LUNAR.color(), 14, StylusVfxKind.RING);
        level.sendParticles(new DustParticleOptions(StylusLightMode.LUNAR.color(), 1.0F),
                center.x, center.y + 0.25, center.z, 18, (float) radius * 0.35, 0.25, (float) radius * 0.35, 0.03);
        level.playSound(null, centre, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.75F, 1.3F);
        level.playSound(null, centre, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.5F, 1.35F);
        player.getCooldowns().addCooldown(stylus, handle.scaleCooldown(REAP_BASE_COOLDOWN));
        return InteractionResult.SUCCESS;
    }

    private static boolean canReapAt(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return canAffectWard(level, pos, player) && canAffectWard(level, pos.below(), player)
                && StylusBlockProtection.canEditBlock(player, level, pos);
    }

    private static boolean canAffectWard(ServerLevel level, BlockPos pos, ServerPlayer player) {
        return !WardedBlocksData.isWarded(level, pos) || player.isCreative();
    }

    /**
     * Consumes one seed from the harvest drops, or from the player's inventory when the drops have none, then plants
     * it back at the harvested position. Creative players replant without consuming a seed.
     */
    private static boolean replant(ServerLevel level, BlockPos pos, Item seed, ServerPlayer player, List<ItemStack> drops,
                                    ItemStack stylus) {
        if (!(seed instanceof BlockItem blockItem)) {
            return false;
        }
        BlockState plant = blockItem.getBlock().defaultBlockState();
        if (!level.getBlockState(pos).canBeReplaced() || !plant.canSurvive(level, pos)
                || !StylusBlockProtection.canPlaceBlock(player, level, pos, Direction.UP, stylus)) {
            return false;
        }
        if (!player.isCreative()) {
            boolean consumed = consumeSeedFromDrops(drops, seed) || consumeSeedFromInventory(player, seed);
            if (!consumed) {
                return false;
            }
        }
        level.setBlock(pos, plant, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.8F, 1.0F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, plant));
        return true;
    }

    private static boolean consumeSeedFromDrops(List<ItemStack> drops, Item seed) {
        for (int i = 0; i < drops.size(); i++) {
            ItemStack stack = drops.get(i);
            if (!stack.isEmpty() && stack.is(seed)) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    drops.remove(i);
                }
                return true;
            }
        }
        return false;
    }

    private static boolean consumeSeedFromInventory(ServerPlayer player, Item seed) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(seed)) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    player.getInventory().setItem(i, ItemStack.EMPTY);
                }
                return true;
            }
        }
        return false;
    }

    private static void collectDrop(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack));
        }
    }
}
