// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The decisions a click on a seal makes, kept apart from the packets and the block classes so they can be tested without a client.
 * <ul>
 *     <li>A stylus click on a seal opens its settings when no golem is selected, and acts on the container behind it when one is.</li>
 *     <li>Any other use of a seal is forwarded to the container behind it, with the hit on the face the seal covers.</li>
 *     <li>A forwarded click, like a stylus click on the container, must pass the same checks as a click on the container itself: the level's
 *     interaction check for the container's position, and the NeoForge right-click event for that position. A seal may stand just outside a
 *     protected area while its container stands inside it.</li>
 * </ul>
 */
public final class SealClicks {

    private SealClicks() {
    }

    /**
     * What a stylus click on a seal does.
     */
    public enum StylusOutcome {
        /**
         * The block is not a seal: the stylus click is handled as a click on any block.
         */
        NOT_A_SEAL,
        /**
         * No golem is selected: the click opens the seal's settings.
         */
        OPEN_SETTINGS,
        /**
         * A golem is selected: the click acts on the container behind the seal.
         */
        ACT_ON_CONTAINER
    }

    /**
     * @return what a stylus click does on a block, given whether the block is a seal and whether a golem is selected on the stylus
     */
    public static StylusOutcome stylusOnBlock(boolean onSeal, boolean golemSelected) {
        if (!onSeal) {
            return StylusOutcome.NOT_A_SEAL;
        }

        return golemSelected ? StylusOutcome.ACT_ON_CONTAINER : StylusOutcome.OPEN_SETTINGS;
    }

    /**
     * @return the block the seal at the position is mounted on, the one on the opposite side of its facing
     */
    public static BlockPos supportOf(BlockPos sealPos, Direction facing) {
        return sealPos.relative(facing.getOpposite());
    }

    /**
     * The hit a forwarded click uses: on the container, on the face the seal covers, which is the seal's facing.
     */
    public static BlockHitResult supportHit(BlockPos sealPos, Direction facing, BlockHitResult hit) {
        return new BlockHitResult(hit.getLocation(), facing, supportOf(sealPos, facing), hit.isInside());
    }

    /**
     * Checks a click on the container position before it is forwarded to the container. The level's interaction check decides first, then the
     * NeoForge right-click event, which protection mods cancel, is fired for the container's position.
     *
     * @return true if the click on the container may go ahead
     */
    public static boolean mayForward(Level level, Player player, InteractionHand hand, BlockHitResult containerHit) {
        BlockPos container = containerHit.getBlockPos();
        if (!level.mayInteract(player, container)) {
            return false;
        }

        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(player, hand, container, containerHit);
        NeoForge.EVENT_BUS.post(event);
        return !event.isCanceled();
    }
}
