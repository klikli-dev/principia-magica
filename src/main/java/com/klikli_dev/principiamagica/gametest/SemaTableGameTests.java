// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlock;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.sema.VaseFeed;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Sema Table: a Lotus Vase beside it is the base, a Papyrus Vase the addition. Each cycle of 40 ticks takes a measure (100 mB) from
 * each vase and joins them into the output. The amounts follow the settling rules, see {@link SemaTableBlockEntity}.
 * <p>
 * The table sits at {@link #TABLE}, the Lotus Vase to its west and the Papyrus Vase to its north.
 */
public class SemaTableGameTests {

    private static final BlockPos TABLE = new BlockPos(3, 2, 3);
    private static final BlockPos LOTUS = TABLE.west();
    private static final BlockPos PAPYRUS = TABLE.north();
    private static final BlockPos TAP = TABLE.east();
    private static final int CYCLE = SemaTableBlockEntity.CYCLE_TICKS;

    /**
     * Silt (Ka 100) and Ash (Ka 100) join into Silt · Ash, Ka 200, which is 100 mB. Both vases are used up.
     */
    public static void siltAshJoinsIntoOutput(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(),
                    Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1)), 100), "Silt joined with Ash");
            helper.assertTrue(lotus.libationTank().isEmpty(), "The base should give its measure, holds " + lotus.libationTank().libation());
            helper.assertTrue(papyrus.libationTank().isEmpty(), "The addition should give its measure, holds " + papyrus.libationTank().libation());
            helper.succeed();
        });
    }

    /**
     * Silt joined with Silt stacks: Silt², Ka 200, which is 100 mB.
     */
    public static void siltTwiceStacks(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        NemsetJarGameTests.pour(helper, vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(),
                    Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(2)), 100), "Silt joined with Silt");
            helper.succeed();
        });
    }

    /**
     * The Ash of the addition stacks onto the Ash at the contact point: Silt · Ash joined with Ash is Silt · Ash², Ka 300, which is 100 mB.
     */
    public static void ashStacksAtContact(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        NemsetJarGameTests.pour(helper, vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1)), 100));
        NemsetJarGameTests.pour(helper, vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(),
                    Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(2)), 100), "Silt · Ash joined with Ash");
            helper.succeed();
        });
    }

    /**
     * Gleam does not oppose Ash, so Silt · Ash joined with Gleam appends: Silt · Ash · Gleam, Ka 300, which is 100 mB.
     */
    public static void differentChainAppends(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        NemsetJarGameTests.pour(helper, vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1)), 100));
        NemsetJarGameTests.pour(helper, vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get()),
                Libation.ofVolume(Chain.of(gleam(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(),
                    Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1), gleam(1)), 100),
                    "Silt · Ash joined with Gleam");
            helper.succeed();
        });
    }

    /**
     * Silt is opposed to Gleam, so Silt² joined with Gleam annuls one pair: Silt, Ka 100, which is 100 mB.
     */
    public static void opposedPrincipleAnnuls(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        NemsetJarGameTests.pour(helper, vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(2)), 100));
        NemsetJarGameTests.pour(helper, vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get()),
                Libation.ofVolume(Chain.of(gleam(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(),
                    Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100), "Silt² joined with Gleam");
            helper.succeed();
        });
    }

    /**
     * Silt joined with Gleam annihilates completely: both measures are used up and the output stays empty.
     */
    public static void annihilationMakesNothing(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(gleam(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            helper.assertTrue(table.libationTank().isEmpty(), "A full annihilation should make nothing, the output holds " + table.libationTank().libation());
            helper.assertTrue(lotus.libationTank().isEmpty() && papyrus.libationTank().isEmpty(),
                    "Both measures should be used up, holds " + lotus.libationTank().libation() + " and " + papyrus.libationTank().libation());
            helper.succeed();
        });
    }

    /**
     * Silt³ joined with Silt would stack to Silt⁴, above the multiplicity limit of 3. The cycle does not start, both vases keep their
     * measures and the table says why.
     */
    public static void limitBlocksJoin(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(3)), 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            helper.assertTrue(table.libationTank().isEmpty(), "A blocked join should make nothing, the output holds " + table.libationTank().libation());
            helper.assertTrue(lotus.libationTank().volume() == 100 && papyrus.libationTank().volume() == 100,
                    "A blocked join should keep both measures, holds " + lotus.libationTank().volume() + " and " + papyrus.libationTank().volume());
            helper.assertTrue(table.blockedReason() == Outcome.Reason.TOO_HIGH_MULTIPLICITY,
                    "The table should say the multiplicity is too high, says " + table.blockedReason());
            helper.succeed();
        });
    }

    /**
     * A join of another chain than the output holds waits: the output keeps its Sap and the vases keep their measures.
     */
    public static void otherChainInOutputBlocks(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        Libation sap = Libation.ofVolume(Chain.of(NemsetJarGameTests.sap(1)), 100);
        table.libationTank().set(sap);
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(), sap, "the output keeps its Sap");
            helper.assertTrue(lotus.libationTank().volume() == 100 && papyrus.libationTank().volume() == 100,
                    "A blocked join should keep both measures");
            helper.assertTrue(table.blockedReason() == Outcome.Reason.OUTPUT_OTHER_CHAIN,
                    "The table should say the output holds another libation, says " + table.blockedReason());
            helper.succeed();
        });
    }

    /**
     * A join that does not fit the output waits: 450 mB of Silt · Ash leave 50 mB of room, and the join makes 100 mB.
     */
    public static void fullOutputBlocksJoin(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        table.libationTank().set(Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1)), 450));
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            helper.assertTrue(table.libationTank().volume() == 450, "A full output should keep its 450 mB, holds " + table.libationTank().volume());
            helper.assertTrue(lotus.libationTank().volume() == 100 && papyrus.libationTank().volume() == 100,
                    "A join that does not fit should keep both measures");
            helper.assertTrue(table.blockedReason() == Outcome.Reason.OUTPUT_FULL,
                    "The table should say the output is full, says " + table.blockedReason());
            helper.succeed();
        });
    }

    /**
     * A redstone signal pauses the cycle: nothing is taken while it is powered. Once the signal is gone the cycle runs to its end.
     */
    public static void redstonePausesCycle(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));
        helper.setBlock(TABLE.above(), Blocks.REDSTONE_BLOCK);

        helper.runAfterDelay(CYCLE + 20, () -> {
            helper.assertTrue(lotus.libationTank().volume() == 100 && papyrus.libationTank().volume() == 100,
                    "A powered table should take nothing from its vases");
            helper.assertTrue(table.libationTank().isEmpty(), "A powered table should make nothing");
            helper.assertTrue(table.blockedReason() == Outcome.Reason.PAUSED_BY_REDSTONE,
                    "The table should say it is paused by redstone, says " + table.blockedReason());

            helper.setBlock(TABLE.above(), Blocks.AIR);
            helper.runAfterDelay(CYCLE + 20, () -> {
                NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(),
                        Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1)), 100),
                        "the cycle runs once the redstone signal is gone");
                helper.succeed();
            });
        });
    }

    /**
     * Two Lotus Vases beside the table are invalid: the table takes nothing, and says there is more than one base.
     */
    public static void twoBaseVasesAreInvalid(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity otherLotus = vase(helper, TABLE.south(), BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, otherLotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            helper.assertTrue(table.libationTank().isEmpty(), "An invalid table should make nothing");
            helper.assertTrue(lotus.libationTank().volume() == 100 && otherLotus.libationTank().volume() == 100 && papyrus.libationTank().volume() == 100,
                    "An invalid table should take nothing from its vases");
            helper.assertTrue(table.blockedReason() == Outcome.Reason.TOO_MANY_BASE_VASES,
                    "The table should say there is more than one Lotus Vase, says " + table.blockedReason());
            helper.assertTrue(table.comparatorSignal() == 0, "An invalid table should show 0, shows " + table.comparatorSignal());
            helper.succeed();
        });
    }

    /**
     * A vase with less than a measure holds the cycle back: 50 mB is not a measure, so nothing is taken.
     */
    public static void vaseWithoutMeasureWaits(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 50));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            helper.assertTrue(table.libationTank().isEmpty() && lotus.libationTank().volume() == 50 && papyrus.libationTank().volume() == 100,
                    "A vase below a measure should hold the cycle back");
            helper.assertTrue(table.blockedReason() == Outcome.Reason.NO_MEASURE, "The table should say a vase is short, says " + table.blockedReason());
            helper.succeed();
        });
    }

    /**
     * One Lotus Vase feeds two tables. Both tables join their own Papyrus Vase with the shared 200 mB of Silt, so each makes Silt · Ash
     * and the shared base is used up.
     */
    public static void sharedBaseVaseFeedsTwoTables(GameTestHelper helper) {
        BlockPos otherTable = TABLE.west().west();
        SemaTableBlockEntity table = table(helper);
        SemaTableBlockEntity other = table(helper, otherTable);
        VesselBlockEntity lotus = vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        VesselBlockEntity otherPapyrus = vase(helper, otherTable.north(), BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 200));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));
        NemsetJarGameTests.pour(helper, otherPapyrus, Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));

        helper.runAfterDelay(CYCLE + 20, () -> {
            Libation siltAsh = Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1)), 100);
            NemsetJarGameTests.expectLibation(helper, table.libationTank().libation(), siltAsh, "the first table joins the shared Silt");
            NemsetJarGameTests.expectLibation(helper, other.libationTank().libation(), siltAsh, "the second table joins the shared Silt");
            helper.assertTrue(lotus.libationTank().isEmpty(), "The shared base should be used up by both tables, holds " + lotus.libationTank().libation());
            helper.assertTrue(papyrus.libationTank().isEmpty() && otherPapyrus.libationTank().isEmpty(), "Each addition should give its measure");
            helper.succeed();
        });
    }

    /**
     * An open tap drains the output of the table into the storage jar below, like any vessel.
     */
    public static void outputDrainsThroughTap(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        NemsetJarGameTests.pour(helper, vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100));
        NemsetJarGameTests.pour(helper, vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, NemsetJarGameTests.tap());

        helper.runAfterDelay(CYCLE + 140, () -> {
            helper.assertTrue(table.libationTank().isEmpty(), "The open tap should drain the output, holds " + table.libationTank().libation());
            NemsetJarGameTests.expectLibation(helper, NemsetJarGameTests.vessel(helper, TAP.below()).libationTank().libation(),
                    Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1), NemsetJarGameTests.ash(1)), 100),
                    "the joined libation in the storage jar below the tap");
            helper.succeed();
        });
    }

    /**
     * The comparator shows the cycles ready: the weaker vase holds 100 mB, so one. Without a valid pair it shows nothing.
     */
    public static void comparatorShowsCycles(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        NemsetJarGameTests.pour(helper, vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 250));
        NemsetJarGameTests.pour(helper, vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get()),
                Libation.ofVolume(Chain.of(NemsetJarGameTests.ash(1)), 100));
        helper.assertTrue(table.comparatorSignal() == 1, "250 mB and 100 mB should show one cycle, shows " + table.comparatorSignal());

        helper.setBlock(PAPYRUS, Blocks.AIR);
        helper.assertTrue(table.comparatorSignal() == 0, "Without a Papyrus Vase the table should show 0, shows " + table.comparatorSignal());
        helper.succeed();
    }

    /**
     * The table takes no input: a pipe or a spout cannot fill its output.
     */
    public static void takesNoInput(GameTestHelper helper) {
        SemaTableBlockEntity table = table(helper);
        Libation refused = table.libationTank().fill(Libation.ofVolume(Chain.of(NemsetJarGameTests.silt(1)), 100), false);
        helper.assertTrue(refused.isEmpty(), "The Sema Table should take no input, took " + refused.volume() + " mB");
        helper.succeed();
    }

    /**
     * A valid table feeds both channels: the Lotus Vase on its west side, the Papyrus Vase on its north side. The other sides stay open.
     */
    public static void validVasesConnect(GameTestHelper helper) {
        table(helper);
        vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        expectFeeds(helper, VaseFeed.PAPYRUS, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.LOTUS, "one Lotus Vase and one Papyrus Vase");
        helper.succeed();
    }

    /**
     * Two Lotus Vases beside the table are invalid, so no channel is set, not even the one of the valid Papyrus Vase.
     */
    public static void invalidVasesConnectNothing(GameTestHelper helper) {
        table(helper);
        vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        vase(helper, TABLE.south(), BlockRegistry.LOTUS_VASE.get());
        expectFeeds(helper, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.NONE, "two Lotus Vases");
        helper.succeed();
    }

    /**
     * Removing the Papyrus Vase clears both channels, as the table is invalid without it. Placing it again connects them.
     */
    public static void removedVaseClearsConnection(GameTestHelper helper) {
        table(helper);
        vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        helper.setBlock(PAPYRUS, Blocks.AIR);
        expectFeeds(helper, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.NONE, "the Papyrus Vase removed");

        helper.runAfterDelay(2, () -> {
            expectFeeds(helper, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.NONE, "the Papyrus Vase removed, after a tick");
            vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
            expectFeeds(helper, VaseFeed.PAPYRUS, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.LOTUS, "the Papyrus Vase placed again");
            helper.succeed();
        });
    }

    /**
     * A table placed after its vases does not hear the vases when it is placed. Its first tick connects the channels.
     */
    public static void connectionCatchesUpOnTick(GameTestHelper helper) {
        vase(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        vase(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        table(helper);

        helper.runAfterDelay(2, () -> {
            expectFeeds(helper, VaseFeed.PAPYRUS, VaseFeed.NONE, VaseFeed.NONE, VaseFeed.LOTUS, "the table placed after its vases");
            helper.succeed();
        });
    }

    /**
     * The feed of each side of the table, which the model draws as a channel. The sides are named by their direction.
     */
    private static void expectFeeds(GameTestHelper helper, VaseFeed north, VaseFeed east, VaseFeed south, VaseFeed west, String when) {
        BlockState state = helper.getBlockState(TABLE);
        boolean matches = state.getValue(SemaTableBlock.NORTH_FEED) == north
                && state.getValue(SemaTableBlock.EAST_FEED) == east
                && state.getValue(SemaTableBlock.SOUTH_FEED) == south
                && state.getValue(SemaTableBlock.WEST_FEED) == west;
        helper.assertTrue(matches, "With " + when + " the feeds should be north " + north + ", east " + east + ", south " + south + ", west " + west
                + ", the table is " + state);
    }

    private static Link gleam(int multiplicity) {
        return new Link(PrincipleRegistry.GLEAM, multiplicity);
    }

    private static SemaTableBlockEntity table(GameTestHelper helper) {
        return table(helper, TABLE);
    }

    private static SemaTableBlockEntity table(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.SEMA_TABLE.get().defaultBlockState());
        return (SemaTableBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static VesselBlockEntity vase(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block.defaultBlockState());
        return NemsetJarGameTests.vessel(helper, pos);
    }
}
