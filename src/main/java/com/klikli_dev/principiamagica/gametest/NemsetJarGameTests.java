// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.vessel.NemsetJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The Nemset Jar: pours join the stored chain when they end, the same principle stacks, opposed principles annul, other chains append.
 * The release drains the stored chain through a tap, and nothing flows out while the jar collects.
 */
public class NemsetJarGameTests {

    private static final BlockPos JAR = new BlockPos(3, 2, 3);
    private static final BlockPos TAP = JAR.east();

    /**
     * Libation poured into an empty jar is the stored chain once the pour ends.
     */
    public static void singlePourTakesEmptyJar(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));

        helper.runAfterDelay(40, () -> {
            expectLibation(helper, jar.libationTank().libation(), Libation.ofVolume(Chain.of(sap(1)), 100), "a single pour in an empty jar");
            helper.assertTrue(jar.pendingPour().isEmpty(), "The pour should be joined, pending " + jar.pendingPour());
            helper.succeed();
        });
    }

    /**
     * A continuous stream, with gaps shorter than the pour end, is one addition: Sap in four portions is one pour.
     */
    public static void continuousStreamIsOneAddition(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation portion = Libation.ofVolume(Chain.of(sap(1)), 25);
        pour(helper, jar, portion);
        helper.runAfterDelay(10, () -> pour(helper, jar, portion));
        helper.runAfterDelay(20, () -> pour(helper, jar, portion));
        helper.runAfterDelay(30, () -> pour(helper, jar, portion));

        helper.runAfterDelay(80, () -> {
            expectLibation(helper, jar.libationTank().libation(), Libation.ofVolume(Chain.of(sap(1)), 100),
                    "a continuous stream of Sap is one addition, not stacked links");
            helper.succeed();
        });
    }

    /**
     * Two separate pours of the same chain stack: Sap, then Sap, is Sap × 2. The Ka adds up, the volume halves as the weight doubles.
     */
    public static void separatePoursOfSameChainStack(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));

        helper.runAfterDelay(40, () -> {
            pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));
            helper.runAfterDelay(40, () -> {
                Libation one = Libation.ofVolume(Chain.of(sap(1)), 100);
                expectLibation(helper, jar.libationTank().libation(), Libation.fromKa(Chain.of(sap(2)), 2 * one.ka()),
                        "Sap then Sap is Sap × 2");
                helper.succeed();
            });
        });
    }

    /**
     * Silt · Ash poured onto Silt · Ash: the Ash meets the Silt at the contact point and does not merge, so the chain appends to
     * Silt · Ash · Silt · Ash.
     */
    public static void pourOfSameChainAppendsAtContact(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation siltAsh = Libation.ofVolume(Chain.of(silt(1), ash(1)), 100);
        pour(helper, jar, siltAsh);

        helper.runAfterDelay(40, () -> {
            pour(helper, jar, siltAsh);
            helper.runAfterDelay(40, () -> {
                expectLibation(helper, jar.libationTank().libation(),
                        Libation.fromKa(Chain.of(silt(1), ash(1), silt(1), ash(1)), 2 * siltAsh.ka()),
                        "Silt · Ash poured onto Silt · Ash");
                helper.succeed();
            });
        });
    }

    /**
     * A pour of a different chain appends at the end of the stored chain: Silt · Ash, then Silt, is Silt · Ash · Silt.
     */
    public static void pourOfDifferentChainAppends(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation siltAsh = Libation.ofVolume(Chain.of(silt(1), ash(1)), 100);
        Libation silt = Libation.ofVolume(Chain.of(silt(1)), 100);
        pour(helper, jar, siltAsh);

        helper.runAfterDelay(40, () -> {
            pour(helper, jar, silt);
            helper.runAfterDelay(40, () -> {
                expectLibation(helper, jar.libationTank().libation(), Libation.fromKa(Chain.of(silt(1), ash(1), silt(1)), siltAsh.ka() + silt.ka()),
                        "Silt · Ash then Silt");
                helper.succeed();
            });
        });
    }

    /**
     * Opposed principles annul at the contact point: Silt · Ash, then Sap, loses the Ash, which is opposed to the Sap. Only Silt is left.
     */
    public static void pourOfOpposedPrincipleAnnuls(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(silt(1), ash(1)), 100));

        helper.runAfterDelay(40, () -> {
            pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(jar.libationTank().libation().chain().equals(Chain.of(silt(1))),
                        "The Sap should annul the Ash and leave Silt, holds " + jar.libationTank().libation().chain().text().getString());
                helper.succeed();
            });
        });
    }

    /**
     * A pour the limits refuse stays pending with its reason: Silt × 3, then Silt, would be Silt × 4, above the limit of 3. The stored
     * chain does not change, and the jar takes no other chain while the refused pour waits.
     */
    public static void refusedJoinStaysPending(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation siltThree = Libation.ofVolume(Chain.of(silt(3)), 100);
        pour(helper, jar, siltThree);

        helper.runAfterDelay(40, () -> {
            Libation stored = jar.libationTank().libation();
            pour(helper, jar, Libation.ofVolume(Chain.of(silt(1)), 100));
            helper.runAfterDelay(40, () -> {
                expectLibation(helper, jar.libationTank().libation(), stored, "a refused join leaves the stored chain");
                helper.assertTrue(!jar.pendingPour().isEmpty(), "The refused pour should stay pending");
                helper.assertTrue(jar.blockedReason() == Outcome.Reason.TOO_HIGH_MULTIPLICITY,
                        "The jar should say the multiplicity is too high, reason is " + jar.blockedReason());
                Libation other = jar.libationTank().fill(Libation.ofVolume(Chain.of(ash(1)), 100), true);
                helper.assertTrue(other.isEmpty(), "A jar that waits on a refused pour should take no more input, took " + other);
                helper.succeed();
            });
        });
    }

    /**
     * Release drains the stored chain through the open tap into the storage jar below the tap, then the jar collects again.
     */
    public static void releaseDrainsThroughTap(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation sap = Libation.ofVolume(Chain.of(sap(1)), 100);
        pour(helper, jar, sap);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(40, () -> {
            Player player = helper.makeMockServerPlayerInLevel();
            InteractionResult released = jar.useWithoutItem(player);
            helper.assertTrue(released.consumesAction() && jar.mode() == NemsetJarBlockEntity.Mode.RELEASING,
                    "An empty-hand use should start the release, mode is " + jar.mode());

            helper.runAfterDelay(300, () -> {
                VesselBlockEntity below = vessel(helper, TAP.below());
                helper.assertTrue(jar.libationTank().isEmpty(), "The release should drain the jar, holds " + jar.libationTank().libation());
                expectLibation(helper, below.libationTank().libation(), sap, "the released Sap in the storage jar below the tap");
                helper.assertTrue(jar.mode() == NemsetJarBlockEntity.Mode.COLLECTING,
                        "An empty jar should collect again, mode is " + jar.mode());
                helper.succeed();
            });
        });
    }

    /**
     * An open tap does not drain a collecting jar: the stored chain stays and nothing reaches the storage jar below the tap.
     */
    public static void collectingDoesNotFlowOut(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation sap = Libation.ofVolume(Chain.of(sap(1)), 100);
        pour(helper, jar, sap);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(140, () -> {
            expectLibation(helper, jar.libationTank().libation(), sap, "a collecting jar keeps its chain with the tap open");
            helper.assertTrue(vessel(helper, TAP.below()).libationTank().isEmpty(), "Nothing should flow out of a collecting jar");
            helper.succeed();
        });
    }

    /**
     * The comparator shows the number of links of the stored chain: none when empty, two for Silt · Ash.
     */
    public static void comparatorShowsLinks(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        helper.assertTrue(jar.comparatorSignal() == 0, "An empty jar should show 0, shows " + jar.comparatorSignal());
        pour(helper, jar, Libation.ofVolume(Chain.of(silt(1), ash(1)), 100));

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(jar.comparatorSignal() == 2, "Silt · Ash should show 2 links, shows " + jar.comparatorSignal());
            helper.succeed();
        });
    }

    /**
     * A plain right-click on the Nemset Jar with a vessel tap in hand places the tap beside the jar. The jar does not start its release, and
     * keeps its chain.
     */
    public static void tapPlacesOnNemsetJarFromHand(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation stored = Libation.ofVolume(Chain.of(sap(1)), 100);
        pour(helper, jar, stored);

        helper.runAfterDelay(40, () -> {
            LibationGameTests.useItemOnHost(helper, JAR, Direction.EAST, new ItemStack(ItemRegistry.VESSEL_TAP.get()));

            helper.assertBlockState(TAP, state -> state.is(BlockRegistry.VESSEL_TAP.get()),
                    state -> Component.literal("A plain right-click with a tap should place it beside the jar"));
            helper.assertTrue(jar.mode() == NemsetJarBlockEntity.Mode.COLLECTING,
                    "The jar should not release on a right-click with the tap, mode is " + jar.mode());
            expectLibation(helper, jar.libationTank().libation(), stored, "the jar keeps its chain");
            helper.succeed();
        });
    }

    /**
     * A rising redstone edge starts the release, the same as an empty-hand use.
     */
    public static void redstoneEdgeStartsRelease(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));

        helper.runAfterDelay(40, () -> {
            helper.setBlock(JAR.north(), Blocks.REDSTONE_BLOCK);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(jar.mode() == NemsetJarBlockEntity.Mode.RELEASING,
                        "A rising redstone edge should start the release, mode is " + jar.mode());
                helper.succeed();
            });
        });
    }

    /**
     * A jar broken with a pending pour keeps the pour apart from its stored chain: the item holds both, as separate components. Placing the
     * item again restores the pour as pending, and it joins through the normal path once it ends, like any pour.
     */
    public static void brokenJarKeepsPendingPourApart(GameTestHelper helper) {
        BlockPos floor = JAR.below();
        helper.setBlock(floor, Blocks.STONE);
        NemsetJarBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 100));

        helper.runAfterDelay(40, () -> {
            Libation stored = jar.libationTank().libation();
            Libation silt = Libation.ofVolume(Chain.of(silt(1)), 100);
            pour(helper, jar, silt);
            helper.assertTrue(!jar.pendingPour().isEmpty(), "The silt should be pending before the jar breaks");

            helper.getLevel().destroyBlock(helper.absolutePos(JAR), true);
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(JAR)).inflate(2));
            helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ItemRegistry.NEMSET_JAR.get()),
                    "Breaking the jar should drop one jar item, dropped " + drops.size() + " entities");
            ItemStack item = drops.getFirst().getItem().copy();
            drops.getFirst().discard();

            Libation keptStored = item.get(DataComponentRegistry.STORED_LIBATION.get());
            Libation keptPour = item.get(DataComponentRegistry.STORED_POUR.get());
            helper.assertTrue(keptStored != null && sameLibation(keptStored, stored), "The item should keep the stored chain, holds " + keptStored);
            helper.assertTrue(keptPour != null && sameLibation(keptPour, silt), "The item should keep the pending pour apart, holds " + keptPour);

            Player player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            BlockPos floorAbs = helper.absolutePos(floor);
            item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floorAbs), Direction.UP, floorAbs, false)));

            helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(JAR)) instanceof NemsetJarBlockEntity,
                    "Placing the jar item should place a jar");
            NemsetJarBlockEntity placed = (NemsetJarBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(JAR));
            helper.assertTrue(sameLibation(placed.libationTank().libation(), stored), "The stored chain should come back, holds " + placed.libationTank().libation());
            helper.assertTrue(sameLibation(placed.pendingPour(), silt), "The pour should come back as pending, holds " + placed.pendingPour());

            helper.runAfterDelay(40, () -> {
                expectLibation(helper, placed.libationTank().libation(), Libation.fromKa(Chain.of(sap(1), silt(1)), stored.ka() + silt.ka()),
                        "the restored pour joined through the normal path");
                helper.assertTrue(placed.pendingPour().isEmpty(), "The restored pour should be joined, pending " + placed.pendingPour());
                helper.succeed();
            });
        });
    }

    /**
     * The jar takes no more than its capacity. With 1900 mB stored, a 200 mB offer is cut to the 100 mB that fit, through the fluid capability and
     * through the tank alike. Once that 100 mB is pending, nothing more fits.
     */
    public static void pourIsClampedToRemainingCapacity(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        pour(helper, jar, Libation.ofVolume(Chain.of(sap(1)), 1900));

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(jar.libationTank().volume() == 1900, "The jar should hold 1900 mB, holds " + jar.libationTank().volume());
            ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(JAR), Direction.UP);
            helper.assertTrue(handler != null, "The jar should expose a fluid capability");

            int inserted;
            try (Transaction transaction = Transaction.open(null)) {
                inserted = handler.insert(FluidRegistry.resourceFor(Chain.of(sap(1))), 200, transaction);
                transaction.commit();
            }
            helper.assertTrue(inserted == 100, "The capability should take only the 100 mB that fit, took " + inserted);

            Libation refused = jar.libationTank().fill(Libation.ofVolume(Chain.of(sap(1)), 200), false);
            helper.assertTrue(refused.isEmpty(), "Nothing should fit once the 100 mB are pending, took " + refused.volume());
            helper.succeed();
        });
    }

    /**
     * The fluid capability, which pipes and sponges use, takes nothing from a collecting jar. Once the jar releases, the same extraction works.
     */
    public static void capabilityExtractsOnlyWhileReleasing(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation stored = Libation.ofVolume(Chain.of(sap(1)), 100);
        pour(helper, jar, stored);

        helper.runAfterDelay(40, () -> {
            ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(JAR), Direction.UP);
            helper.assertTrue(handler != null, "The jar should expose a fluid capability");
            FluidResource sap = FluidRegistry.resourceFor(Chain.of(sap(1)));

            int refused;
            try (Transaction transaction = Transaction.open(null)) {
                refused = handler.extract(sap, 100, transaction);
                transaction.commit();
            }
            helper.assertTrue(refused == 0, "A collecting jar should give nothing through the capability, gave " + refused);
            expectLibation(helper, jar.libationTank().libation(), stored, "a collecting jar keeps its chain after a refused extraction");

            Player player = helper.makeMockServerPlayerInLevel();
            jar.useWithoutItem(player);
            helper.assertTrue(jar.mode() == NemsetJarBlockEntity.Mode.RELEASING, "The empty-hand use should start the release");

            int released;
            try (Transaction transaction = Transaction.open(null)) {
                released = handler.extract(sap, 100, transaction);
                transaction.commit();
            }
            helper.assertTrue(released == 100, "A releasing jar should give its chain through the capability, gave " + released);
            helper.assertTrue(jar.libationTank().isEmpty(), "The extraction should empty the jar, holds " + jar.libationTank().libation());
            helper.succeed();
        });
    }

    /**
     * A clay phial cannot fill from a collecting jar: the jar keeps its chain. Pouring into the jar is still allowed, see the pour tests.
     */
    public static void phialCannotTakeFromCollectingJar(GameTestHelper helper) {
        NemsetJarBlockEntity jar = jar(helper);
        Libation stored = Libation.ofVolume(Chain.of(sap(1)), 100);
        pour(helper, jar, stored);

        helper.runAfterDelay(40, () -> {
            LibationGameTests.useItemOnHost(helper, JAR, Direction.EAST, new ItemStack(ItemRegistry.CLAY_PHIAL.get()));

            expectLibation(helper, jar.libationTank().libation(), stored, "a clay phial should not take from a collecting jar");
            helper.succeed();
        });
    }

    private static boolean sameLibation(Libation a, Libation b) {
        return a.chain().equals(b.chain()) && a.ka() == b.ka();
    }

    private static NemsetJarBlockEntity jar(GameTestHelper helper) {
        helper.setBlock(JAR, BlockRegistry.NEMSET_JAR.get().defaultBlockState());
        return (NemsetJarBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(JAR));
    }

    private static VesselBlockEntity vessel(GameTestHelper helper, BlockPos pos) {
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof VesselBlockEntity,
                "A vessel block entity should be at " + pos);
        return (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /**
     * Pours into the jar through its tank, the way a spout or a phial does. The tank takes the whole portion.
     */
    private static void pour(GameTestHelper helper, NemsetJarBlockEntity jar, Libation libation) {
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
