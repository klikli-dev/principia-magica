// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lamp.KilnBoost;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * Gametests of the kiln boost of the Ash lamps on the timed alchemy: each machine finishes earlier with a lit Ash lamp in range, the boost is
 * capped at twice the speed, lamps add up by their Ash, and an unlit or removed lamp gives no boost. The light of the machines that need
 * light stays required.
 * <p>
 * A test checks the finish time of a machine that is boosted by 25% (one Ash): it finishes by base / 1.25 plus a margin, while the base time
 * is longer, so the test can tell the boost from none.
 */
public class KilnBoostGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    /**
     * A lamp two blocks east of the machine, in range, and lit by the sky or the glowstone of the test.
     */
    private static final BlockPos LAMP = new BlockPos(5, 2, 3);
    /**
     * A lamp two blocks south, a second one in range.
     */
    private static final BlockPos OTHER_LAMP = new BlockPos(3, 2, 5);
    /**
     * A lamp three blocks east of a machine that is enclosed in stone: in range, but the stone keeps its light out.
     */
    private static final BlockPos OUTSIDE_LAMP = new BlockPos(6, 2, 3);

    /**
     * The ticks added to a boosted finish time, to allow for the start of the process and the sync.
     */
    private static final int MARGIN = 10;

    private static final Chain BITUMEN = Chain.of(new Link(PrincipleRegistry.BITUMEN, 1));
    private static final Chain SHARD = Chain.of(new Link(PrincipleRegistry.SHARD, 1));
    private static final Chain SILT_ASH = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain ASH_SILT = Chain.of(new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.SILT, 1));
    private static final Chain SILT_ASH_TWICE = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 2));

    /**
     * Drying, in the light of a glowstone: one Ash lamp dries the wet axiom in 400 / 1.25 ticks, not 400.
     */
    public static void kilnBoostSpeedsUpDryingSlab(GameTestHelper helper) {
        int time = LibationGameTests.dryingTime(helper);
        DryingSlabBlockEntity slab = LibationGameTests.dryingSlabPlaced(helper, ORIGIN);
        ash(helper, LAMP, 1, true);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            LibationGameTests.holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), slab);
            helper.runAfterDelay(boosted(time, 1.25F), () -> {
                helper.assertTrue(slab.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()),
                        "One Ash should dry the axiom in " + boosted(time, 1.25F) + " ticks, output is " + slab.getOutput());
                helper.succeed();
            });
        });
    }

    /**
     * The libation slab dissolves its offering 25% faster with one Ash: 40 / 1.25 = 32 ticks, not 40.
     */
    public static void kilnBoostSpeedsUpLibationSlab(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN));
        addWater(helper, ORIGIN);
        ash(helper, LAMP, 1, true);
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));

        helper.runAfterDelay(boosted(LibationSlabBlockEntity.DISSOLVE_TIME, 1.25F) - MARGIN / 2, () -> {
            helper.assertTrue(slab.getQueue().isEmpty(), "One Ash should dissolve the gravel in " + boosted(LibationSlabBlockEntity.DISSOLVE_TIME, 1.25F)
                    + " ticks, queue is " + slab.getQueue());
            helper.succeed();
        });
    }

    /**
     * The Wabet Basin runs its 150 tick pass in 150 / 1.25 = 120 ticks in the light, with one Ash.
     */
    public static void kilnBoostSpeedsUpWabetBasin(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        ash(helper, LAMP, 1, true);
        int time = VesselBlockEntity.passTime(500, 100);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);
            helper.runAfterDelay(boosted(time, 1.25F), () -> {
                helper.assertTrue(basin.isProcessed(), "One Ash should finish the basin pass in " + boosted(time, 1.25F) + " ticks");
                helper.succeed();
            });
        });
    }

    /**
     * The Steeping Jar runs its 300 tick pass in 300 / 1.25 = 240 ticks, with one Ash. The pass needs no light.
     */
    public static void kilnBoostSpeedsUpSteepingJar(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        ash(helper, LAMP, 1, true);
        int time = VesselBlockEntity.passTime(500, 200);
        jar.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);

        helper.runAfterDelay(boosted(time, 1.25F), () -> {
            helper.assertTrue(jar.isProcessed(), "One Ash should finish the steeping pass in " + boosted(time, 1.25F) + " ticks");
            helper.succeed();
        });
    }

    /**
     * The Natron Bed runs its 150 tick purification in 120 ticks with one Ash. The pass needs no light.
     */
    public static void kilnBoostSpeedsUpNatronBed(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.NATRON_BED.get().defaultBlockState());
        VesselBlockEntity bed = vessel(helper, ORIGIN);
        ash(helper, LAMP, 1, true);
        int time = VesselBlockEntity.passTime(500, 100);
        bed.libationTank().fill(Libation.ofVolume(SILT_ASH_TWICE, 500), false);

        helper.runAfterDelay(boosted(time, 1.25F), () -> {
            helper.assertTrue(bed.isProcessed(), "One Ash should finish the natron pass in " + boosted(time, 1.25F) + " ticks");
            helper.succeed();
        });
    }

    /**
     * The Alembic runs its 75 tick distillation in 60 ticks with one Ash. The pass needs no light.
     */
    public static void kilnBoostSpeedsUpAlembic(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.ALEMBIC.get().defaultBlockState());
        VesselBlockEntity alembic = vessel(helper, ORIGIN);
        ash(helper, LAMP, 1, true);
        int time = VesselBlockEntity.passTime(500, 50);
        alembic.libationTank().fill(Libation.ofVolume(ASH_SILT, 500), false);

        helper.runAfterDelay(boosted(time, 1.25F), () -> {
            helper.assertTrue(alembic.isProcessed(), "One Ash should finish the distillation in " + boosted(time, 1.25F) + " ticks");
            helper.succeed();
        });
    }

    /**
     * The Imbuing Trough imbues the charcoal into pitch in the boosted time: the imbuing needs no light.
     */
    public static void kilnBoostSpeedsUpImbuingTroughImbuing(GameTestHelper helper) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(ORIGIN), Direction.NORTH);
        ImbuingTroughBlockEntity trough = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN));
        ash(helper, LAMP, 1, true);
        int time = ImbuingGameTests.recipeTime(helper, "imbuing/pitch");
        trough.libationTank().set(Libation.ofVolume(BITUMEN, 100));
        insertItem(helper, ORIGIN, new ItemStack(Items.CHARCOAL));

        helper.runAfterDelay(boosted(time, 1.25F), () -> {
            helper.assertTrue(trough.getOutput().is(ItemRegistry.PITCH.get()),
                    "One Ash should imbue the pitch in " + boosted(time, 1.25F) + " ticks, output is " + trough.getOutput());
            helper.succeed();
        });
    }

    /**
     * The Imbuing Trough crystallises the raw iron in the light: the light rate is boosted by one Ash, the light still needed.
     */
    public static void kilnBoostSpeedsUpImbuingTroughCrystallisation(GameTestHelper helper) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(ORIGIN), Direction.NORTH);
        helper.setBlock(ORIGIN.above(2), Blocks.GLOWSTONE);
        ImbuingTroughBlockEntity trough = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN));
        ash(helper, LAMP, 1, true);
        int time = ImbuingGameTests.recipeTime(helper, "crystallisation/ore_kernel_iron_from_raw");

        LightSettle.then(helper, ORIGIN.above(2), LibationFlow.FULL_LIGHT, () -> {
            trough.libationTank().set(Libation.ofVolume(SHARD, 250));
            insertItem(helper, ORIGIN, new ItemStack(Items.RAW_IRON));
            helper.runAfterDelay(boosted(time, 1.25F), () -> {
                helper.assertTrue(trough.getInput().isEmpty() && !trough.getOutput().isEmpty(),
                        "One Ash should crystallise the iron in " + boosted(time, 1.25F) + " ticks, input " + trough.getInput() + ", output " + trough.getOutput());
                helper.succeed();
            });
        });
    }

    /**
     * Lamps add up by their Ash, as before: two lamps with one Ash each give 1.5 times the speed, 400 / 1.5 = 267 ticks, not 200 and not 400.
     */
    public static void kilnBoostStacksLampsBySum(GameTestHelper helper) {
        int time = LibationGameTests.dryingTime(helper);
        DryingSlabBlockEntity slab = LibationGameTests.dryingSlabPlaced(helper, ORIGIN);
        ash(helper, LAMP, 1, true);
        ash(helper, OTHER_LAMP, 1, true);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            LibationGameTests.holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), slab);
            helper.runAfterDelay(255, () -> {
                helper.assertTrue(slab.getOutput().isEmpty(), "Two Ash lamps should not finish the axiom before 255 ticks, output is " + slab.getOutput());
                helper.runAfterDelay(boosted(time, 1.5F) - 255 + MARGIN, () -> {
                    helper.assertTrue(slab.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()),
                            "Two Ash lamps should finish the axiom in " + boosted(time, 1.5F) + " ticks");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The boost is capped at twice the speed: six Ash in range, more than four, is still 2x, so the axiom takes 200 ticks, not 400 / 6.
     */
    public static void kilnBoostCapsAtTwice(GameTestHelper helper) {
        int time = LibationGameTests.dryingTime(helper);
        DryingSlabBlockEntity slab = LibationGameTests.dryingSlabPlaced(helper, ORIGIN);
        ash(helper, LAMP, 2, true);
        ash(helper, OTHER_LAMP, 2, true);
        ash(helper, OUTSIDE_LAMP, 2, true);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            LibationGameTests.holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), slab);
            helper.runAfterDelay(time / 2 - 10, () -> {
                helper.assertTrue(slab.getOutput().isEmpty(), "Six Ash should not dry the axiom faster than twice, output is " + slab.getOutput());
                helper.runAfterDelay(boosted(time, 2.0F) - (time / 2 - 10) + MARGIN, () -> {
                    helper.assertTrue(slab.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()),
                            "Six Ash should dry the axiom at twice the speed, in " + boosted(time, 2.0F) + " ticks");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * An unlit lamp gives no boost: the axiom takes the full 400 ticks, and not the 320 that one Ash would give.
     */
    public static void kilnBoostNeedsLitLamp(GameTestHelper helper) {
        int time = LibationGameTests.dryingTime(helper);
        DryingSlabBlockEntity slab = LibationGameTests.dryingSlabPlaced(helper, ORIGIN);
        ash(helper, LAMP, 1, false);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            LibationGameTests.holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), slab);
            helper.runAfterDelay(boosted(time, 1.25F) + MARGIN, () -> {
                helper.assertTrue(slab.getOutput().isEmpty(), "An unlit Ash lamp should not boost the drying, output is " + slab.getOutput());
                helper.runAfterDelay(time - boosted(time, 1.25F) + MARGIN, () -> {
                    helper.assertTrue(slab.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()), "The axiom should dry at the base time, output is " + slab.getOutput());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A removed lamp stops the boost soon: the axiom would finish at about 320 ticks with the lamp, but the lamp is taken after 20 ticks, so
     * the rest runs at the base speed, and it is not done by 380.
     */
    public static void kilnBoostStopsWhenLampIsRemoved(GameTestHelper helper) {
        int time = LibationGameTests.dryingTime(helper);
        DryingSlabBlockEntity slab = LibationGameTests.dryingSlabPlaced(helper, ORIGIN);
        ash(helper, LAMP, 1, true);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            LibationGameTests.holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), slab);
            helper.runAfterDelay(20, () -> {
                helper.setBlock(LAMP, Blocks.AIR);
                helper.runAfterDelay(360, () -> {
                    helper.assertTrue(slab.getOutput().isEmpty(), "The boost should stop with the lamp, so the axiom is not done by 380 ticks, output is " + slab.getOutput());
                    helper.runAfterDelay(time, () -> {
                        helper.assertTrue(slab.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()), "The axiom should dry at the base speed once the lamp is gone");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A dark drying slab stays dark even with an Ash lamp in range: the boost does not replace the light. The slab waits with no light, and no
     * progress is made.
     */
    public static void kilnBoostDoesNotReplaceDarkness(GameTestHelper helper) {
        DryingSlabBlockEntity slab = LibationGameTests.dryingSlabPlaced(helper, ORIGIN);
        helper.setBlock(ORIGIN.above(), Blocks.AIR);
        enclose(helper, ORIGIN);
        ash(helper, OUTSIDE_LAMP, 4, true);

        LightSettle.then(helper, ORIGIN.above(), 0, () -> {
            LibationGameTests.holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), slab);
            helper.runAfterDelay(120, () -> {
                helper.assertTrue(slab.getProgress() == 0.0F, "A dark slab should make no progress even with Ash, progress " + slab.getProgress());
                helper.assertTrue(slab.blockedReason() == Reason.NO_LIGHT, "A dark slab should wait for light, reason " + slab.blockedReason());
                helper.succeed();
            });
        });
    }

    /**
     * A dark Wabet Basin stays idle with an Ash lamp in range, as with no lamp.
     */
    public static void kilnBoostDoesNotReplaceDarknessInBasin(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        enclose(helper, ORIGIN);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        ash(helper, OUTSIDE_LAMP, 4, true);

        LightSettle.then(helper, ORIGIN.above(), 0, () -> {
            basin.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);
            helper.runAfterDelay(170, () -> {
                helper.assertTrue(!basin.isProcessed(), "A dark basin should not run its pass even with Ash");
                helper.assertTrue(basin.blockedReason() == Reason.TOO_DARK, "A dark basin should say it is too dark, reason " + basin.blockedReason());
                helper.succeed();
            });
        });
    }

    /**
     * The lookup of a machine visits the chunks its cube touches, and the cube of a machine is 9 blocks wide, so it touches at most four chunks.
     * A machine that straddles a corner of four chunks touches all four, and one inside a chunk touches one.
     */
    public static void kilnBoostLooksAtAtMostFourChunks(GameTestHelper helper) {
        for (int x = -20; x <= 20; x++) {
            for (int z = -20; z <= 20; z++) {
                int count = KilnBoost.chunkCount(new BlockPos(x, 0, z));
                helper.assertTrue(count >= 1 && count <= 4, "A machine at " + x + ", " + z + " should touch 1 to 4 chunks, touches " + count);
            }
        }
        helper.assertTrue(KilnBoost.chunkCount(new BlockPos(5, 0, 5)) == 1, "A machine in the middle of a chunk touches one chunk");
        helper.assertTrue(KilnBoost.chunkCount(new BlockPos(12, 0, 12)) == 4, "A machine on the corner of four chunks touches four");
        helper.succeed();
    }

    /**
     * The finish time with a multiplier, in ticks, with the margin for the start and the sync.
     */
    private static int boosted(int time, float multiplier) {
        return (int) Math.ceil(time / multiplier) + MARGIN;
    }

    /**
     * Places a glazed lamp with the given number of Ash, lit or unlit.
     */
    private static GlazedLampBlockEntity ash(GameTestHelper helper, BlockPos pos, int ash, boolean lit) {
        helper.setBlock(pos, BlockRegistry.GLAZED_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, lit));
        GlazedLampBlockEntity lamp = (GlazedLampBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        lamp.setImbuement(new Imbuement(List.of(new Link(PrincipleRegistry.ASH, ash))));
        return lamp;
    }

    private static VesselBlockEntity vessel(GameTestHelper helper, BlockPos pos) {
        VesselBlockEntity vessel = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(vessel != null, "A vessel block entity should be at " + pos);
        return vessel;
    }

    private static void addWater(GameTestHelper helper, BlockPos pos) {
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        Player player = MockPlayers.serverPlayer(helper);
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        slab.useItemOn(bucket, player, InteractionHand.MAIN_HAND);
    }

    /**
     * Inserts the stack through the item capability of the block, the way a hopper or pipe does.
     */
    private static void insertItem(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The block should expose an item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
            helper.assertTrue(accepted == stack.getCount(), "The block should take " + stack + ", accepted " + accepted);
            tx.commit();
        }
    }

    /**
     * Encloses the block and the cell above it in stone, so that no light reaches the cell above it.
     */
    private static void enclose(GameTestHelper helper, BlockPos vessel) {
        BlockPos cell = vessel.above();
        helper.setBlock(vessel.below(), Blocks.STONE);
        helper.setBlock(vessel.west(), Blocks.STONE);
        helper.setBlock(vessel.east(), Blocks.STONE);
        helper.setBlock(vessel.north(), Blocks.STONE);
        helper.setBlock(vessel.south(), Blocks.STONE);
        helper.setBlock(cell.west(), Blocks.STONE);
        helper.setBlock(cell.east(), Blocks.STONE);
        helper.setBlock(cell.north(), Blocks.STONE);
        helper.setBlock(cell.south(), Blocks.STONE);
        helper.setBlock(cell.above(), Blocks.STONE);
    }
}
