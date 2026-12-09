// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.brush;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The scribe's brush, an early brass brush for excavating suspicious blocks about three times as fast as the vanilla brush.
 * <p>
 * Vanilla brushing is paced by the brushable block, which takes one brush every 10 ticks and needs 10 brushes, so 100 ticks per block.
 * This brush strokes every {@link #STROKE_INTERVAL_TICKS} ticks and clears the block's cooldown before each stroke,
 * which takes {@link #TICKS_PER_BLOCK} ticks per block. The cooldown is exposed by the access transformer.
 * The vanilla brush is not changed.
 * <p>
 * Because this is a {@link BrushItem}, the code that treats brushes as brushes, e.g. the scarab's visited sites, works with it unchanged.
 */
public class ScribesBrushItem extends BrushItem {

    /**
     * Durability of the brush. A brush loses one durability per block it finishes, not per stroke.
     */
    public static final int DURABILITY = 128;

    /**
     * Ticks between two strokes. The vanilla brush strokes every 10 ticks.
     */
    public static final int STROKE_INTERVAL_TICKS = 3;

    /**
     * Strokes needed to finish a block, the same as vanilla.
     */
    public static final int STROKES_TO_COMPLETE = 10;

    /**
     * Ticks to finish a block. The vanilla brush needs 100.
     */
    public static final int TICKS_PER_BLOCK = STROKE_INTERVAL_TICKS * STROKES_TO_COMPLETE;

    private static final float STROKE_VOLUME = 0.4F;
    private static final float STROKE_PITCH = 1.6F;
    private static final float FIND_VOLUME = 0.8F;

    public ScribesBrushItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int ticksRemaining) {
        if (ticksRemaining < 0 || !(livingEntity instanceof Player player)) {
            livingEntity.releaseUsingItem();
            return;
        }

        HitResult hitResult = ProjectileUtil.getHitResultOnViewVector(player, EntitySelector.CAN_BE_PICKED, player.blockInteractionRange());
        if (!(hitResult instanceof BlockHitResult blockHitResult) || hitResult.getType() != HitResult.Type.BLOCK) {
            livingEntity.releaseUsingItem();
            return;
        }

        int timeElapsed = this.getUseDuration(stack, livingEntity) - ticksRemaining + 1;
        if (timeElapsed % STROKE_INTERVAL_TICKS != 0) {
            return;
        }

        BlockPos pos = blockHitResult.getBlockPos();
        Vec3 hitLocation = blockHitResult.getLocation();
        // A faint gleam where the brush touches, and a soft brush sound.
        level.addParticle(ParticleTypes.END_ROD, hitLocation.x, hitLocation.y, hitLocation.z, 0.0, 0.02, 0.0);
        level.playSound(player, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, STROKE_VOLUME, STROKE_PITCH);

        if (level instanceof ServerLevel serverLevel && serverLevel.getBlockEntity(pos) instanceof BrushableBlockEntity) {
            boolean finished = stroke(serverLevel, player, pos, blockHitResult.getDirection(), stack);
            if (finished) {
                level.playSound(player, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, FIND_VOLUME, 1.0F);
                EquipmentSlot slot = livingEntity.getUsedItemHand() == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
                stack.hurtAndBreak(1, player, slot);
            }
        }
    }

    /**
     * Applies one stroke of a scribe's brush to the brushable block at {@code pos}. The block's cooldown is cleared first, so
     * the stroke is not refused for timing; the block's own brush count still decides when it is finished.
     *
     * @return true if this stroke finished the block
     */
    public static boolean stroke(ServerLevel level, LivingEntity user, BlockPos pos, Direction direction, ItemStack stack) {
        if (!(level.getBlockEntity(pos) instanceof BrushableBlockEntity brushable)) {
            return false;
        }
        brushable.coolDownEndsAtTick = 0L;
        return brushable.brush(level.getGameTime(), level, user, direction, stack);
    }
}
