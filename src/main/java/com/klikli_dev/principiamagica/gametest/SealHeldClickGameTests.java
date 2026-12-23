// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of a crouched right-click with a seal in hand on a block. A block no seal can be placed on, such as grass, opens the settings of the seal in
 * hand, and places nothing. A container a seal can go on places the seal on its side, and never opens the settings, on its top or bottom or at a
 * taken side. Without a crouch the click is the item's use as before.
 * <p>
 * The settings open sends a menu packet the mock player cannot receive, so the open is checked by catching that refusal, see
 * {@link #reachedSettingsOpen}, as the other seal click tests do. These tests use mock players, so they run in their own environment.
 */
public class SealHeldClickGameTests {

    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SEAL_POS = new BlockPos(5, 2, 0);
    private static final BlockPos GRASS_POS = new BlockPos(9, 2, 0);

    /**
     * Gives the player a seal in the main hand, and sets the crouch.
     */
    private static void holdSeal(ServerPlayer player, boolean crouching) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.CLAY_SEAL.get()));
        player.setShiftKeyDown(crouching);
    }

    /**
     * Dispatches the main hand's click on the block through the server's use of an item on a block, as the client's packet would.
     *
     * @return true if the click opened the seal's settings, which the mock player's refused menu packet shows
     */
    private static boolean dispatch(GameTestHelper helper, ServerPlayer player, BlockHitResult hit) {
        try {
            player.gameMode.useItemOn(player, helper.getLevel(), player.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, hit);
            return false;
        } catch (RuntimeException e) {
            if (reachedSettingsOpen(e)) {
                return true;
            }
            throw e;
        }
    }

    private static boolean reachedSettingsOpen(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().contains("advanced_open_screen")) {
                return true;
            }
        }
        return false;
    }

    /**
     * The hit on the top face of a block, at its centre, as a click on the block from above.
     */
    private static BlockHitResult topHit(GameTestHelper helper, BlockPos relative) {
        BlockPos absolute = helper.absolutePos(relative);
        return new BlockHitResult(Vec3.atCenterOf(absolute).add(0, 0.5, 0), Direction.UP, absolute, false);
    }

    /**
     * The hit on the east face of a block, at its centre, as a click on the block's side.
     */
    private static BlockHitResult eastHit(GameTestHelper helper, BlockPos relative) {
        BlockPos absolute = helper.absolutePos(relative);
        return new BlockHitResult(Vec3.atCenterOf(absolute).add(0.5, 0, 0), Direction.EAST, absolute, false);
    }

    /**
     * A crouched click with a seal in hand on grass opens the settings of the seal, and places nothing: the grass stays and the space above it is air.
     */
    public static void sealHeldSneakOnGrassOpensSettings(GameTestHelper helper) {
        helper.setBlock(GRASS_POS, Blocks.GRASS_BLOCK);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        holdSeal(player, true);

        boolean opened = dispatch(helper, player, topHit(helper, GRASS_POS));
        helper.assertTrue(opened, "A crouched click on grass should open the settings of the seal in hand");
        helper.assertTrue(helper.getBlockState(GRASS_POS.above()).isAir(), "The click should place nothing on the grass");
        helper.assertTrue(helper.getBlockState(GRASS_POS).is(Blocks.GRASS_BLOCK), "The grass should stay grass");
        helper.assertTrue(player.getMainHandItem().is(ItemRegistry.CLAY_SEAL.get()), "The seal should stay in the hand");
        helper.succeed();
    }

    /**
     * A crouched click on the side of a container places the seal, and does not open the settings.
     */
    public static void sealHeldSneakOnContainerSidePlacesSeal(GameTestHelper helper) {
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        helper.setBlock(SEAL_POS, Blocks.AIR);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        holdSeal(player, true);

        boolean opened = dispatch(helper, player, eastHit(helper, CHEST_POS));
        helper.assertTrue(!opened, "A crouched click on a container's side should place the seal, not open its settings");
        helper.assertTrue(helper.getBlockState(SEAL_POS).is(BlockRegistry.CLAY_SEAL.get()), "The seal should be placed on the container's side");
        helper.succeed();
    }

    /**
     * A crouched click on the top of a container does not open the settings. A seal cannot go on a top face, so nothing is placed either.
     */
    public static void sealHeldSneakOnContainerTopDoesNotOpen(GameTestHelper helper) {
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        holdSeal(player, true);

        boolean opened = dispatch(helper, player, topHit(helper, CHEST_POS));
        helper.assertTrue(!opened, "A crouched click on the top of a container should not open the settings");
        helper.assertTrue(helper.getBlockState(CHEST_POS.above()).isAir(), "No seal can be placed on a top face");
        helper.succeed();
    }

    /**
     * A crouched click on a container's side that a seal already takes does not open the settings, and places no second seal.
     */
    public static void sealHeldSneakOnOccupiedContainerSideDoesNotOpen(GameTestHelper helper) {
        SealSettingsGameTests.sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);
        holdSeal(player, true);

        boolean opened = dispatch(helper, player, eastHit(helper, CHEST_POS));
        helper.assertTrue(!opened, "A crouched click on a taken side should not open the settings");
        helper.assertTrue(helper.getBlockState(SEAL_POS).getBlock() instanceof SealBlock, "The seal already placed should stay");
        helper.assertTrue(helper.getBlockState(SEAL_POS.relative(Direction.EAST)).isAir(), "No second seal should be placed");
        helper.succeed();
    }

    /**
     * Without a crouch, a click on grass with a seal in hand does not open the settings and places nothing.
     */
    public static void sealHeldNotSneakingOnGrassDoesNotOpen(GameTestHelper helper) {
        helper.setBlock(GRASS_POS, Blocks.GRASS_BLOCK);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        holdSeal(player, false);

        boolean opened = dispatch(helper, player, topHit(helper, GRASS_POS));
        helper.assertTrue(!opened, "A click without a crouch should not open the settings");
        helper.assertTrue(helper.getBlockState(GRASS_POS.above()).isAir(), "A click on grass without a crouch should place nothing");
        helper.succeed();
    }

    /**
     * A crouched click on a placed seal keeps the use the item has everywhere else, which places nothing here: the seal's settings are not opened by
     * the block click, and the seal does not take a second seal on its face.
     */
    public static void sealHeldSneakOnPlacedSealIsUnchanged(GameTestHelper helper) {
        SealSettingsGameTests.sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);
        holdSeal(player, true);

        boolean opened = dispatch(helper, player, eastHit(helper, SEAL_POS));
        helper.assertTrue(!opened, "A crouched click on a placed seal should not open the settings of the seal in hand");
        helper.assertTrue(helper.getBlockState(SEAL_POS.relative(Direction.EAST)).isAir(),
                "A crouched click on a placed seal should place nothing on its face");
        helper.succeed();
    }
}
