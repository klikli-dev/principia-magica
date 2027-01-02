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
import com.klikli_dev.principiamagica.content.stylus.world.StylusBlockProtection;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lens of Cleaving:
 * - Solar (Smelting Beam): continuous mining ray that auto-smelts drops.
 * - Lunar (Silk Beam): continuous mining ray that applies Silk Touch and teleports drops to inventory.
 */
public final class CleavingLens {

    private static final Map<UUID, MiningState> MINING = new ConcurrentHashMap<>();
    /** Absorbs IEEE-754 float rounding (e.g. 0.99999994F) so mining never takes an extra tick compared with vanilla. */
    private static final float PROGRESS_EPSILON = 1.0E-5F;

    private record MiningState(ResourceKey<Level> dimension, int breakerId, BlockPos pos, float progress) {
    }

    private CleavingLens() {
    }

    public static void stop(ServerPlayer player) {
        clearPlayer(player, null);
    }

    public static void clearProgress(ServerPlayer player) {
        clearPlayer(player, null);
    }

    /**
     * Clears the player's mining progress and its crack overlay, on the given old level when the player already left it.
     */
    public static void clearPlayer(ServerPlayer player, @Nullable ServerLevel oldLevel) {
        MiningState prev = MINING.remove(player.getUUID());
        if (prev == null) {
            return;
        }
        ServerLevel target = oldLevel;
        if (target == null && player.level() instanceof ServerLevel current && current.dimension().equals(prev.dimension())) {
            target = current;
        }
        if (target == null && player.level() instanceof ServerLevel current) {
            target = current.getServer().getLevel(prev.dimension());
        }
        if (player.level() instanceof ServerLevel current && current.dimension().equals(prev.dimension())) {
            CastingStylusItem.sendCutStage(player, prev.pos(), -1);
        }
    }

    public static void tick(ServerPlayer player, ItemStack stylus, int elapsedTicks, LensChannels.Session session) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        StylusLightMode mode = CastingStylusData.activeMode(stylus);

        double range = StylusLensBalance.cleavingRange(stylus);
        BlockHitResult hit = LensRaycast.clipBlock(level, player, range);
        if (hit.getType() != HitResult.Type.BLOCK) {
            clearPlayer(player, null);
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        float destroySpeed = state.getDestroySpeed(level, pos);
        if (state.isAir() || destroySpeed < 0.0F) {
            clearPlayer(player, null);
            return;
        }
        if (!StylusBlockProtection.canEditBlock(player, level, pos)) {
            clearPlayer(player, null);
            return;
        }
        if (WardedBlocksData.isWarded(level, pos) && !player.isCreative()) {
            WardedBlocksData.onWardStopped(level, pos, hit.getDirection(), hit.getLocation());
            clearPlayer(player, null);
            return;
        }

        ItemStack tool = createVirtualTool(level, collet, mode == StylusLightMode.LUNAR);
        if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) {
            clearPlayer(player, null);
            return;
        }

        // The ray mines this block only while the tick cost can be paid.
        if (elapsedTicks % StylusLensBalance.CLEAVING_TICK_COST_INTERVAL == 0) {
            if (!chargeLight(player, stylus, mode, collet, session, StylusLensBalance.CLEAVING_TICK_COST)) {
                LensChannels.reportStarved(player, session, mode);
                clearPlayer(player, null);
                return;
            }
        }
        LensChannels.clearWeak(session);

        MiningState prev = MINING.get(player.getUUID());
        float progress = (prev != null && prev.pos().equals(pos)) ? prev.progress() : 0.0F;
        int previousStage = -1;
        if (prev != null && !prev.pos().equals(pos)) {
            CastingStylusItem.sendCutStage(player, prev.pos(), -1);
        } else if (prev != null) {
            previousStage = Mth.clamp((int) (prev.progress() * 10.0F), 0, 9);
        }

        float speedPerTick = (StylusLensBalance.CLEAVING_BASE_SPEED * collet.potencyMultiplier()
                / handle.castCooldownMultiplier()) / Math.max(0.2F, destroySpeed);
        progress += speedPerTick;

