// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * The Lotus Vase and the Papyrus Vase are pools of one identical chain, like the Nemset Jar, with a capacity of 1000 mB. They keep their
 * contents when broken and drain through an open tap.
 */
public class VaseGameTests {

    private static final BlockPos VASE = new BlockPos(3, 2, 3);
    private static final BlockPos TAP = VASE.east();

    /**
     * The Lotus Vase holds 1000 mB: it refuses Ash while it holds Silt, and a 200 mB insert through the fluid capability is cut to the
     * 100 mB that fit.
     */
    public static void lotusVaseCapacityIs1000(GameTestHelper helper) {
        VesselBlockEntity vase = place(helper, BlockRegistry.LOTUS_VASE.get());
        NemsetJarGameTests.pour(helper, vase, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 900));

        Libation refused = vase.libationTank().fill(Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100), false);
        helper.assertTrue(refused.isEmpty(), "A vase holding Silt should refuse Ash, took " + refused.volume() + " mB");

        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(VASE), Direction.UP);
        helper.assertTrue(handler != null, "The vase should expose a fluid capability");
        int inserted;
        try (Transaction transaction = Transaction.open(null)) {
            inserted = handler.insert(FluidRegistry.resourceFor(Chain.of(NemsetJarGameTests.silt(1))), 200, transaction);
            transaction.commit();
        }
        helper.assertTrue(inserted == 100, "The capability should take only the 100 mB that fit, took " + inserted);
        helper.assertTrue(vase.libationTank().volume() == 1000, "The vase should be full at 1000 mB, holds " + vase.libationTank().volume());
        helper.succeed();
    }

    /**
     * The Papyrus Vase breaks with its chain in the item, and placing the item again restores the chain.
     */
    public static void papyrusVaseKeepsContentsWhenBroken(GameTestHelper helper) {
        BlockPos floor = VASE.below();
        helper.setBlock(floor, Blocks.STONE);
        VesselBlockEntity vase = place(helper, BlockRegistry.PAPYRUS_VASE.get());
        Libation stored = Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100);
        NemsetJarGameTests.pour(helper, vase, stored);

        helper.getLevel().destroyBlock(helper.absolutePos(VASE), true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(VASE)).inflate(2));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ItemRegistry.PAPYRUS_VASE.get()),
                "Breaking the vase should drop one vase item, dropped " + drops.size() + " entities");
        ItemStack item = drops.getFirst().getItem().copy();
        drops.getFirst().discard();

        Libation kept = item.get(DataComponentRegistry.STORED_LIBATION.get());
        helper.assertTrue(kept != null && NemsetJarGameTests.sameLibation(kept, stored), "The item should keep the chain, holds " + kept);

        Player player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos floorAbs = helper.absolutePos(floor);
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floorAbs), Direction.UP, floorAbs, false)));

        VesselBlockEntity placed = NemsetJarGameTests.vessel(helper, VASE);
        helper.assertTrue(NemsetJarGameTests.sameLibation(placed.libationTank().libation(), stored),
                "The stored chain should come back, holds " + placed.libationTank().libation());
        helper.succeed();
    }

    /**
     * An open tap drains the Lotus Vase into the storage jar below the tap, the same as the Nemset Jar.
     */
    public static void lotusVaseDrainsThroughOpenTap(GameTestHelper helper) {
        VesselBlockEntity vase = place(helper, BlockRegistry.LOTUS_VASE.get());
        Libation silt = Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100);
        NemsetJarGameTests.pour(helper, vase, silt);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, NemsetJarGameTests.tap());

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(vase.libationTank().isEmpty(), "The open tap should drain the vase, holds " + vase.libationTank().libation());
            NemsetJarGameTests.expectLibation(helper, NemsetJarGameTests.vessel(helper, TAP.below()).libationTank().libation(), silt,
                    "the drained Silt in the storage jar below the tap");
            helper.succeed();
        });
    }

    private static VesselBlockEntity place(GameTestHelper helper, Block block) {
        helper.setBlock(VASE, block.defaultBlockState());
        return NemsetJarGameTests.vessel(helper, VASE);
    }
}
