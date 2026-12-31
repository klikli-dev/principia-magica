// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Gametests of the natron sponge: it pours out the whole libation of a block with a fluid capability, and the sponge is not used up by it.
 * It refuses a vessel while a pass is in progress (the same as taps and phials), while still pouring out raw input, finished results,
 * storage vessels, and troughs. The channel ignores the sponge, see {@link ChannelGameTests#channelIgnoresNatronSponge}.
 */
public class NatronSpongeGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);

    /**
     * The sponge empties a storage jar in one use, and the sponge is not used up: it keeps its count and has no durability to wear.
     */
    public static void spongeEmptiesStorageJar(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(Chain.of(l("sap")), 300), false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        helper.runAfterDelay(2, () -> {
            InteractionResult result = use(helper, player, sponge, ORIGIN);
            helper.assertTrue(result == InteractionResult.SUCCESS, "The sponge should pour out the jar, got " + result);
            helper.assertTrue(jar.libationTank().isEmpty(), "The sponge should empty the jar, holds " + jar.libationTank().libation());
            helper.assertTrue(sponge.getCount() == 1 && sponge.getDamageValue() == 0 && !sponge.isDamageableItem(),
                    "The sponge should not be used up, it is " + sponge);
            helper.succeed();
        });
    }

    /**
     * The sponge is used again and again on a jar that is refilled each time: each use empties it, and the sponge stays whole after all.
     */
    public static void spongeIsReusable(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        helper.runAfterDelay(2, () -> {
            for (int use = 1; use <= 3; use++) {
                jar.libationTank().fill(Libation.ofVolume(Chain.of(l("sap")), 100), false);
                InteractionResult result = use(helper, player, sponge, ORIGIN);
                helper.assertTrue(result == InteractionResult.SUCCESS, "Use " + use + " should pour out the jar, got " + result);
                helper.assertTrue(jar.libationTank().isEmpty(), "Use " + use + " should empty the jar, holds " + jar.libationTank().libation());
            }
            helper.assertTrue(sponge.getCount() == 1 && sponge.getDamageValue() == 0,
                    "Three uses should leave the sponge whole, it is " + sponge);
            helper.succeed();
        });
    }

    /**
     * The sponge passes an empty jar by: nothing is poured out, and the sponge is not used.
     */
    public static void spongeIgnoresEmptyContainer(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        helper.runAfterDelay(2, () -> {
            InteractionResult result = use(helper, player, sponge, ORIGIN);
            helper.assertTrue(result == InteractionResult.PASS, "The sponge should pass an empty jar by, got " + result);
            helper.assertTrue(jar.libationTank().isEmpty(), "The empty jar should stay empty");
            helper.assertTrue(sponge.getCount() == 1, "The sponge should not be used on an empty jar, it is " + sponge);
            helper.succeed();
        });
    }

    /**
     * The sponge is refused by a Steeping Jar mid-cure: the jar keeps its libation, the sponge stays whole, and the click fails.
     */
    public static void spongeRefusedMidPass(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(jar.drainHold() == VesselBlockEntity.DrainHold.PASS_IN_PROGRESS,
                    "The steeping jar should be mid-cure, the drain gate says " + jar.drainHold());
            InteractionResult result = use(helper, player, sponge, ORIGIN);
            helper.assertTrue(result == InteractionResult.FAIL, "The sponge should be refused mid-pass, got " + result);
            helper.assertTrue(jar.libationTank().libation().volume() == 100,
                    "The mid-cure jar should keep its libation, holds " + jar.libationTank().libation());
            helper.assertTrue(sponge.getCount() == 1, "The sponge should stay whole, it is " + sponge);
            helper.succeed();
        });
    }

    /**
     * The sponge pours out raw input that no pass is running on, even though a results tap and Clay Phial hold it back.
     */
    public static void spongeDrainsRawInput(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState()); ImbuingGameTests.enclose(helper, ORIGIN);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        LightSettle.then(helper, ORIGIN.above(), 0, () -> {
            basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);

            helper.runAfterDelay(20, () -> {
                helper.assertTrue(basin.drainHold() == VesselBlockEntity.DrainHold.AWAITING_RESULT,
                        "The unlit basin should hold raw Silt, the drain gate says " + basin.drainHold());
                InteractionResult result = use(helper, player, sponge, ORIGIN);
                helper.assertTrue(result == InteractionResult.SUCCESS, "The sponge should pour out the basin, got " + result);
                helper.assertTrue(basin.libationTank().isEmpty(),
                        "The sponge should drain raw input, which the basin holds " + basin.libationTank().libation());
                helper.succeed();
            });
        });
    }

    /**
     * The sponge empties the finished result of a Steeping Jar after its pass completes, and stays whole.
     */
    public static void spongeEmptiesFinishedResult(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        helper.runAfterDelay(240, () -> {
            helper.assertTrue(jar.isProcessed(), "The steeping jar should have finished its pass");
            InteractionResult result = use(helper, player, sponge, ORIGIN);
            helper.assertTrue(result == InteractionResult.SUCCESS, "The sponge should pour out the finished result, got " + result);
            helper.assertTrue(jar.libationTank().isEmpty(),
                    "The sponge should empty the finished jar, holds " + jar.libationTank().libation());
            helper.assertTrue(sponge.getCount() == 1, "The sponge should stay whole, it is " + sponge);
            helper.succeed();
        });
    }

    /**
     * Documents current behaviour: the sponge empties the tank of an Imbuing Trough, the same as a vessel. A trough's leftover is the libation
     * the spout drains, so the sponge is one way to empty it.
     */
    public static void spongeEmptiesTroughTank(GameTestHelper helper) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(ORIGIN), Direction.NORTH);
        ImbuingTroughBlockEntity trough = helper.getBlockEntity(ORIGIN, ImbuingTroughBlockEntity.class);
        trough.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        helper.runAfterDelay(2, () -> {
            InteractionResult result = use(helper, player, sponge, ORIGIN);
            helper.assertTrue(result == InteractionResult.SUCCESS, "The sponge should pour out the trough, got " + result);
            helper.assertTrue(trough.libationTank().isEmpty(), "The sponge should empty the trough, holds " + trough.libationTank().libation());
            helper.succeed();
        });
    }

    // --- helpers ---

    /**
     * Uses the sponge on the block at pos, the way a click does, on its north face.
     */
    private static InteractionResult use(GameTestHelper helper, Player player, ItemStack sponge, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, sponge);
        BlockPos absolute = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false);
        return sponge.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static VesselBlockEntity vessel(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, VesselBlockEntity.class);
    }

    private static Holder<Principle> p(String name) {
        return PrincipiaMagicaRegistries.PRINCIPLE.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, PrincipiaMagica.loc(name)))
                .orElseThrow(() -> new IllegalStateException("Missing principle " + name));
    }

    private static Link l(String name) {
        return new Link(p(name), 1);
    }
}