        if (progress >= 1.0F - PROGRESS_EPSILON) {
            if (!chargeLight(player, stylus, mode, collet, session, StylusLensBalance.CLEAVING_BREAK_COST)) {
                LensChannels.reportStarved(player, session, mode);
                clearPlayer(player, null);
                return;
            }
            CastingStylusItem.sendCutStage(player, pos, -1);
            MINING.remove(player.getUUID());
            breakWithMode(level, player, pos, state, mode, tool);
        } else {
            MINING.put(player.getUUID(), new MiningState(level.dimension(), player.getId(), pos.immutable(), progress));
            int stage = Mth.clamp((int) (progress * 10.0F), 0, 9);
            if (stage != previousStage) {
                CastingStylusItem.sendCutStage(player, pos, stage);
            }
        }
    }

    /**
     * Charges whole Ka using the collet's exact discount by carrying prepaid hundredths of a Ka in the active channel.
     * Prepaying (ceiling) guarantees total cost stays within 1 Ka of the exact discounted sum and that resetting the
     * session on stop, lens/mode switch or collet change can never grant free mining.
     */
    private static boolean chargeLight(ServerPlayer player, ItemStack stylus, StylusLightMode mode,
                                       StylusCollet collet, LensChannels.Session session, int baseCost) {
        if (session.cleavingCollet != collet) {
            session.cleavingCollet = collet;
            session.cleavingCreditHundredths = 0;
        }
        int costHundredths = baseCost * Math.round(collet.costMultiplier() * 100.0F);
        int netHundredths = costHundredths - session.cleavingCreditHundredths;
        int wholeKa = netHundredths > 0 ? (netHundredths + 99) / 100 : 0;
        if (!player.isCreative() && wholeKa > 0 && !CastingStylusData.consumeLight(stylus, mode, wholeKa)) {
            return false;
        }
        session.cleavingCreditHundredths = wholeKa * 100 - netHundredths;
        return true;
    }

    /**
     * Breaks {@code pos} using Cleaving's Solar (auto-smelt) or Lunar (Silk Touch + direct-to-inventory) mode.
     * Exposed for gametests and direct reuse.
     */
    public static boolean breakWithMode(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state,
                                        StylusLightMode mode, ItemStack tool) {
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (!StylusBlockProtection.canBreakBlock(player, level, pos, state)) {
            return false;
        }
        if (WardedBlocksData.isWarded(level, pos) && !player.isCreative()) {
            return false;
        }
        if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) {
            return false;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        Set<Integer> existingItems = existingItemIds(level, pos);
        BlockState adjustedState = state.getBlock().playerWillDestroy(level, pos, state, player);

        List<ItemStack> drops = new ArrayList<>();
        if (!player.preventsBlockDrops()) {
            drops.addAll(Block.getDrops(adjustedState, level, pos, blockEntity, player, tool));
        }

        WardedBlocksData.of(level).unward(level, pos);
        // A creative break of a warded block clears the ward; the block change hook would clear it as well.
        boolean removed = adjustedState.onDestroyedByPlayer(level, pos, player, tool, true, level.getFluidState(pos));
        if (removed) {
            adjustedState.getBlock().destroy(level, pos, adjustedState);
        }
        // Block entity contents and special playerWillDestroy drops (chest contents, lamp libations, ...) are spawned
        // by the level while the block is removed; collect them straight into the stylus inventory as well.
        drops.addAll(collectSpawnedDrops(level, pos, existingItems));

        if (mode == StylusLightMode.SOLAR) {
            float xpTotal = 0.0F;
            for (ItemStack drop : drops) {
                Optional<RecipeHolder<SmeltingRecipe>> smelt = level.recipeAccess()
                        .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(drop), level);
                if (smelt.isPresent()) {
                    SmeltingRecipe recipe = smelt.get().value();
                    ItemStack smelted = recipe.assemble(new SingleRecipeInput(drop));
                    if (!smelted.isEmpty()) {
                        smelted.setCount(smelted.getCount() * drop.getCount());
                        collectDrop(level, player, smelted);
                        xpTotal += recipe.experience() * drop.getCount();
                        continue;
                    }
                }
                collectDrop(level, player, drop);
            }
            awardExperience(level, pos, xpTotal);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.5F);
        } else {
            for (ItemStack drop : drops) {
                collectDrop(level, player, drop);
            }
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.45F, 1.4F);
        }

        Vec3 centre = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), centre.x, centre.y, centre.z,
                18, 0.28, 0.28, 0.28, 0.12);
        level.sendParticles(new DustParticleOptions(mode.color(), 0.9F), centre.x, centre.y, centre.z,
                8, 0.3, 0.3, 0.3, 0.02);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | mode.highlightColor()).size(0.06F).age(12),
                centre.x, centre.y, centre.z, 10, 0.3, 0.3, 0.3, 0.05);
        CastingStylusItem.sendPulse(player, centre, 0.62F, mode.highlightColor(), 6, StylusVfxKind.RING);
        return true;
    }

    public static ItemStack createVirtualTool(ServerLevel level, StylusCollet collet, boolean silkTouch) {
        Item pick = switch (collet) {
            case BRASS -> Items.IRON_PICKAXE;
            case GLAZED -> Items.DIAMOND_PICKAXE;
            case LAPIS -> Items.NETHERITE_PICKAXE;
        };
        ItemStack tool = new ItemStack(pick);
        if (silkTouch) {
            Holder<Enchantment> silk = level.registryAccess()
                    .lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.SILK_TOUCH);
            tool.enchant(silk, 1);
        }
        return tool;
    }

    private static Set<Integer> existingItemIds(ServerLevel level, BlockPos pos) {
        Set<Integer> ids = new HashSet<>();
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, dropCaptureArea(pos))) {
            ids.add(entity.getId());
        }
        return ids;
    }

    private static List<ItemStack> collectSpawnedDrops(ServerLevel level, BlockPos pos, Set<Integer> existingItems) {
        List<ItemStack> drops = new ArrayList<>();
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, dropCaptureArea(pos))) {
            if (existingItems.contains(entity.getId())) {
                continue;
            }
            ItemStack stack = entity.getItem().copy();
            entity.discard();
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        return drops;
    }

    private static AABB dropCaptureArea(BlockPos pos) {
        return new AABB(pos).inflate(0.25, 1.25, 0.25);
    }

    /**
     * Awards smelting experience with the furnace's random rounding of the fractional part.
     */
    private static void awardExperience(ServerLevel level, BlockPos pos, float xpTotal) {
        int xpReward = Mth.floor(xpTotal);
        float xpFraction = Mth.frac(xpTotal);
        if (xpFraction != 0.0F && level.getRandom().nextFloat() < xpFraction) {
            xpReward++;
        }
        if (xpReward > 0) {
            ExperienceOrb.award(level, Vec3.atCenterOf(pos), xpReward);
        }
    }

    /**
     * Puts the drop into the player's inventory and drops whatever does not fit at the player.
     */
    private static void collectDrop(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack));
        }
    }
}
