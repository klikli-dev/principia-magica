// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.coffer.CofferBlock;
import com.klikli_dev.principiamagica.content.coffer.CofferTier;
import com.klikli_dev.principiamagica.content.seal.SealClicks;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealTarget;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The decisions behind a click on a seal, tested apart from the packets: which stylus clicks open settings and which act on the container, where
 * a forwarded click lands, and that a forwarded click is checked for the container's own position, so a protection that cancels the right-click
 * event there stops it.
 * <p>
 * Opening a container through a seal needs a menu packet, which the mock player cannot receive. These tests check the target of the forwarded
 * click, and the container it reaches, instead.
 */
public class SealClickGameTests {
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SEAL_POS = new BlockPos(5, 2, 0);

    /**
     * Cancels the right-click event at the position the test sets, the way a protection mod does. Registered once, and inert while no position is set.
     */
    static final class ProtectionProbe {
        static volatile BlockPos denied;

        static {
            NeoForge.EVENT_BUS.addListener(ProtectionProbe::onRightClick);
        }

        private ProtectionProbe() {
        }

        static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
            if (event.getPos().equals(denied)) {
                event.setCanceled(true);
            }
        }

        /**
         * Loads the probe, which registers its listener. Called by each test that relies on it.
         */
        static void install() {
        }
    }

    private static void sealOnChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        SealGameTests.seal(helper, SEAL_POS, Direction.EAST, SealConfig.DEFAULT);
    }

    /**
     * A stylus click on a seal never opens its settings. With no golem selected it fails the way a click on the bare container does, and the
     * player keeps the screen they had.
     */
    public static void stylusNeverOpensSettings(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        BlockPos seal = helper.absolutePos(SEAL_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(seal), Direction.EAST, seal, false);

        InteractionResult result = ItemRegistry.COPPER_STYLUS.get().useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stylus, hit));
        helper.assertTrue(result == InteractionResult.FAIL, "Without a golem the stylus click on a seal should fail like on a container, it is " + result);
        helper.assertTrue(!(player.containerMenu instanceof SealMenu), "A stylus click should never open the seal's settings, menu is " + player.containerMenu);
        helper.succeed();
    }

    /**
     * The container of a seal is the neighbour on the opposite side of its facing, for every horizontal facing, and the forwarded hit is on the face the seal covers.
     */
    public static void forwardedClickReachesTheContainerBehindTheSeal(GameTestHelper helper) {
        BlockPos seal = helper.absolutePos(SEAL_POS);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos support = SealClicks.supportOf(seal, facing);
            helper.assertTrue(support.equals(seal.relative(facing.getOpposite())), "The support of a seal facing " + facing + " should be behind it");

            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(seal), facing, seal, false);
            BlockHitResult forwarded = SealClicks.supportHit(seal, facing, hit);
            helper.assertTrue(forwarded.getBlockPos().equals(support), "The forwarded hit should be on the container");
            helper.assertTrue(forwarded.getDirection() == facing, "The forwarded hit should be on the face the seal covers, " + facing);
        }
        helper.succeed();
    }

    /**
     * A forwarded click on a container is refused when the right-click event is cancelled at the container's position. The seal's own
     * position is not cancelled, so only the container check can stop it. The chest stays closed and the seal consumes the click.
     */
    public static void protectionAtTheContainerStopsForwardedClick(GameTestHelper helper) {
        ProtectionProbe.install();
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);

        BlockPos chest = helper.absolutePos(CHEST_POS);
        BlockPos seal = helper.absolutePos(SEAL_POS);
        BlockHitResult hit = SealClicks.supportHit(seal, Direction.EAST, new BlockHitResult(Vec3.atCenterOf(seal), Direction.EAST, seal, false));

        ProtectionProbe.denied = chest;
        try {
            helper.assertTrue(!SealClicks.mayForward(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit),
                    "A cancelled right-click at the container should refuse the forwarded click");

            InteractionResult result = helper.getLevel().getBlockState(seal).useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(seal), Direction.EAST, seal, false));
            helper.assertTrue(result.consumesAction(), "A refused click on a seal should be consumed, result is " + result);
            helper.assertTrue(!(player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu),
                    "A refused click should not open the chest behind the seal, menu is " + player.containerMenu);
        } finally {
            ProtectionProbe.denied = null;
        }
        helper.succeed();
    }

    /**
     * Without a protection, the forwarded click is allowed, and it reaches the chest: the chest's menu opens.
     */
    public static void unprotectedForwardedClickOpensTheChest(GameTestHelper helper) {
        ProtectionProbe.install();
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);
        BlockPos seal = helper.absolutePos(SEAL_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(seal), Direction.EAST, seal, false);

        helper.assertTrue(SealClicks.mayForward(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                SealClicks.supportHit(seal, Direction.EAST, hit)), "Without a protection the forwarded click should be allowed");
        helper.getLevel().getBlockState(seal).useWithoutItem(helper.getLevel(), player, hit);
        helper.assertTrue(player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu,
                "The forwarded click should open the chest, menu is " + player.containerMenu);
        helper.succeed();
    }

    /**
     * A coffer behind a seal is the forwarded target: the click lands on the coffer's position, on the face the seal covers, and the coffer is
     * the block there. Opening it needs a menu packet, so this checks the target only.
     */
    public static void cofferBehindSealIsTheForwardTarget(GameTestHelper helper) {
        ProtectionProbe.install();
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, BlockRegistry.CLAY_COFFER.get());
        SealGameTests.seal(helper, SEAL_POS, Direction.EAST, SealConfig.DEFAULT);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);

        BlockPos seal = helper.absolutePos(SEAL_POS);
        BlockHitResult forwarded = SealClicks.supportHit(seal, Direction.EAST, new BlockHitResult(Vec3.atCenterOf(seal), Direction.EAST, seal, false));
        BlockState target = helper.getLevel().getBlockState(forwarded.getBlockPos());
        helper.assertTrue(target.getBlock() instanceof CofferBlock, "The forwarded click should land on the coffer, the block there is " + target);
        helper.assertTrue(((CofferBlock) target.getBlock()).tier() == CofferTier.CLAY, "The coffer behind the seal should be the clay coffer");
        helper.assertTrue(SealClicks.mayForward(helper.getLevel(), player, InteractionHand.MAIN_HAND, forwarded),
                "A coffer behind a seal should accept the forwarded click when nothing protects it");
        helper.succeed();
    }

    /**
     * A crouched right-click on a placed seal may open its settings when nothing protects the seal or the container behind it. The open itself
     * sends a menu packet, which the mock player cannot receive, so it is checked in game; this checks the decision.
     */
    public static void sneakOnPlacedSealMayOpenSettings(GameTestHelper helper) {
        ProtectionProbe.install();
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);

        BlockPos seal = helper.absolutePos(SEAL_POS);
        helper.assertTrue(SealClicks.mayOpenSettings(helper.getLevel(), player, InteractionHand.MAIN_HAND, seal, Direction.EAST),
                "Unprotected settings of a placed seal may open");
        helper.assertTrue(!(player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu), "Checking the decision should not open the chest");
        helper.succeed();
    }

    /**
     * Protection that refuses the click at the seal or at the container behind it refuses the settings too, and nothing opens.
     */
    public static void sneakDeniedByProtectionOpensNothing(GameTestHelper helper) {
        ProtectionProbe.install();
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealSettingsGameTests.standNear(helper, player, 2);
        player.setShiftKeyDown(true);

        BlockPos seal = helper.absolutePos(SEAL_POS);
        BlockPos chest = helper.absolutePos(CHEST_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(seal), Direction.EAST, seal, false);
        try {
            for (BlockPos denied : List.of(seal, chest)) {
                ProtectionProbe.denied = denied;
                InteractionResult result = helper.getLevel().getBlockState(seal).useWithoutItem(helper.getLevel(), player, hit);
                helper.assertTrue(result == InteractionResult.CONSUME, "A denied crouched use should be consumed at " + denied + ", it is " + result);
                helper.assertTrue(!(player.containerMenu instanceof SealMenu), "A denied crouched use should not open the settings, denied " + denied);
            }
        } finally {
            ProtectionProbe.denied = null;
            player.setShiftKeyDown(false);
        }
        helper.succeed();
    }
}
