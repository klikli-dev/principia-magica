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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The decisions a click on a seal makes, kept apart from the packets and the block classes so they can be tested without a client.
 * <ul>
 *     <li>A stylus click on a seal always acts on the container behind it, see the stylus. The stylus never opens a seal's settings.</li>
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
     * Checks the opening of a placed seal's settings: the seal's own position and the container behind it must both allow the click, the same
     * checks a forwarded click gets, so a claim that blocks interaction also blocks the settings.
     *
     * @return true if the settings may be opened
     */
    public static boolean mayOpenSettings(Level level, Player player, InteractionHand hand, BlockPos sealPos, Direction facing) {
        BlockHitResult sealHit = new BlockHitResult(Vec3.atCenterOf(sealPos), facing, sealPos, false);
        return mayForward(level, player, hand, sealHit) && mayForward(level, player, hand, supportHit(sealPos, facing, sealHit));
    }

    /**
     * Checks the opening of a placed seal's settings from a click whose right-click event on the seal has already been posted and has passed, see
     * {@link SealBlock#onRightClickBlock}. The seal's own event is not posted again, since that would be the event being handled; the level's check
     * for the seal and the container behind it are made as in {@link #mayOpenSettings}.
     *
     * @return true if the settings may be opened
     */
    public static boolean mayOpenSettingsAfterClick(Level level, Player player, InteractionHand hand, BlockPos sealPos, Direction facing) {
        if (!level.mayInteract(player, sealPos)) {
            return false;
        }

        BlockHitResult sealHit = new BlockHitResult(Vec3.atCenterOf(sealPos), facing, sealPos, false);
        return mayForward(level, player, hand, supportHit(sealPos, facing, sealHit));
    }

    /**
     * Whether a crouched click with a seal in hand, on this block, opens the seal's settings instead of placing the seal. It does for a block that
     * no seal can be placed on, such as grass. A block with an item handler on a horizontal side is a container a seal can go on, so the click never
     * opens the settings there, even when this particular click cannot place the seal: the top or bottom face, or a side that is taken. A click on a
     * placed seal is not decided here: it keeps the use the item has everywhere else.
     *
     * @return true if the click opens the settings of the seal in hand
     */
    public static boolean opensHeldSettingsOn(Level level, BlockPos clicked) {
        if (level.getBlockState(clicked).getBlock() instanceof SealBlock) {
            return false;
        }

        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getCapability(Capabilities.Item.BLOCK, clicked, side) != null) {
                return false;
            }
        }
        return true;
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
