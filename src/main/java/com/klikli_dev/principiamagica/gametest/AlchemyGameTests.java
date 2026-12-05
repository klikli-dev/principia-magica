// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.DregsJarBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * Gametests of the alchemical machines of T1: the libation slab queue, the vessels that run a pass (Wabet Basin, Steeping Jar,
 * Alembic, Natron Bed) and the Storage Jar that holds without an operation.
 */
public class AlchemyGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);

    private static final Chain SILT_ASH = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain ASH_SILT = Chain.of(new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.SILT, 1));
    private static final Chain SILT = Chain.of(new Link(PrincipleRegistry.SILT, 1));
    private static final Chain ASH = Chain.of(new Link(PrincipleRegistry.ASH, 1));
    private static final Chain SILT_ASH_TWICE = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 2));
    private static final Chain SILT_ASH_SILT = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1),
            new Link(PrincipleRegistry.SILT, 1));

    /**
     * Gravel then coal: the gravel dissolves first into Silt Ash Silt, then the coal waits, because the slab holds that chain and takes
     * only the identical chain. Coal is Ash Silt, so it is a different libation.
     */
    public static void slabDissolvesFrontFirst(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));
        insertItem(helper, ORIGIN, new ItemStack(Items.COAL));

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(slab.getStored().chain().equals(SILT_ASH_SILT),
                    "Gravel should dissolve into Silt Ash Silt, got " + slab.getStored().chain().text().getString());
            helper.assertTrue(slab.getQueuedItems() == 1, "The coal should wait in the queue, queued " + slab.getQueuedItems());
            helper.assertTrue(slab.blockedReason() == Outcome.Reason.DIFFERENT_LIBATION,
                    "The coal should wait for a different libation, reason is " + slab.blockedReason());
            helper.succeed();
        });
    }

    /**
     * Coal then gravel: the coal dissolves first into Ash Silt, and the gravel waits, because the slab holds that chain and takes only
     * the identical chain.
     */
    public static void slabDissolvesCoalFirst(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        insertItem(helper, ORIGIN, new ItemStack(Items.COAL));
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(slab.getStored().chain().equals(ASH_SILT),
                    "Coal should dissolve into Ash Silt, got " + slab.getStored().chain().text().getString());
            helper.assertTrue(slab.getQueuedItems() == 1, "The gravel should wait in the queue, queued " + slab.getQueuedItems());
            helper.succeed();
        });
    }

    /**
     * The queue appends: an item merges only into the last stack, when it holds the same item.
     */
    public static void slabQueueMergesOnlyIntoLastStack(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));
        insertItem(helper, ORIGIN, new ItemStack(Items.COAL));
        insertItem(helper, ORIGIN, new ItemStack(Items.COAL));
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));

        helper.assertTrue(slab.getQueue().size() == 3, "Gravel, coal and gravel should not merge across the coal, queue is " + slab.getQueue());
        helper.assertTrue(slab.getQueue().get(1).getCount() == 2, "Two coals should merge into one stack, queue is " + slab.getQueue());
        helper.succeed();
    }

    /**
     * An item waits, with the reason, while the water does not cover its dissolved volume. Adding water lets it dissolve.
     */
    public static void slabWaitsForWater(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithoutWater(helper, ORIGIN);
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));

        helper.runAfterDelay(5, () -> {
            helper.assertTrue(slab.blockedReason() == Outcome.Reason.NOT_ENOUGH_WATER,
                    "The slab should wait for water, reason is " + slab.blockedReason());
            helper.assertTrue(slab.getQueuedItems() == 1, "The item should stay in the queue, queued " + slab.getQueuedItems());
            addWater(helper, ORIGIN);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(slab.getQueue().isEmpty(), "The item should dissolve once there is water, queue is " + slab.getQueue());
                helper.succeed();
            });
        });
    }

    /**
     * Silt A- Ash in the Wabet Basin, lit by a glowstone above, unions into Shard and dissipates 20%: 500 mB becomes 400 mB.
     */
    public static void basinUnionsInLight(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = vessel(helper, ORIGIN);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);
            helper.runAfterDelay(170, () -> {
                helper.assertTrue(basin.libationTank().libation().chain().equals(Chain.of(new Link(PrincipleRegistry.SHARD, 1))),
                        "The basin should union Silt and Ash into Shard, got " + basin.libationTank().libation().chain().text().getString());
                helper.assertTrue(basin.libationTank().libation().ka() == 800,
                        "Light union should dissipate 20% of Ka 1000 to Ka 800, got Ka " + basin.libationTank().libation().ka());
                helper.assertTrue(basin.libationTank().libation().volume() == 400,
                        "Ka 800 at W 2 is 400 mB, got " + basin.libationTank().libation().volume());
                helper.assertTrue(basin.isProcessed(), "The basin should be processed after its pass");
                helper.succeed();
            });
        });
    }

    /**
     * Without light the Wabet Basin does not run its union, and the HUD reason says it is too dark.
     */
    public static void basinIdlesInDarkness(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        enclose(helper, ORIGIN);
        VesselBlockEntity basin = vessel(helper, ORIGIN);

        LightSettle.then(helper, ORIGIN.above(), 0, () -> {
            basin.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);
            helper.runAfterDelay(170, () -> {
                helper.assertTrue(basin.libationTank().libation().chain().equals(SILT_ASH),
                        "A dark basin should keep its chain, got " + basin.libationTank().libation().chain().text().getString());
                helper.assertTrue(basin.libationTank().libation().volume() == 500, "A dark basin should keep its volume");
                helper.assertTrue(!basin.isProcessed(), "A dark basin should not be processed");
                helper.assertTrue(basin.blockedReason() == Outcome.Reason.TOO_DARK, "A dark basin should say it is too dark, reason " + basin.blockedReason());
                helper.succeed();
            });
        });
    }

    /**
     * The Steeping Jar unions in the dark, and takes twice the time of the basin: Silt A- Ash becomes Bitumen after 300 ticks.
     */
    public static void steepingJarUnionsInDarkness(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        enclose(helper, ORIGIN);
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);

        helper.runAfterDelay(320, () -> {
            helper.assertTrue(jar.libationTank().libation().chain().equals(Chain.of(new Link(PrincipleRegistry.BITUMEN, 1))),
                    "The jar should union Silt and Ash into Bitumen, got " + jar.libationTank().libation().chain().text().getString());
            helper.assertTrue(jar.libationTank().libation().volume() == 400, "Dark union should dissipate 20% to 400 mB");
            helper.succeed();
        });
    }

    /**
     * Leaves dissolve into Gleam Sap Silt. The Steeping Jar's dark union takes the first pair from the front, Gleam and Sap, into Unguent,
     * and the Silt stays behind it: Unguent Silt.
     */
    public static void leavesUnionIntoUnguentInSteepingJar(GameTestHelper helper) {
        Chain leavesChain = Offerings.get(Items.OAK_LEAVES).map(Offering::dissolve).orElseThrow().chain();
        helper.assertTrue(leavesChain.equals(Chain.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.SAP, 1),
                new Link(PrincipleRegistry.SILT, 1))), "Leaves should dissolve into Gleam Sap Silt, got " + leavesChain.text().getString());

        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        enclose(helper, ORIGIN);
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.fromKa(leavesChain, 600), false);

        helper.runAfterDelay(600, () -> {
            helper.assertTrue(jar.libationTank().libation().chain().equals(Chain.of(new Link(PrincipleRegistry.UNGUENT, 1),
                            new Link(PrincipleRegistry.SILT, 1))),
                    "The jar should union Gleam and Sap into Unguent, got " + jar.libationTank().libation().chain().text().getString());
            helper.succeed();
        });
    }

    /**
     * The Alembic moves the first link to the end: Ash A- Silt becomes Silt A- Ash, and dissipates 5%. Its pass takes half the time of a
     * basin's, 75 ticks for 500 mB.
     */
    public static void alembicDistills(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.ALEMBIC.get().defaultBlockState());
        VesselBlockEntity alembic = vessel(helper, ORIGIN);
        alembic.libationTank().fill(Libation.ofVolume(ASH_SILT, 500), false);
        helper.assertTrue(VesselBlockEntity.passTime(500, VesselProperties.ALEMBIC.timeFactor()) == 75,
                "The Alembic's pass for 500 mB should take 75 ticks, half of a basin's 150");
        helper.assertTrue(VesselBlockEntity.passTime(500, VesselProperties.WABET_BASIN.timeFactor()) == 150,
                "The Wabet Basin's pass for 500 mB should take 150 ticks");

        helper.runAfterDelay(160, () -> {
            helper.assertTrue(alembic.libationTank().libation().chain().equals(SILT_ASH),
                    "The alembic should distill Ash A- Silt into Silt A- Ash, got " + alembic.libationTank().libation().chain().text().getString());
            helper.assertTrue(alembic.libationTank().libation().ka() == 950, "Distillation should dissipate 5% of Ka 1000 to Ka 950");
            helper.assertTrue(alembic.libationTank().libation().volume() == 475, "Distillation should dissipate 5% to 475 mB");
            helper.assertTrue(alembic.isProcessed(), "The alembic should be processed after its pass");
            helper.succeed();
        });
    }

    /**
     * The Natron Bed takes one Ash off the end: the main tank keeps Silt A- Ash, 450 mB, and the byproduct Ash, 450 mB, settles into the
     * dregs jar below. The bed stays processed until its tank is empty, then runs again.
     */
    public static void natronBedPurifiesIntoByproduct(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.NATRON_BED.get().defaultBlockState());
        helper.setBlock(ORIGIN.below(), BlockRegistry.DREGS_JAR.get().defaultBlockState());
        VesselBlockEntity bed = vessel(helper, ORIGIN);
        VesselBlockEntity jar = vessel(helper, ORIGIN.below());
        bed.libationTank().fill(Libation.ofVolume(SILT_ASH_TWICE, 500), false);

        helper.runAfterDelay(160, () -> {
            helper.assertTrue(bed.libationTank().libation().chain().equals(SILT_ASH),
                    "The main tank should keep Silt A- Ash, got " + bed.libationTank().libation().chain().text().getString());
            helper.assertTrue(bed.libationTank().libation().volume() == 450, "The main tank should hold 450 mB, got " + bed.libationTank().libation().volume());
            helper.assertTrue(jar.libationTank().libation().equals(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.ASH, 1)), 450)),
                    "The dregs jar should hold 450 mB of Ash, got " + jar.libationTank().libation());
            helper.assertTrue(bed.isProcessed(), "The bed should be processed until its tank is empty");

            try (Transaction tx = Transaction.open(null)) {
                bed.libationTank().extract(FluidRegistry.resourceFor(SILT_ASH), 5000, tx);
                tx.commit();
            }
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(!bed.isProcessed(), "The bed should run again once its tank is empty");
                helper.succeed();
            });
        });
    }

    /**
     * Only a dregs jar catches the byproduct: a storage jar below the Natron Bed stays empty, and the byproduct is lost. The bed still
     * runs again once its main tank is empty.
     */
    public static void natronBedLosesByproductWithoutDregsJar(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.NATRON_BED.get().defaultBlockState());
        helper.setBlock(ORIGIN.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        VesselBlockEntity bed = vessel(helper, ORIGIN);
        VesselBlockEntity jar = vessel(helper, ORIGIN.below());
        bed.libationTank().fill(Libation.ofVolume(SILT_ASH_TWICE, 500), false);

        helper.runAfterDelay(160, () -> {
            helper.assertTrue(bed.libationTank().libation().equals(Libation.ofVolume(SILT_ASH, 450)),
                    "The main tank should keep 450 mB of Silt A- Ash, got " + bed.libationTank().libation());
            helper.assertTrue(jar.libationTank().isEmpty(), "A storage jar should not catch the byproduct, holds " + jar.libationTank().libation());
            helper.assertTrue(bed.isProcessed(), "The bed should be processed until its tank is empty");

            try (Transaction tx = Transaction.open(null)) {
                bed.libationTank().extract(FluidRegistry.resourceFor(SILT_ASH), 5000, tx);
                tx.commit();
            }
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(!bed.isProcessed(), "The bed should run again once its tank is empty");
                helper.succeed();
            });
        });
    }

    /**
     * A dregs jar that holds another chain refuses the byproduct: the Ash is lost, and the jar keeps its Silt.
     */
    public static void dregsJarRefusesOtherChain(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.NATRON_BED.get().defaultBlockState());
        helper.setBlock(ORIGIN.below(), BlockRegistry.DREGS_JAR.get().defaultBlockState());
        VesselBlockEntity bed = vessel(helper, ORIGIN);
        VesselBlockEntity jar = vessel(helper, ORIGIN.below());
        jar.libationTank().fill(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1)), 100), false);
        bed.libationTank().fill(Libation.ofVolume(SILT_ASH_TWICE, 500), false);

        helper.runAfterDelay(160, () -> {
            helper.assertTrue(jar.libationTank().libation().equals(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1)), 100)),
                    "The dregs jar should keep its Silt and refuse the Ash, holds " + jar.libationTank().libation());
            helper.assertTrue(bed.libationTank().libation().equals(Libation.ofVolume(SILT_ASH, 450)),
                    "The main tank should keep 450 mB of Silt A- Ash, got " + bed.libationTank().libation());
            helper.succeed();
        });
    }

    /**
     * A processed vessel refuses input until it is emptied, then takes input again.
     */
    public static void processedVesselRejectsInput(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = vessel(helper, ORIGIN);

        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);
            helper.runAfterDelay(170, () -> {
                helper.assertTrue(basin.isProcessed(), "The basin should be processed before the input is tested");
                // Offer the stored chain, so that only the processed gate can refuse the offer.
                Libation offer = Libation.ofVolume(basin.libationTank().libation().chain(), 100);
                int refused = basin.libationTank().fill(offer, false).volume();
                helper.assertTrue(refused == 0, "A processed vessel should refuse input, accepted " + refused);

                try (Transaction tx = Transaction.open(null)) {
                    basin.libationTank().extract(FluidRegistry.resourceFor(basin.libationTank().libation().chain()), 5000, tx);
                    tx.commit();
                }
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(!basin.isProcessed(), "An emptied vessel should not be processed");
                    int accepted = basin.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false).volume();
                    helper.assertTrue(accepted == 100, "An emptied vessel should take input again, accepted " + accepted);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The Storage Jar holds its libation without running an operation, and takes identical chains.
     */
    public static void storageJarHoldsWithoutOperation(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(SILT_ASH, 500), false);

        helper.runAfterDelay(200, () -> {
            helper.assertTrue(jar.libationTank().libation().equals(Libation.ofVolume(SILT_ASH, 500)),
                    "A storage jar should hold its libation unchanged, got " + jar.libationTank().libation());
            helper.assertTrue(!jar.isProcessed(), "A storage jar should never be processed");
            int accepted = jar.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false).volume();
            helper.assertTrue(accepted == 100 && jar.libationTank().libation().volume() == 600,
                    "A storage jar should take an identical chain, accepted " + accepted);
            helper.succeed();
        });
    }

    /**
     * A vessel set on the dregs jar raises its support, and removing the vessel clears it. A block with a full bottom, such as stone,
     * gets no support.
     */
    public static void dregsJarSupportsVesselAbove(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.DREGS_JAR.get().defaultBlockState());
        helper.assertTrue(!helper.getBlockState(ORIGIN).getValue(DregsJarBlock.UP), "An empty cell above should give no support");

        helper.setBlock(ORIGIN.above(), BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        helper.assertTrue(helper.getBlockState(ORIGIN).getValue(DregsJarBlock.UP), "A vessel above should raise the support");

        helper.setBlock(ORIGIN.above(), Blocks.AIR);
        helper.assertTrue(!helper.getBlockState(ORIGIN).getValue(DregsJarBlock.UP), "Removing the vessel should clear the support");

        helper.setBlock(ORIGIN.above(), Blocks.STONE);
        helper.assertTrue(!helper.getBlockState(ORIGIN).getValue(DregsJarBlock.UP), "A full block above should get no support");
        helper.succeed();
    }

    /**
     * A save from before the queue had its full number of slots holds fewer stacks, with a gap at the front. It loads with the
     * stacks moved to the front and the full queue of slots, so that the queue still takes new items behind them.
     */
    public static void slabLoadsOlderSaveWithFullQueue(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithoutWater(helper, ORIGIN);
        ItemStacksResourceHandler oldQueue = new ItemStacksResourceHandler(2);
        oldQueue.set(1, ItemResource.of(new ItemStack(Items.GRAVEL)), 1);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        oldQueue.serialize(output.child("items"));
        slab.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));

        helper.assertTrue(slab.getQueue().size() == 1 && slab.getQueue().get(0).is(Items.GRAVEL),
                "The saved stack should move to the front of the queue, queue is " + slab.getQueue());
        insertItem(helper, ORIGIN, new ItemStack(Items.COAL));
        helper.assertTrue(slab.getQueue().size() == 2 && slab.getQueue().get(1).is(Items.COAL),
                "The loaded queue should take a new item behind the saved one, queue is " + slab.getQueue());
        helper.succeed();
    }

    /**
     * A creative player breaks a slab with water and a queued coal. The loot table is skipped in creative, so the slab drops its
     * item itself, and the item keeps the water and the queue.
     */
    public static void creativeBreakDropsFilledSlab(GameTestHelper helper) {
        slabWithWater(helper, ORIGIN);
        insertItem(helper, ORIGIN, new ItemStack(Items.COAL));
        BlockPos absolute = helper.absolutePos(ORIGIN);
        breakAsCreative(helper, absolute);

        List<ItemEntity> drops = droppedItems(helper, absolute);
        helper.assertTrue(drops.size() == 1, "A creative break of a filled slab should drop one item, found " + drops.size());
        ItemStack stack = drops.getFirst().getItem();
        helper.assertTrue(stack.is(ItemRegistry.LIBATION_SLAB.get()), "The dropped item should be a libation slab, got " + stack);
        helper.assertTrue(stack.getOrDefault(DataComponentRegistry.STORED_WATER.get(), 0) > 0,
                "The dropped slab should keep its water, got " + stack.get(DataComponentRegistry.STORED_WATER.get()));
        List<ItemStack> queued = stack.getOrDefault(DataComponentRegistry.STORED_QUEUE.get(), List.of());
        helper.assertTrue(queued.size() == 1 && queued.getFirst().is(Items.COAL),
                "The dropped slab should keep its queue, got " + queued);
        helper.succeed();
    }

    /**
     * A creative player breaks an empty slab. It has nothing to keep, so nothing drops.
     */
    public static void creativeBreakDropsNothingFromEmptySlab(GameTestHelper helper) {
        slabWithoutWater(helper, ORIGIN);
        BlockPos absolute = helper.absolutePos(ORIGIN);
        breakAsCreative(helper, absolute);

        helper.assertTrue(droppedItems(helper, absolute).isEmpty(), "A creative break of an empty slab should drop nothing");
        helper.succeed();
    }

    /**
     * Runs the break of a creative player, the way the server does before it removes the block.
     */
    private static void breakAsCreative(GameTestHelper helper, BlockPos absolute) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        // The mock player reports the game mode, but only the abilities let it skip the drops.
        player.getAbilities().instabuild = true;
        BlockState state = helper.getLevel().getBlockState(absolute);
        state.getBlock().playerWillDestroy(helper.getLevel(), absolute, state, player);
        helper.getLevel().removeBlock(absolute, false);
    }

    private static List<ItemEntity> droppedItems(GameTestHelper helper, BlockPos absolute) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(absolute).inflate(2));
    }

    /**
     * Places a libation slab, and fills its water with a bucket.
     */
    private static LibationSlabBlockEntity slabWithWater(GameTestHelper helper, BlockPos pos) {
        LibationSlabBlockEntity slab = slabWithoutWater(helper, pos);
        addWater(helper, pos);
        helper.assertTrue(slab.getWater() > 0, "A water bucket should fill the slab");
        return slab;
    }

    private static LibationSlabBlockEntity slabWithoutWater(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        return (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static void addWater(GameTestHelper helper, BlockPos pos) {
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        slab.useItemOn(bucket, player, InteractionHand.MAIN_HAND);
    }

    /**
     * Inserts the stack through the item capability of the slab, the way a hopper or pipe does.
     */
    private static void insertItem(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The slab should expose an item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
            helper.assertTrue(accepted == stack.getCount(), "The slab should queue " + stack + ", accepted " + accepted);
            tx.commit();
        }
    }

    private static VesselBlockEntity vessel(GameTestHelper helper, BlockPos pos) {
        LibationContainer container = (LibationContainer) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(container instanceof VesselBlockEntity, "A vessel block entity should be at " + pos);
        return (VesselBlockEntity) container;
    }

    /**
     * Encloses the vessel and the cell above it in stone, so that no sky or block light reaches the cell above the vessel. The
     * light is read from the cell and its neighbours, so the vessel's own sides and floor are closed as well.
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
