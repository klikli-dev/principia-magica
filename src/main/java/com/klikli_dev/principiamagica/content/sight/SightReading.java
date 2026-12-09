// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.Readings.ReadResult;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.BlockTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.EntityTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.SlotTarget;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * The server side of a sight reading. The client names a target, and this class checks it: the player must have the Sight, the target must be
 * within reach, and a slot must belong to the menu the player has open. The item is then resolved here, from the world or the menu, and read by
 * the readings. The client's item is never trusted.
 */
public final class SightReading {

    /**
     * Blocks on top of the interaction range of the player, so that a target at the edge of the reach still counts.
     */
    public static final double REACH_MARGIN = 1.0D;

    /**
     * Volume of the page turn for a new reading. A soft cue, heard where the reader stands.
     */
    private static final float NEW_READING_VOLUME = 0.5F;

    private SightReading() {
    }

    /**
     * Reads the target for the player.
     *
     * @return empty if the reading was refused, a refused reading changes nothing. Otherwise the outcome of the readings reading.
     */
    public static Optional<ReadResult> read(ServerPlayer player, Target target) {
        if (!player.hasEffect(MobEffectRegistry.SIGHT)) {
            return Optional.empty();
        }

        Optional<ItemStack> stack = stackOf(player, target);
        if (stack.isEmpty()) {
            return Optional.empty();
        }

        ReadResult result = Readings.read(player, stack.get());
        if (result == ReadResult.NEW) {
            player.playSound(SoundEvents.BOOK_PAGE_TURN, NEW_READING_VOLUME, 1.0F);
        }
        Readings.announceNewReading(player, stack.get().getItem(), result);
        return Optional.of(result);
    }

    /**
     * @return the item of the target, or empty if the target is refused: out of reach, not there, or not in the open menu.
     */
    private static Optional<ItemStack> stackOf(ServerPlayer player, Target target) {
        return switch (target) {
            case BlockTarget block -> blockStack(player, block.pos());
            case EntityTarget entity -> entityStack(player, entity.entityId());
            case SlotTarget slot -> slotStack(player, slot.containerId(), slot.slotIndex());
        };
    }

    private static Optional<ItemStack> blockStack(ServerPlayer player, BlockPos pos) {
        if (!player.isWithinBlockInteractionRange(pos, REACH_MARGIN)) {
            return Optional.empty();
        }
        if (!(player.level() instanceof ServerLevel level) || level.getBlockState(pos).isAir()) {
            return Optional.empty();
        }
        return Optional.of(SightTargets.blockStack(level, pos));
    }

    private static Optional<ItemStack> entityStack(ServerPlayer player, int entityId) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }

        Entity entity = level.getEntity(entityId);
        if (entity == null || entity.isRemoved() || !player.isWithinEntityInteractionRange(entity, REACH_MARGIN)) {
            return Optional.empty();
        }
        return Optional.of(SightTargets.entityStack(entity));
    }

    private static Optional<ItemStack> slotStack(ServerPlayer player, int containerId, int slotIndex) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || slotIndex < 0 || slotIndex >= menu.slots.size()) {
            return Optional.empty();
        }
        if (!menu.stillValid(player)) {
            return Optional.empty();
        }
        return Optional.of(menu.getSlot(slotIndex).getItem());
    }
}
