// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * The Nemset Jar is a pool of one identical chain. It takes only the identical chain, the Ka adds up up to its capacity, and an open
 * spout, tap or pipe drains it like any vessel. The comparator shows its fill level.
 */
public class NemsetJarGameTests {

    private static final BlockPos JAR = new BlockPos(3, 2, 3);
    private static final BlockPos TAP = JAR.east();

    /**
     * The jar takes only the identical chain: Ash is refused by a jar holding Sap, and a second Sap adds its Ka to the first.
     */
    public static void takesIdenticalChainOnly(GameTestHelper helper) {
        VesselBlockEntity jar = jar(helper);
        Libation sap = Libation.ofVolume(Chain.of(sap(1)), 100);
        pour(helper, jar, sap);

        Libation refused = jar.libationTank().fill(Libation.ofVolume(Chain.of(ash(1)), 100), false);
        helper.assertTrue(refused.isEmpty(), "A jar holding Sap should refuse Ash, took " + refused.volume() + " mB");

        pour(helper, jar, sap);
        expectLibation(helper, jar.libationTank().libation(), Libation.ofVolume(Chain.of(sap(1)), 200),
                "two pours of the identical chain add their Ka");
        helper.succeed();
    }

    /**
     * The jar holds 2000 mB. With 1900 mB stored, a 200 mB insert through the fluid capability is cut to the 100 mB that fit, and nothing
     * more fits once the jar is full.
     */
    public static void capacityIs2000(GameTestHelper helper) {
        VesselBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 1900));
        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(JAR), Direction.UP);
        helper.assertTrue(handler != null, "The jar should expose a fluid capability");

        int inserted;
        try (Transaction transaction = Transaction.open(null)) {
            inserted = handler.insert(FluidRegistry.resourceFor(Chain.of(sap(1))), 200, transaction);
            transaction.commit();
        }
        helper.assertTrue(inserted == 100, "The capability should take only the 100 mB that fit, took " + inserted);
        helper.assertTrue(jar.libationTank().volume() == 2000, "The jar should be full at 2000 mB, holds " + jar.libationTank().volume());

        Libation refused = jar.libationTank().fill(Libation.ofVolume(Chain.of(sap(1)), 200), false);
        helper.assertTrue(refused.isEmpty(), "Nothing should fit into a full jar, took " + refused.volume() + " mB");
        helper.succeed();
    }

    /**
     * An open tap drains the jar into the storage jar below the tap, portion by portion, until the jar is empty.
     */
    public static void drainsThroughOpenTap(GameTestHelper helper) {
        VesselBlockEntity jar = jar(helper);
        Libation sap = Libation.ofVolume(Chain.of(sap(1)), 100);
        pour(helper, jar, sap);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(jar.libationTank().isEmpty(), "The open tap should drain the jar, holds " + jar.libationTank().libation());
            expectLibation(helper, vessel(helper, TAP.below()).libationTank().libation(), sap, "the drained Sap in the storage jar below the tap");
            helper.succeed();
        });
    }

    /**
     * The comparator shows the fill level of the jar: none when empty, 8 at half full and 15 when full.
     */
    public static void comparatorShowsFillLevel(GameTestHelper helper) {
        VesselBlockEntity jar = jar(helper);
        helper.assertTrue(jar.comparatorSignal() == 0, "An empty jar should show 0, shows " + jar.comparatorSignal());

        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 1000));
        helper.assertTrue(jar.comparatorSignal() == 8, "A half full jar should show 8, shows " + jar.comparatorSignal());

        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 1000));
        helper.assertTrue(jar.comparatorSignal() == 15, "A full jar should show 15, shows " + jar.comparatorSignal());
        helper.succeed();
    }

    /**
     * The fluid capability, which pipes use, takes the chain out of the pool like any other vessel.
     */
    public static void capabilityDrainsPool(GameTestHelper helper) {
        VesselBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));
        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(JAR), Direction.UP);
        helper.assertTrue(handler != null, "The jar should expose a fluid capability");

        int extracted;
        try (Transaction transaction = Transaction.open(null)) {
            extracted = handler.extract(FluidRegistry.resourceFor(Chain.of(sap(1))), 100, transaction);
            transaction.commit();
        }
        helper.assertTrue(extracted == 100, "The capability should give the 100 mB of Sap, gave " + extracted);
        helper.assertTrue(jar.libationTank().isEmpty(), "The extraction should empty the jar, holds " + jar.libationTank().libation());
        helper.succeed();
    }

    /**
     * An empty clay phial used on the jar takes from it, the same as on any vessel.
     */
    public static void emptyPhialTakesFromJar(GameTestHelper helper) {
        VesselBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));

        LibationGameTests.useItemOnHost(helper, JAR, Direction.EAST, new ItemStack(ItemRegistry.CLAY_PHIAL.get()));
        helper.assertTrue(jar.libationTank().volume() < 100, "An empty clay phial should take from the jar, the jar holds " + jar.libationTank().volume() + " mB");
        helper.succeed();
    }

    /**
     * A jar broken with its chain keeps the chain in the item, and placing the item again restores it.
     */
    public static void brokenJarKeepsContents(GameTestHelper helper) {
        BlockPos floor = JAR.below();
        helper.setBlock(floor, Blocks.STONE);
        VesselBlockEntity jar = jar(helper);
        Libation stored = Libation.ofVolume(Chain.of(silt(1), ash(1)), 100);
        pour(helper, jar, stored);

        helper.getLevel().destroyBlock(helper.absolutePos(JAR), true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(JAR)).inflate(2));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ItemRegistry.NEMSET_JAR.get()),
                "Breaking the jar should drop one jar item, dropped " + drops.size() + " entities");
        ItemStack item = drops.getFirst().getItem().copy();
        drops.getFirst().discard();

        Libation kept = item.get(DataComponentRegistry.STORED_LIBATION.get());
        helper.assertTrue(kept != null && sameLibation(kept, stored), "The item should keep the chain, holds " + kept);

        Player player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos floorAbs = helper.absolutePos(floor);
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floorAbs), Direction.UP, floorAbs, false)));

        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(JAR)) instanceof VesselBlockEntity,
                "Placing the jar item should place a jar");
        VesselBlockEntity placed = vessel(helper, JAR);
        helper.assertTrue(sameLibation(placed.libationTank().libation(), stored), "The stored chain should come back, holds " + placed.libationTank().libation());
        helper.succeed();
    }

    /**
     * Three clay balls dissolved in a slab are 150 mB of Silt (50 mB each). An open spout drains the slab into the Nemset Jar below the
     * spout, which pools the Silt like any other chain.
     */
    public static void slabClayPoolsSiltInJar(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 3, 3);
        BlockPos spout = new BlockPos(3, 3, 2);
        BlockPos jarBelow = new BlockPos(3, 2, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jarBelow, BlockRegistry.NEMSET_JAR.get().defaultBlockState());
        LibationSlabBlockEntity slabBe = TechniqueGameTests.slabWithWater(helper, slab);
        TechniqueGameTests.insertItem(helper, slab, new ItemStack(Items.CLAY_BALL, 3));

        helper.runAfterDelay(200, () -> {
            helper.assertTrue(slabBe.getStored().volume() == 150, "The slab should dissolve three clay into 150 mB, stored " + slabBe.getStored());
            helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                    .setValue(BlockStateProperties.OPEN, true));
            helper.runAfterDelay(200, () -> {
                VesselBlockEntity jar = vessel(helper, jarBelow);
                expectLibation(helper, jar.libationTank().libation(), Libation.ofVolume(Chain.of(silt(1)), 150),
                        "the Silt of three clay pooled in the jar below the spout");
                helper.succeed();
            });
        });
    }

    private static boolean sameLibation(Libation a, Libation b) {
        return a.chain().equals(b.chain()) && a.ka() == b.ka();
    }

    private static VesselBlockEntity jar(GameTestHelper helper) {
        helper.setBlock(JAR, BlockRegistry.NEMSET_JAR.get().defaultBlockState());
        return vessel(helper, JAR);
    }

    private static VesselBlockEntity vessel(GameTestHelper helper, BlockPos pos) {
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof VesselBlockEntity,
                "A vessel block entity should be at " + pos);
        return (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /**
     * Pours into the jar through its tank, the way a spout or a phial does. The tank takes the whole portion.
     */
    private static void pour(GameTestHelper helper, VesselBlockEntity jar, Libation libation) {
        Libation accepted = jar.libationTank().fill(libation, false);
        helper.assertTrue(accepted.volume() == libation.volume(),
                "The jar should take the pour of " + libation.volume() + " mB, took " + accepted.volume());
    }

    /**
     * A vessel tap facing east at the tap position, open. Its host is the jar to the west.
     */
    private static BlockState tap() {
        return BlockRegistry.VESSEL_TAP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BlockStateProperties.OPEN, true);
    }

    private static void expectLibation(GameTestHelper helper, Libation actual, Libation expected, String what) {
        helper.assertTrue(actual.chain().equals(expected.chain()) && actual.ka() == expected.ka(),
                what + ": expected Ka " + expected.ka() + " of " + expected.chain().text().getString()
                        + " but was Ka " + actual.ka() + " (" + actual.volume() + " mB) of " + actual.chain().text().getString());
    }

    private static Link sap(int multiplicity) {
        return new Link(PrincipleRegistry.SAP, multiplicity);
    }

    private static Link silt(int multiplicity) {
        return new Link(PrincipleRegistry.SILT, multiplicity);
    }

    private static Link ash(int multiplicity) {
        return new Link(PrincipleRegistry.ASH, multiplicity);
    }
}
