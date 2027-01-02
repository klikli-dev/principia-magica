// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * Shared block permission and protection checks for Casting Stylus effects: build permission, adventure mode,
 * spawn protection, world border and the cancellable NeoForge block events. Kept in the stylus package so all lenses
 * and anchor interactions enforce the same rules.
 */
public final class StylusBlockProtection {

    private StylusBlockProtection() {
    }

    /**
     * Checks whether the player may modify the block at {@code pos} at all: not a spectator, may build, not restricted
     * by adventure mode, inside the world border, loaded, and allowed by spawn protection and the level's interaction
     * rules.
     */
    public static boolean canEditBlock(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (player.isSpectator() || !player.mayBuild()) {
            return false;
        }
        if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
            return false;
        }
        if (!level.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }
        GameType gameType = player.gameMode.getGameModeForPlayer();
        if (player.blockActionRestricted(level, pos, gameType)) {
            return false;
        }
        return level.mayInteract(player, pos) && !level.getServer().isUnderSpawnProtection(level, pos, player);
    }

    /**
     * Checks whether the player may break the block, including the cancellable {@link BreakBlockEvent} and the vanilla
     * pre-cancel conditions (adventure restriction, game master blocks, item attack checks).
     */
    public static boolean canBreakBlock(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        if (!canEditBlock(player, level, pos)) {
            return false;
        }
        BreakBlockEvent event = CommonHooks.fireBlockBreak(level, player.gameMode.getGameModeForPlayer(), player, pos, state);
        return !event.isCanceled();
    }

    /**
     * Checks whether the player may place or replace the block, including the cancellable
     * {@link BlockEvent.EntityPlaceEvent}, matching how the Illumination lens guards its Sun-Mote placement.
     */
    public static boolean canPlaceBlock(ServerPlayer player, ServerLevel level, BlockPos pos, Direction face, ItemStack stack) {
        if (!canEditBlock(player, level, pos) || !player.mayUseItemAt(pos, face, stack)) {
            return false;
        }
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        BlockState against = level.getBlockState(pos.relative(face.getOpposite()));
        BlockEvent.EntityPlaceEvent event = new BlockEvent.EntityPlaceEvent(snapshot, against, player);
        NeoForge.EVENT_BUS.post(event);
        return !event.isCanceled();
    }
}
